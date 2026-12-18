# Porting the custom health-bars shader

This guide covers the hand-maintained shader under
`Common/src/main/resources/assets/healthbars/shaders/core/`. It is a copy of vanilla
`minecraft:core/text.fsh` (Minecraft 26.4) with one intentional change: a lower alpha discard
cutoff for the translucent behind-walls health bar overlay. When Minecraft updates, regenerate
the copy from the new vanilla shader **without losing that change**.

> **Golden rule:** never port a custom shader by copying the new vanilla file. Port it by
> re-applying the *diff* that the mod adds on top of vanilla. A mod shader that is byte-identical
> to the vanilla shader means the behind-walls overlay fix was silently deleted.

## 1. Scope, file and targets

- **Custom shader:** `Common/src/main/resources/assets/healthbars/shaders/core/text_see_through.fsh`
  (resource id `healthbars:core/text_see_through`).
- **Vanilla source:** `assets/minecraft/shaders/core/text.fsh` (resource id `minecraft:core/text`).
  The vertex shader stays vanilla `core/text`; only the fragment shader is copied.
- **Target pipeline:** `ModRenderPipelines#textSeeThroughPipeline(@Nullable OitStage)` in
  `Common/src/main/java/fuzs/healthbars/common/client/renderer/pipeline/ModRenderPipelines.java`.
- **Target render type:** the `TEXT_SEE_THROUGH` `RenderType` exposed by
  `ModRenderPipelines#textSeeThrough(Identifier)` (backed by `RenderSetup.builder(ModRenderPipelines::textSeeThroughPipeline)`).
- **Call path:** the `config.behindWalls` pass in `InLevelRenderingHandler#onSubmitNameTag` submits
  the health bar with `ARGB.white(0.125F)` and `Font.DisplayMode.SEE_THROUGH`; the
  `HealthBarRenderHelper` layer then selects `ModRenderPipelines::textSeeThrough`.
- **Why a custom fragment shader:** the see-through pass draws translucent bar/overlay layers at
  `ARGB.white(0.125F)` (`31/255` vertex alpha). Vanilla `core/text.fsh` discards every fragment
  with `color.a < 0.1`. Solid bar/background textures (alpha `255`) survive at `0.1216`, but
  notched overlay textures at alpha `26`, `64` and `128` yield `0.0124`, `0.0305` and `0.0610`,
  all below `0.1`, so vanilla silently drops every overlay fragment before blending/OIT. This has
  been true across 26.1-26.3 and is unrelated to the `finishDynamicPipeline` depth experiment.
  Lowering the cutoff to `color.a <= 0.0` keeps those faint overlay fragments while still
  discarding fully transparent fragments.

## 2. Vanilla source (Minecraft 26.4)

Extract the vanilla file from the workspace-local jar (do not read `.gradle/caches`):

```sh
unzip -p Common/build/moddev/artifacts/vanilla-26.4-1.jar assets/minecraft/shaders/core/text.fsh
# sibling workspace-local fallback:
# unzip -p ~/Lokal/GitHub/mods/configured-defaults/26.4.x/Common/build/moddev/artifacts/vanilla-26.4-1.jar \
#     assets/minecraft/shaders/core/text.fsh
```

```glsl
#version 330
#extension GL_ARB_separate_shader_objects : require

#ifdef AFFECTED_BY_FOG_AND_LIGHT
#include <minecraft:fog.glsl>
#endif

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:oit.glsl>

uniform sampler2D Sampler0;

#ifdef AFFECTED_BY_FOG_AND_LIGHT
layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
#endif

layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

vec4 calculateFinalColor(vec4 color) {
    #ifdef AFFECTED_BY_FOG_AND_LIGHT
    color = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
    #endif

    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif

    return color;
}

void main() {
    #ifdef IS_GRAYSCALE
    vec4 texColor = texture(Sampler0, texCoord0).rrrr;
    #else
    vec4 texColor = texture(Sampler0, texCoord0);
    #endif

    vec4 color = texColor * vertexColor * ColorModulator;

    if (color.a < 0.1) {
        discard;
    }

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    fragColor = calculateFinalColor(color);
    #endif
}
```

## 3. Intent to preserve

The only intended delta against vanilla `core/text.fsh` in 26.4 is the alpha discard cutoff,
including the two explaining comment lines:

```diff
-    if (color.a < 0.1) {
+    // Unlike vanilla, keep faint overlay fragments for the behind-walls pass: ARGB.white(0.125F) floors to 31/255
+    // vertex alpha, and notched overlay textures (alpha 26/64/128) land at 0.0124..0.0610, below vanilla's 0.1 cutoff.
+    if (color.a <= 0.0) {
         discard;
     }
```

Numeric rationale: `ARGB.white(0.125F)` floors to `31/255` vertex alpha; multiplying by the
notched overlay texture alphas gives `(31/255) * (26/255) = 0.0124`, `(31/255) * (64/255) = 0.0305`
and `(31/255) * (128/255) = 0.0610`. All are below vanilla's `0.1` cutoff and would be discarded;
`color.a <= 0.0` is the smallest sensible guard that keeps them and still discards zero-alpha
fragments. Do not raise the cutoff back to `0.1` and do not remove the `<= 0.0` guard.

### Inherited unchanged from vanilla

Everything else is copied verbatim from vanilla and must stay that way:

- the vanilla `minecraft:oit.glsl` include and the `OIT_ALPHA_ONLY` / `OIT_ACCUMULATE` / OIT
  macro handling (`executeAlphaOnlyPhase`, `sampleColorForAccumulation`);
- the `AFFECTED_BY_FOG_AND_LIGHT` fog include and `apply_fog` path, `IS_GRAYSCALE` handling and
  the `Dynamictransforms` `ColorModulator` multiply;
- the vertex layout (`vertexColor` location 2, `texCoord0` location 3), `Sampler0` and the vanilla
  `core/text` vertex shader (`withVertexShader("core/text")` stays untouched);
- the pipeline's bind group layouts (`PROJECTION`, `DYNAMIC_TRANSFORMS`, `SAMPLER0`),
  `DefaultVertexFormat.POSITION_TEX_COLOR`, `PrimitiveTopology.QUADS`, and the explicit
  `OIT_DEPTH_BOUNDS_SNIPPET` / `OIT_TRANSMITTANCE_SNIPPET` / `OIT_ACCUMULATE_SNIPPET` construction
  with `withDepthStencilState(Optional.empty())` applied after each snippet. Do **not** replace the
  explicit construction with `RenderPipelines.finishDynamicPipeline`; that variant was tested in
  game and reverted because behind-object health bar texture components disappeared.

### Residual vanilla discard to be aware of

Vanilla `oit.glsl`'s `executeAlphaOnlyPhase` still contains
`if (alpha < 0.01) { discard; }` for the `OIT_DEPTH_BOUNDS` stage (used when improved transparency
is enabled). The three notched overlay alpha values above are all above `0.01`, so they survive
the custom cutoff and the OIT depth-bounds stage, but anti-aliased edge pixels with even lower
alpha can still be dropped by vanilla's OIT depth-bounds pass. That is a vanilla `oit.glsl`
limitation, not a reason to alter the custom shader further; note it when investigating edge
pixel artifacts.

## 4. Porting steps (new Minecraft version)

1. **Locate the new vanilla shader** from the workspace-local vanilla jar for the new version
   (never `.gradle/caches`; keep the jar read in place and never extract into the checkout):

   ```sh
   unzip -p Common/build/moddev/artifacts/vanilla-<mc-version>-1.jar assets/minecraft/shaders/core/text.fsh
   ```

2. **Diff the previous vanilla vs new vanilla** to see the format migration (GLSL version,
   `#include` vs `#moj_import`, `layout(location = N)`, renamed built-ins/includes):

   ```sh
   diff <old-vanilla>/text.fsh <new-vanilla>/text.fsh
   ```

3. **Re-apply this mod's intent** (section 3) on top of the new vanilla file in
   `Common/src/main/resources/assets/healthbars/shaders/core/text_see_through.fsh`. Never copy
   the new vanilla file wholesale; never drop the `color.a <= 0.0` guard or its comment.

4. **Verify the delta** against the new vanilla file and confirm the custom guard is present:

   ```sh
   diff -u <new-vanilla>/text.fsh \
       Common/src/main/resources/assets/healthbars/shaders/core/text_see_through.fsh
   grep -n 'color.a <= 0.0\|Unlike vanilla' \
       Common/src/main/resources/assets/healthbars/shaders/core/text_see_through.fsh
   ```

   The diff must show only the alpha-cutoff hunk (plus a version-specific comment update if the
   numeric rationale changed); any other hunk is an unintended porting change.

5. **Confirm the pipeline still references the custom shader.** In
   `ModRenderPipelines#textSeeThroughPipeline` the fragment shader must be
   `HealthBars.id("core/text_see_through")` (never literal `"healthbars:..."`), while the vertex
   shader stays `"core/text"`. Update the Javadoc if the pipeline's target or intent changes.

6. **Compile and validate resources** (from the checkout root):

   ```sh
   ./gradlew :Common:compileJava :Fabric:compileJava :NeoForge:compileJava \
       --offline --console=plain --rerun-tasks
   ./gradlew :Fabric:validateAccessWidener --offline --console=plain --rerun-tasks
   python3 ~/Lokal/GitHub/multiloader-agentic-coding/tools/check_mod_style.py --minecraft <family> \
       Common/src/main/java/fuzs/healthbars/common/client/renderer/pipeline/ModRenderPipelines.java
   ```

   Also confirm the shader is packaged in the Common resources process output for both loaders.

7. **In-game checks** (Fabric launch, and opt-in NeoForge if the change is loader-sensitive):
   - behind-walls health bars enabled, improved transparency/Fabulous **on**: solid bar body,
     notched overlay pattern and text all render through walls without the overlay vanishing;
   - behind-walls **off**: normal world rendering unchanged;
   - improved transparency **off**: behind-walls bars still render normally;
   - no shader compile/link errors in the log.

## Checklist

- [ ] Extracted the new vanilla `core/text.fsh` from a workspace-local vanilla jar.
- [ ] Diffed old vanilla vs new vanilla to identify the format migration.
- [ ] Re-applied the mod's intent (only the `color.a <= 0.0` cutoff + comment) on top of the new vanilla file.
- [ ] Diff against new vanilla shows only the intended delta; result is **not** byte-identical to vanilla.
- [ ] `ModRenderPipelines#textSeeThroughPipeline` still uses `HealthBars.id("core/text_see_through")` for the fragment shader and vanilla `core/text` for the vertex shader.
- [ ] No `finishDynamicPipeline` route or access-widener entry was reintroduced.
- [ ] Compiled `:Common`, `:Fabric`, `:NeoForge` to 0 errors and passed `:Fabric:validateAccessWidener` and the style check.
- [ ] Built resources include `assets/healthbars/shaders/core/text_see_through.fsh` for both loaders.
- [ ] Visually verified in-game with improved transparency on/off and behind-walls on/off.

## Version history

- **26.4** (vanilla `assets/minecraft/shaders/core/text.fsh`, `#version 330` with
  `GL_ARB_separate_shader_objects` and `#include` directives): copy created with the
  `color.a <= 0.0` alpha-cutoff change. This is the first shader copy in health-bars; earlier
  releases rendered the behind-walls pass with vanilla `core/text` and had the same behind-walls
  overlay limitation.
