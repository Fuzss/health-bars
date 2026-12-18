package fuzs.healthbars.common.client.renderer.pipeline;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import fuzs.healthbars.common.HealthBars;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

public final class ModRenderPipelines {
    /**
     * @see net.minecraft.client.renderer.rendertype.RenderTypes#TEXT_SEE_THROUGH
     */
    private static final Function<Identifier, RenderType> TEXT_SEE_THROUGH = Util.memoize(texture -> RenderType.create(
            HealthBars.id("text_see_through").toString(),
            RenderSetup.builder(ModRenderPipelines::textSeeThroughPipeline)
                    .withTexture("Sampler0", texture)
                    .useLightmap()
                    .createRenderSetup()));

    private ModRenderPipelines() {
        // NO-OP
    }

    /**
     * OIT-capable equivalent of the vanilla see-through text pipeline, required since custom geometry drawn with a
     * render type that has blending enabled is routed to the improved transparency phase. Vanilla see-through text
     * avoids that by using a dedicated render pass, which is not available for custom geometry.
     * <p>
     * Keeps the vanilla {@code minecraft:core/text} vertex shader and uses a custom fragment shader. The fragment
     * shader mirrors vanilla {@code minecraft:core/text.fsh}, except that its alpha discard cutoff is lowered so the
     * faint behind-walls overlay of translucent notched health bar sprites is not discarded before blending/OIT.
     *
     * @see RenderPipelines#text(RenderPipelines.TextParameters)
     * @see RenderPipelines#finishDynamicPipeline(RenderPipeline.Builder, String, boolean, OitStage, Consumer,
     *         Consumer, Consumer, Consumer, String)
     */
    public static RenderPipeline textSeeThroughPipeline(@Nullable OitStage stage) {
        return RenderPipelines.dynamicPipeline(stage,
                HealthBars.id("text_see_through").toString(),
                (@Nullable OitStage oitStage) -> {
                    RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
                            .withBindGroupLayout(BindGroupLayouts.PROJECTION)
                            .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
                            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
                            .withVertexShader("core/text")
                            .withFragmentShader(HealthBars.id("core/text_see_through"))
                            .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                            .withPrimitiveTopology(PrimitiveTopology.QUADS);
                    if (oitStage != null) {
                        switch (oitStage) {
                            case DEPTH_BOUNDS -> builder.withSnippet(RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET);
                            case TRANSMITTANCE -> builder.withSnippet(RenderPipelines.OIT_TRANSMITTANCE_SNIPPET);
                            case ACCUMULATE -> builder.withSnippet(RenderPipelines.OIT_ACCUMULATE_SNIPPET);
                        }

                        builder.withLocation(
                                "pipeline/oit_" + oitStage.name().toLowerCase(Locale.ROOT) + "_text_see_through_"
                                        + HealthBars.MOD_ID);
                    } else {
                        builder.withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT));
                        builder.withLocation("pipeline/text_see_through_" + HealthBars.MOD_ID);
                    }

                    return builder.withDepthStencilState(Optional.empty()).build();
                });
    }

    /**
     * @see net.minecraft.client.renderer.rendertype.RenderTypes#textSeeThrough(Identifier)
     */
    public static RenderType textSeeThrough(Identifier texture) {
        return TEXT_SEE_THROUGH.apply(texture);
    }
}
