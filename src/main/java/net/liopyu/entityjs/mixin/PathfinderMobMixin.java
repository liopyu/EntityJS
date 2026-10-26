package net.liopyu.entityjs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.liopyu.entityjs.builders.modification.ModifyPathfinderMobBuilder;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSUtils;
import net.liopyu.entityjs.util.overrides.CallbackUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Supplier;

import static net.liopyu.entityjs.events.EntityModificationEventJS.getOrCreate;

@Mixin(value = PathfinderMob.class, remap = true)
public abstract class PathfinderMobMixin/*implements IModifyEntityJS*/ {

    @Unique
    public Object entityJs$builder;

    /* @Override
     public ModifyPathfinderMobBuilder entityJs$getBuilder() {
         return entityJs$builder instanceof ModifyPathfinderMobBuilder ? (ModifyPathfinderMobBuilder) entityJs$builder : null;
     }*/
    @Unique
    private Object entityJs$entityObject = this;

    @Unique
    private PathfinderMob entityJs$getLivingEntity() {
        return (PathfinderMob) entityJs$entityObject;
    }

    @Unique
    private String entityJs$entityName() {
        return entityJs$getLivingEntity().getType().toString();
    }

    @Unique
    private Object entityJs$withReturnFallback(String fieldName, CallbackInfoReturnable<?> cir, Supplier<Object> callback) {
        return CallbackUtils.with(fieldName, cir, cir::getReturnValue, callback);
    }

    @Inject(method = "<init>", at = @At("RETURN"), remap = true)
    private void entityjs$onMobInit(EntityType<?> pEntityType, Level pLevel, CallbackInfo ci) {
        var entityType = entityJs$getLivingEntity().getType();
        if (EntityJSUtils.handlesOwnEntityJsCallbacks(entityJs$getLivingEntity())) {
            entityJs$builder = null;
            return;
        }

        var eventJS = getOrCreate(entityType, entityJs$getLivingEntity());
        entityJs$builder = eventJS.getBuilder();
    }

    @WrapOperation(method = {
            "getWalkTargetValue(Lnet/minecraft/core/BlockPos;)F",
            "checkSpawnRules(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/EntitySpawnReason;)Z"
    }, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/PathfinderMob;getWalkTargetValue(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/LevelReader;)F"), require = 2)
    private float entityjs$walkTargetValueAtUse(PathfinderMob mob, BlockPos pos, LevelReader level,
                                                Operation<Float> original) {
        float vanilla = original.call(mob, pos, level);
        if (!(entityJs$builder instanceof ModifyPathfinderMobBuilder builder) || builder.walkTargetValue == null) {
            return vanilla;
        }
        CallbackInfoReturnable<Float> cir = new CallbackInfoReturnable<>("walkTargetValue", true, vanilla);
        ContextUtils.EntityBlockPosLevelContext context = new ContextUtils.EntityBlockPosLevelContext(pos, level, mob);
        Object value = EntityJSHelperClass.convertObjectToDesired(
                entityJs$withReturnFallback("walkTargetValue", cir, () -> builder.walkTargetValue.apply(context)), "float");
        if (value instanceof Float result) {
            return result;
        }
        EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for walkTargetValue from entity: "
                + entityJs$entityName() + ". Value: " + value + ". Must be a float. Defaulting to " + vanilla);
        return vanilla;
    }

    @WrapOperation(method = "closeRangeLeashBehaviour", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/PathfinderMob;shouldStayCloseToLeashHolder()Z"), require = 1)
    private boolean entityjs$shouldStayCloseAtLeashUse(PathfinderMob mob, Operation<Boolean> original) {
        boolean vanilla = original.call(mob);
        if (!(entityJs$builder instanceof ModifyPathfinderMobBuilder builder)
                || builder.shouldStayCloseToLeashHolder == null) {
            return vanilla;
        }
        CallbackInfoReturnable<Boolean> cir = new CallbackInfoReturnable<>("shouldStayCloseToLeashHolder", true, vanilla);
        Object value = entityJs$withReturnFallback("shouldStayCloseToLeashHolder", cir,
                () -> builder.shouldStayCloseToLeashHolder.test(mob));
        if (value instanceof Boolean result) {
            return result;
        }
        EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for shouldStayCloseToLeashHolder from entity: "
                + entityJs$entityName() + ". Value: " + value + ". Must be a boolean. Defaulting to " + vanilla);
        return vanilla;
    }

    @WrapOperation(method = "closeRangeLeashBehaviour", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/PathfinderMob;followLeashSpeed()D"), require = 1)
    private double entityjs$followLeashSpeedAtNavigation(PathfinderMob mob, Operation<Double> original) {
        double vanilla = original.call(mob);
        if (entityJs$builder instanceof ModifyPathfinderMobBuilder builder && builder.followLeashSpeed != null) {
            return builder.followLeashSpeed;
        }
        return vanilla;
    }
}
