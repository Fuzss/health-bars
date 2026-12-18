package fuzs.healthbars.common.client;

import fuzs.healthbars.common.HealthBars;
import fuzs.healthbars.common.client.handler.*;
import fuzs.healthbars.common.client.particle.DamageValueParticle;
import fuzs.healthbars.common.client.particle.DamageValueParticleGroup;
import fuzs.healthbars.common.client.renderer.pipeline.ModRenderPipelines;
import fuzs.healthbars.common.init.ModRegistry;
import fuzs.puzzleslib.common.api.client.core.v1.ClientModConstructor;
import fuzs.puzzleslib.common.api.client.core.v1.context.BuiltInClientContentContext;
import fuzs.puzzleslib.common.api.client.core.v1.context.KeyMappingsContext;
import fuzs.puzzleslib.common.api.client.core.v2.context.HudLayersContext;
import fuzs.puzzleslib.common.api.client.core.v2.context.ParticleGroupsContext;
import fuzs.puzzleslib.common.api.client.core.v2.context.RenderPipelinesContext;
import fuzs.puzzleslib.common.api.client.event.v1.ClientTickEvents;
import fuzs.puzzleslib.common.api.client.event.v1.renderer.ComputeFieldOfViewCallback;
import fuzs.puzzleslib.common.api.client.event.v1.renderer.ExtractEntityRenderStateCallback;
import fuzs.puzzleslib.common.api.client.event.v1.renderer.SubmitNameTagCallback;
import fuzs.puzzleslib.common.api.event.v1.entity.EntityTickEvents;

public class HealthBarsClient implements ClientModConstructor {

    @Override
    public void onConstructMod() {
        registerEventHandlers();
    }

    private static void registerEventHandlers() {
        ComputeFieldOfViewCallback.EVENT.register(PickEntityHandler::onComputeFieldOfView);
        ClientTickEvents.START.register(PickEntityHandler::onStartClientTick);
        ExtractEntityRenderStateCallback.EVENT.register(InLevelRenderingHandler::onExtractEntityRenderState);
        SubmitNameTagCallback.EVENT.register(InLevelRenderingHandler::onSubmitNameTag);
        EntityTickEvents.END.register(HealthTrackerHandler::onEndEntityTick);
    }

    @Override
    public void onRegisterRenderPipelines(RenderPipelinesContext context) {
        context.registerOitPipeline(ModRenderPipelines::textSeeThroughPipeline);
    }

    @Override
    public void onRegisterBuiltInClientContent(BuiltInClientContentContext context) {
        context.registerParticleProvider(ModRegistry.DAMAGE_VALUE_PARTICLE_TYPE, new DamageValueParticle.Provider());
    }

    @Override
    public void onRegisterParticleGroups(ParticleGroupsContext context) {
        context.registerParticleGroup(DamageValueParticleGroup.GROUP, DamageValueParticleGroup::new);
    }

    @Override
    public void onRegisterKeyMappings(KeyMappingsContext context) {
        KeyBindingHandler.onRegisterKeyMappings(context);
    }

    @Override
    public void onRegisterHudLayers(HudLayersContext context) {
        context.registerHudLayer(HudLayersContext.BOSS_BAR,
                HealthBars.id("health_bar"),
                GuiRenderingHandler::submitHealthBar);
    }
}
