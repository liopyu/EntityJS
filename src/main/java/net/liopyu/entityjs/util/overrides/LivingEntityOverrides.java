package net.liopyu.entityjs.util.overrides;

import net.liopyu.entityjs.util.BooleanCallback;

import net.liopyu.entityjs.builders.living.BaseLivingEntityBuilder;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJS;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.liopyu.entityjs.util.overrides.OverrideUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

public final class LivingEntityOverrides {
    private LivingEntityOverrides() {
    }

    public static <T extends LivingEntity & IAnimatableJS> void tick(T entity, BaseLivingEntityBuilder<T> builder, Runnable fallback) {
        fallback.run();
        if (builder == null || builder.tick == null) {
            return;
        }
        OverrideUtils.withAlreadyCalled(() ->
                EntityJSHelperClass.consumerCallback(builder.tick, entity, "[EntityJS]: Error in " + entityName(entity) + "builder for field: tick."));
    }

    public static <T extends LivingEntity & IAnimatableJS> void onAddedToLevel(T entity, BaseLivingEntityBuilder<T> builder, Runnable fallback) {
        afterSuper(entity, builder == null ? null : builder.onAddedToWorld, "onAddedToWorld", fallback);
    }

    public static <T extends LivingEntity & IAnimatableJS> void onRemovedFromLevel(T entity, BaseLivingEntityBuilder<T> builder, Runnable fallback) {
        beforeSuper(entity, builder == null ? null : builder.onRemovedFromWorld, "onRemovedFromWorld", fallback);
    }

    public static <T extends LivingEntity & IAnimatableJS> void setSprinting(T entity, BaseLivingEntityBuilder<T> builder, Runnable fallback) {
        beforeSuper(entity, builder == null ? null : builder.onSprint, "onSprint", fallback);
    }

    public static <T extends LivingEntity & IAnimatableJS> void rideTick(T entity, BaseLivingEntityBuilder<T> builder, Runnable fallback) {
        afterSuper(entity, builder == null ? null : builder.rideTick, "rideTick", fallback);
    }

    public static <T extends LivingEntity & IAnimatableJS> void onClientRemoval(T entity, BaseLivingEntityBuilder<T> builder, Runnable fallback) {
        beforeSuper(entity, builder == null ? null : builder.onClientRemoval, "onClientRemoval", fallback);
    }

    public static <T extends LivingEntity & IAnimatableJS> void lavaHurt(T entity, BaseLivingEntityBuilder<T> builder, Runnable fallback) {
        beforeSuper(entity, builder == null ? null : builder.lavaHurt, "lavaHurt", fallback);
    }

    public static <T extends LivingEntity & IAnimatableJS> void playerTouch(T entity, BaseLivingEntityBuilder<T> builder, Player player, Runnable fallback) {
        if (builder == null || builder.playerTouch == null) {
            fallback.run();
            return;
        }

        var context = new ContextUtils.PlayerEntityContext(player, entity);
        OverrideUtils.with(() -> {
            fallback.run();
            return null;
        }, () -> EntityJSHelperClass.consumerCallback(builder.playerTouch, context, "[EntityJS]: Error in " + entityName(entity) + "builder for field: playerTouch."));
    }

    public static <T extends LivingEntity & IAnimatableJS> boolean canCollideWith(T entity, BaseLivingEntityBuilder<T> builder, Entity other, BooleanSupplier fallback) {
        if (builder == null || builder.canCollideWith == null) {
            return fallback.getAsBoolean();
        }

        var context = new ContextUtils.CollidingEntityContext(entity, other);
        try {
            Object result = OverrideUtils.with(fallback::getAsBoolean, () -> builder.canCollideWith.test(context));
            Object converted = EntityJSHelperClass.convertObjectToDesired(result, "boolean");
            return converted instanceof Boolean bool ? bool : fallback.getAsBoolean();
        } catch (Exception e) {
            EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Exception in " + entityName(entity) + " builder for field: canCollideWith. Defaulting to " + fallback.getAsBoolean(), e);
            return fallback.getAsBoolean();
        }
    }

    public static <T extends LivingEntity & IAnimatableJS> boolean canFreeze(T entity, BaseLivingEntityBuilder<T> builder, BooleanSupplier fallback) {
        return booleanOverride(entity, builder == null ? null : builder.canFreeze, "canFreeze", fallback);
    }

    public static <T extends LivingEntity & IAnimatableJS> boolean isFreezing(T entity, BaseLivingEntityBuilder<T> builder, BooleanSupplier fallback) {
        return booleanOverride(entity, builder == null ? null : builder.isFreezing, "isFreezing", fallback);
    }

    public static <T extends LivingEntity & IAnimatableJS> boolean isCurrentlyGlowing(T entity, BaseLivingEntityBuilder<T> builder, BooleanSupplier fallback) {
        return booleanOverride(entity, builder == null ? null : builder.isCurrentlyGlowing, "isCurrentlyGlowing", fallback);
    }

    public static <T extends LivingEntity & IAnimatableJS> boolean dampensVibrations(T entity, BaseLivingEntityBuilder<T> builder, BooleanSupplier fallback) {
        return booleanOverride(entity, builder == null ? null : builder.dampensVibrations, "dampensVibrations", fallback);
    }

    public static <T extends LivingEntity & IAnimatableJS> boolean showVehicleHealth(T entity, BaseLivingEntityBuilder<T> builder, BooleanSupplier fallback) {
        return booleanOverride(entity, builder == null ? null : builder.showVehicleHealth, "showVehicleHealth", fallback);
    }

    public static <T extends LivingEntity & IAnimatableJS> boolean canAttack(T entity, BaseLivingEntityBuilder<T> builder, LivingEntity target, BooleanSupplier fallback) {
        boolean result = fallback.getAsBoolean();
        if (!result || builder == null) {
            return result;
        }

        if (builder.canAttack != null) {
            var context = new ContextUtils.LivingEntityContext(entity, target);
            result = booleanFilter(entity, builder.canAttack, context, "canAttack", result);
        }
        if (result && builder.canAttackType != null) {
            var context = new ContextUtils.EntityTypeEntityContext(entity, target.getType());
            result = booleanFilter(entity, builder.canAttackType, context, "canAttackType", result);
        }
        return result;
    }

    public static <T extends LivingEntity & IAnimatableJS> float sanitizeScale(T entity, BaseLivingEntityBuilder<T> builder, Supplier<Float> fallback) {
        return floatOverride(entity, builder == null ? null : builder.scale, "scale", fallback);
    }

    public static <T extends LivingEntity & IAnimatableJS> float getSecondsToDisableBlocking(T entity, BaseLivingEntityBuilder<T> builder, Supplier<Float> fallback) {
        return floatOverride(entity, builder == null ? null : builder.secondsToDisableBlocking, "secondsToDisableBlocking", fallback);
    }

    public static <T extends LivingEntity & IAnimatableJS> boolean canTeleport(T entity, BaseLivingEntityBuilder<T> builder, Level from, Level to, BooleanSupplier fallback) {
        boolean result = fallback.getAsBoolean();
        if (!result || builder == null || builder.canTeleport == null) {
            return result;
        }

        var context = new ContextUtils.TeleportContext(entity, from, to);
        return booleanFilter(entity, builder.canTeleport, context, "canTeleport", result);
    }

    public static SoundEvent resolveEatingSound(LivingEntity entity, Object configuredSound, SoundEvent fallback) {
        if (!(configuredSound instanceof Identifier soundId)) {
            return fallback;
        }

        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.getValue(soundId);
        if (sound != null) {
            return sound;
        }
        EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Unknown eatingSound from entity: " + entityName(entity) + ". Value: " + soundId + ". Defaulting to the item's consumable sound.");
        return fallback;
    }

    public static boolean isPushable(BaseLivingEntityBuilder<?> builder) {
        return builder != null && builder.isPushable;
    }

    private static <T extends LivingEntity & IAnimatableJS> void afterSuper(T entity, Consumer<LivingEntity> callback, String fieldName, Runnable fallback) {
        fallback.run();
        if (callback == null) {
            return;
        }
        OverrideUtils.withAlreadyCalled(() ->
                EntityJSHelperClass.consumerCallback(callback, entity, "[EntityJS]: Error in " + entityName(entity) + "builder for field: " + fieldName + "."));
    }

    private static <T extends LivingEntity & IAnimatableJS> void beforeSuper(T entity, Consumer<LivingEntity> callback, String fieldName, Runnable fallback) {
        if (callback == null) {
            fallback.run();
            return;
        }

        boolean called = OverrideUtils.with(() -> {
            fallback.run();
            return null;
        }, () -> EntityJSHelperClass.consumerCallback(callback, entity, "[EntityJS]: Error in " + entityName(entity) + "builder for field: " + fieldName + "."));
        if (!called) {
            fallback.run();
        }
    }

    private static <T extends LivingEntity & IAnimatableJS> boolean booleanOverride(T entity, BooleanCallback<LivingEntity> callback, String fieldName, BooleanSupplier fallback) {
        if (callback == null) {
            return fallback.getAsBoolean();
        }

        try {
            Object result = OverrideUtils.with(fallback::getAsBoolean, () -> callback.test(entity));
            Object converted = EntityJSHelperClass.convertObjectToDesired(result, "boolean");
            return converted instanceof Boolean bool ? bool : fallback.getAsBoolean();
        } catch (Exception e) {
            EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Exception in " + entityName(entity) + " builder for field: " + fieldName + ". Defaulting to " + fallback.getAsBoolean(), e);
            return fallback.getAsBoolean();
        }
    }

    private static <T extends LivingEntity & IAnimatableJS, C> boolean booleanFilter(T entity, BooleanCallback<C> callback, C context, String fieldName, boolean fallback) {
        try {
            Object result = OverrideUtils.with(() -> fallback, () -> callback.test(context));
            Object converted = EntityJSHelperClass.convertObjectToDesired(result, "boolean");
            if (converted instanceof Boolean bool) {
                return fallback && bool;
            }
            EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for " + fieldName + " from entity: " + entityName(entity) + ". Value: " + result + ". Must be a boolean. Defaulting to " + fallback);
        } catch (Exception e) {
            EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Exception in " + entityName(entity) + " builder for field: " + fieldName + ". Defaulting to " + fallback, e);
        }
        return fallback;
    }

    private static <T extends LivingEntity & IAnimatableJS> float floatOverride(T entity, Function<LivingEntity, Object> callback, String fieldName, Supplier<Float> fallback) {
        float fallbackValue = fallback.get();
        if (callback == null) {
            return fallbackValue;
        }

        try {
            Object result = OverrideUtils.with(() -> fallbackValue, () -> callback.apply(entity));
            Object converted = EntityJSHelperClass.convertObjectToDesired(result, "float");
            if (converted instanceof Float value) {
                return value;
            }
            EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for " + fieldName + " from entity: " + entityName(entity) + ". Value: " + result + ". Must be a float. Defaulting to " + fallbackValue);
        } catch (Exception e) {
            EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Exception in " + entityName(entity) + " builder for field: " + fieldName + ". Defaulting to " + fallbackValue, e);
        }
        return fallbackValue;
    }

    private static String entityName(Entity entity) {
        return entity.getType().toString();
    }
}
