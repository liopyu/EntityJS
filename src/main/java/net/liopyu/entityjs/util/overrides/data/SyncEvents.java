package net.liopyu.entityjs.util.overrides.data;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber
public class SyncEvents {
    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) {
            Net.sendAllTo(player, player.getUUID(), ServerCache.getAll(player), ServerCache.getTypes(player));
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer player) {
            Net.sendAllTo(player, player.getUUID(), ServerCache.getAll(player), ServerCache.getTypes(player));
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking e) {
        var ent = e.getTarget();
        if (ent instanceof Entity && e.getEntity() instanceof ServerPlayer sp) {
            var vals = ServerCache.getAll(ent);
            var types = ServerCache.getTypes(ent);
            Net.sendAllTo(sp, ent.getUUID(), vals, types);
        }
    }

    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent e) {
        if (e.getLevel().isClientSide()) {
            ClientCache.remove(e.getEntity().getUUID());
        }
    }
}