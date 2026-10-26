package net.liopyu.entityjs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.liopyu.entityjs.util.implementation.IEntityJS;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    @WrapOperation(method = "tickNonPassenger", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;tick()V"), require = 1)
    private void entityjs$tick(Entity entity, Operation<Void> original,
                               @Share("entityjs$cancelledTick") LocalBooleanRef cancelledTick) {
        cancelledTick.set(true);
        Runnable vanillaTick = () -> {
            original.call(entity);
            cancelledTick.set(false);
        };
        if (!(entity instanceof IEntityJS entityJs) || !entityJs.entityJs$beforeTick(vanillaTick)) {
            vanillaTick.run();
        }
    }

    @WrapOperation(method = "tickNonPassenger", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/event/EventHooks;fireEntityTickPost(Lnet/minecraft/world/entity/Entity;)V",
            remap = false), require = 1)
    private void entityjs$postTick(Entity entity, Operation<Void> original,
                                   @Share("entityjs$cancelledTick") LocalBooleanRef cancelledTick) {
        // A completed `superCall()` still gets its post event, even if the script is canceled
        if (!cancelledTick.get()) {
            original.call(entity);
        }
    }
}
