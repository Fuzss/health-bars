package fuzs.healthbars.common.init;

import fuzs.puzzleslib.common.api.init.v4.ContentRegistrationHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;

public class ModTags {
    public static class EntityTypes {
        public static final TagKey<EntityType<?>> BOSSES_ENTITY_TYPE_TAG = registerCommon("bosses");

        private static TagKey<EntityType<?>> registerCommon(String name) {
            return TagKey.create(Registries.ENTITY_TYPE, ContentRegistrationHelper.commonId(name));
        }
    }
}
