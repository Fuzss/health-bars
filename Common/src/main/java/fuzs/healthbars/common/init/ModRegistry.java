package fuzs.healthbars.common.init;

import fuzs.healthbars.common.HealthBars;
import fuzs.healthbars.common.world.entity.HealthTracker;
import fuzs.puzzleslib.common.api.attachment.v4.DataAttachmentRegistry;
import fuzs.puzzleslib.common.api.attachment.v4.DataAttachmentType;
import fuzs.puzzleslib.common.api.init.v4.registrar.RegistryManager;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.entity.Entity;

public class ModRegistry {
    static final RegistryManager REGISTRIES = RegistryManager.from(HealthBars.MOD_ID);
    public static final Holder.Reference<SimpleParticleType> DAMAGE_VALUE_PARTICLE_TYPE = REGISTRIES.registerParticleType(
            "damage_value");
    public static final DataAttachmentType<Entity, HealthTracker> HEALTH_TRACKER_ATTACHMENT_TYPE = DataAttachmentRegistry.<HealthTracker>entityBuilder()
            .build(HealthBars.id("health_tracker"));

    public static void bootstrap() {
        // NO-OP
    }
}
