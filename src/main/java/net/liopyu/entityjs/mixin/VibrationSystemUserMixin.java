package net.liopyu.entityjs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.liopyu.entityjs.builders.modification.ModifyEntityBuilder;
import net.liopyu.entityjs.events.EntityModificationEventJS;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.liopyu.entityjs.util.EntityJSUtils;
import net.liopyu.entityjs.util.overrides.CallbackUtils;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = VibrationSystem.User.class, remap = true)
public interface VibrationSystemUserMixin {
    @WrapOperation(method = "isValidVibration", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;dampensVibrations()Z"), require = 1)
    private boolean entityjs$dampensVibrationsAtListener(Entity source, Operation<Boolean> original) {
        boolean vanilla = original.call(source);
        if (EntityJSUtils.handlesOwnEntityJsCallbacks(source)) {
            return vanilla;
        }
        Object builderObject = EntityModificationEventJS.getOrCreate(source.getType(), source).getBuilder();
        if (!(builderObject instanceof ModifyEntityBuilder builder) || builder.dampensVibrations == null) {
            return vanilla;
        }

        CallbackInfoReturnable<Boolean> cir = new CallbackInfoReturnable<>("dampensVibrations", true, vanilla);
        Object result = CallbackUtils.with("dampensVibrations", cir, () -> vanilla,
                () -> builder.dampensVibrations.test(source));
        if (result instanceof Boolean value) {
            return value;
        }
        EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for dampensVibrations from entity: "
                + source.getType() + ". Value: " + result + ". Must be a boolean. Defaulting to " + vanilla);
        return vanilla;
    }
}
