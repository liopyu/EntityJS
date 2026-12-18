package net.liopyu.entityjs.fabric;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.liopyu.entityjs.common.EntityJSMod;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJS;
import net.liopyu.entityjs.util.EventHandlers;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

public final class EntityJSFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        EntityJSMod.LOGGER.info("Loading EntityJS-Liopyu");
        EventHandlers.init();
        FabricSyncedData.init();
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob && !(entity instanceof IAnimatableJS)) {
                IAnimatableJS.postGoalEvents(mob, EntityType.getKey(mob.getType()).toString());
            }
        });
    }
}
