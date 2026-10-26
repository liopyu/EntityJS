package net.liopyu.entityjs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.liopyu.entityjs.builders.modification.ModifyEntityBuilder;
import net.liopyu.entityjs.builders.modification.ModifyLivingEntityBuilder;
import net.liopyu.entityjs.events.EntityModificationEventJS;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.liopyu.entityjs.util.EntityJSUtils;
import net.liopyu.entityjs.util.overrides.CallbackUtils;
import net.liopyu.entityjs.util.overrides.BlockingDurationOverride;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Player.class, remap = true)
public abstract class PlayerMixin {
    @WrapOperation(method = "cannotAttack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;isAttackable()Z"), require = 1)
    private boolean entityjs$isAttackableAtAttack(Entity target, Operation<Boolean> original) {
        boolean vanilla = original.call(target);
        if (EntityJSUtils.handlesOwnEntityJsCallbacks(target)) {
            return vanilla;
        }
        Object builderObject = EntityModificationEventJS.getOrCreate(target.getType(), target).getBuilder();
        if (builderObject instanceof ModifyEntityBuilder builder && builder.isAttackable != null) {
            return builder.isAttackable;
        }
        return vanilla;
    }

    @WrapOperation(method = "blockUsingItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getSecondsToDisableBlocking()F"), require = 1)
    private float entityjs$secondsToDisableBlockingAtBlock(LivingEntity attacker, Operation<Float> original) {
        return BlockingDurationOverride.query(attacker, () -> original.call(attacker), vanilla -> {
            if (EntityJSUtils.handlesOwnEntityJsCallbacks(attacker)) {
                return vanilla;
            }
            Object builderObject = EntityModificationEventJS.getOrCreate(attacker.getType(), attacker).getBuilder();
            if (!(builderObject instanceof ModifyLivingEntityBuilder builder) || builder.secondsToDisableBlocking == null) {
                return vanilla;
            }

            CallbackInfoReturnable<Float> cir = new CallbackInfoReturnable<>("getSecondsToDisableBlocking", true, vanilla);
            Object result = EntityJSHelperClass.convertObjectToDesired(
                    CallbackUtils.with("secondsToDisableBlocking", cir, () -> vanilla,
                            () -> builder.secondsToDisableBlocking.apply(attacker)),
                    "float");
            if (result instanceof Float seconds) {
                return seconds;
            }
            EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for secondsToDisableBlocking from entity: "
                    + attacker.getType() + ". Value: " + result + ". Must be a float. Defaulting to " + vanilla);
            return vanilla;
        });
    }
}