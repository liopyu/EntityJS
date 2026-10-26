package net.liopyu.entityjs.mixin;

import dev.latvian.mods.rhino.util.RemapForJS;

import dev.latvian.mods.rhino.util.HideFromJS;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.liopyu.entityjs.builders.modification.ModifyLivingEntityBuilder;
import net.liopyu.entityjs.util.overrides.ScopedVariable;
import net.liopyu.entityjs.builders.modification.ModifyEntityBuilder;
import net.liopyu.entityjs.builders.misc.CustomEntityJSBuilder;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJS;
import net.liopyu.entityjs.entities.nonliving.entityjs.IAnimatableJSNL;
import net.liopyu.entityjs.entities.nonliving.entityjs.IArrowEntityJS;
import net.liopyu.entityjs.entities.nonliving.entityjs.IProjectileEntityJS;
import net.liopyu.entityjs.entities.nonliving.entityjs.PartEntityJS;
import net.liopyu.entityjs.util.overrides.OverrideUtils;
import net.liopyu.entityjs.events.AddGoalSelectorsEventJS;
import net.liopyu.entityjs.events.AddGoalTargetsEventJS;

import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.liopyu.entityjs.util.overrides.CallbackUtils;
import net.liopyu.entityjs.util.overrides.ICallbackWrapperCache;
import net.liopyu.entityjs.util.EntityJSUtils;
import net.liopyu.entityjs.util.EntitySerializerType;
import net.liopyu.entityjs.util.EventHandlers;
import net.liopyu.entityjs.util.overrides.data.*;
import net.liopyu.entityjs.util.implementation.IEntityJS;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.*;
import java.util.function.Supplier;
import java.util.function.Consumer;

import static net.liopyu.entityjs.events.EntityModificationEventJS.*;

@Mixin(value = Entity.class, remap = true)
public abstract class EntityMixin implements IEntityJS, ICallbackWrapperCache {
    @Shadow
    protected abstract void playStepSound(BlockPos pPos, BlockState pState);

    @Shadow
    protected abstract void onFlap();

    @Shadow
    protected abstract void processFlappingMovement();

    @Shadow
    protected abstract void doWaterSplashEffect();

    @Shadow
    protected abstract void playSwimSound(float volume);

    @Shadow
    protected abstract void playMuffledStepSound(BlockState state, BlockPos pos);

    @Shadow
    protected abstract void playCombinationStepSounds(BlockState primary, BlockState secondary, BlockPos primaryPos, BlockPos secondaryPos);

    @Shadow
    protected abstract void positionRider(Entity passenger, Entity.MoveFunction moveFunction);


    @Unique
    private Object entityJs$builder;
    @Unique
    private Map<Object, Object> entityJs$callbackWrappers;


    @Unique
    private Object entityJs$entityObject = this;
    @Unique
    private EntityJSHelperClass.EntityMovementTracker entityJs$movementTracker;
    private boolean entityJs$isMoving = false;
    @Unique
    private static final ScopedVariable<Map.Entry<Entity, String>> entityJs$baseOperation = new ScopedVariable<>();

    @Unique
    private Entity entityJs$getLivingEntity() {
        return (Entity) (Object) this;
    }


    @Unique
    private String entityJs$entityName() {
        return entityJs$getLivingEntity().getType().toString();
    }

    @Unique
    private void entityJs$withAlreadyCalled(String fieldName, Runnable callback) {
        entityJs$withAlreadyCalled(fieldName, null, callback);
    }

    @Unique
    private void entityJs$withAlreadyCalled(String fieldName, CallbackInfo ci, Runnable callback) {
        CallbackUtils.withAlreadyCalled(fieldName, ci, null, callback);
    }

    @Unique
    private void entityJs$withMixinFallback(String fieldName, CallbackInfo ci, Runnable vanilla, Runnable callback) {
        CallbackUtils.with(fieldName, ci, () -> {
            ci.cancel();
            try (var scope = entityJs$baseOperation.push(Map.entry(entityJs$getLivingEntity(), fieldName))) {
                OverrideUtils.runWithoutFallback(vanilla);
            }
            return null;
        }, callback);
    }

    @Unique
    private Object entityJs$withReturnFallback(String fieldName, CallbackInfoReturnable<?> cir, Supplier<Object> callback) {
        return CallbackUtils.with(fieldName, cir, cir::getReturnValue, callback);
    }

    @Inject(method = "<init>", at = @At("RETURN"), remap = true)
    private void entityjs$onEntityInit(EntityType<?> pEntityType, Level pLevel, CallbackInfo ci) {
        var entityType = entityJs$getLivingEntity().getType();
        if (EntityJSUtils.handlesOwnEntityJsCallbacks(entityJs$getLivingEntity())) {
            entityJs$builder = null;
            entityJs$movementTracker = new EntityJSHelperClass.EntityMovementTracker();
            return;
        }

        var eventJS = getOrCreate(entityType, entityJs$getLivingEntity());
        entityJs$builder = eventJS.getBuilder();
        var customBuilder = EntityJSUtils.getEntityBuilder(pEntityType);
        if (!(entityJs$getLivingEntity() instanceof LivingEntity) && customBuilder instanceof CustomEntityJSBuilder) {
            var rl = BuiltInRegistries.ENTITY_TYPE.getKey(entityType);
            applyCustomModifierIfNeeded(rl, (ModifyEntityBuilder) entityJs$builder);
        }
        eventJS.postModifyEventIfNeeded();
        entityJs$movementTracker = new EntityJSHelperClass.EntityMovementTracker();
    }

    @Override
    @HideFromJS
    public Object entityJs$getCachedCallbackWrapper(Object key) {
        return entityJs$callbackWrappers == null ? null : entityJs$callbackWrappers.get(key);
    }

    @Override
    @HideFromJS
    public void entityJs$putCachedCallbackWrapper(Object key, Object wrapper) {
        if (entityJs$callbackWrappers == null) {
            entityJs$callbackWrappers = new WeakHashMap<>();
        }
        entityJs$callbackWrappers.put(key, wrapper);
    }

    @Unique
    private boolean entityJs$definedOnce;

    @Unique
    private static EntitySerializerType entityjs$inferType(Object v) {
        if (v instanceof Byte) return EntitySerializerType.BYTE;
        if (v instanceof Integer) return EntitySerializerType.INT;
        if (v instanceof Long) return EntitySerializerType.LONG;
        if (v instanceof Float || v instanceof Double) return EntitySerializerType.FLOAT;
        if (v instanceof java.util.UUID) return EntitySerializerType.UUID;
        if (v instanceof Boolean) return EntitySerializerType.BOOLEAN;
        if (v instanceof net.minecraft.nbt.CompoundTag) return EntitySerializerType.COMPOUND_TAG;
        if (v instanceof org.joml.Vector3f || v instanceof org.joml.Vector3d || v instanceof net.minecraft.world.phys.Vec3 || v instanceof net.minecraft.core.Vec3i)
            return EntitySerializerType.VECTOR3;
        if (v instanceof org.joml.Quaternionf) return EntitySerializerType.QUATERNION;
        return EntitySerializerType.STRING;
    }

    @Unique
    private static boolean entityjs$isServerSyncedDataSide(Entity entity) {
        return !entity.level().isClientSide();
    }

    @Unique
    @RemapForJS("addSyncedData")
    public void entityJs$addSyncedData(EntitySerializerType type, String name, Object initial) {
        Entity self = (Entity) (Object) this;
        if (!entityjs$isServerSyncedDataSide(self)) return;
        Tag tag = NbtConvert.toTag(type, initial);
        ServerCache.ensure(self, name, tag, type);
    }


    @Unique
    @RemapForJS("setSyncedData")
    public void entityJs$setSyncedData(String name, Object value) {
        Entity self = (Entity) (Object) this;
        if (!entityjs$isServerSyncedDataSide(self)) return;
        UUID id = self.getUUID();

        var optType = SavedDataJS.get((ServerLevel) self.level()).getType(id, name);

        EntitySerializerType type = optType.orElseGet(() -> entityjs$inferType(value));
        Tag tag = NbtConvert.toTag(type, value);

        if (optType.isEmpty()) {
            ServerCache.ensure(self, name, tag, type);
        } else {
            ServerCache.set(self, name, tag);
        }
    }

    @Unique
    @RemapForJS("getSyncedData")
    public Object entityJs$getSyncedData(String name) {
        Entity self = (Entity) (Object) this;
        UUID id = self.getUUID();

        if (self.level().isClientSide()) {
            var opt = ClientCache.getType(id, name);
            var tag = ClientCache.get(id, name);
            if (tag == null) return null;
            if (opt.isEmpty()) return tag;
            try {
                return NbtConvert.fromTag(opt.get(), tag);
            } catch (ClassCastException ex) {
                return tag;
            }
        } else {
            var opt = SavedDataJS.get((ServerLevel) self.level()).getType(id, name);
            var tag = ServerCache.get(self, name);
            if (tag == null) return null;
            if (opt.isEmpty()) return tag;
            try {
                return NbtConvert.fromTag(opt.get(), tag);
            } catch (ClassCastException ex) {
                return tag;
            }
        }
    }


    public void entityJs$defineSynchedData() {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.defineSyncedData != null) builder.defineSyncedData.accept(entityJs$getLivingEntity());
        }
    }


    @Inject(method = "ignoreExplosion", at = @At("RETURN"), remap = true, cancellable = true)
    public void entityJs$ignoreExplosion(CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.ignoreExplosion != null) {
                Object obj = entityJs$withReturnFallback("ignoreExplosion", cir, () -> builder.ignoreExplosion.test((Entity) (Object) this));
                if (obj instanceof Boolean b) {
                    cir.setReturnValue(b);
                } else {
                    EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid ignoreExplosion return value: " + obj + ". Must be a boolean. Defaulting to " + cir.getReturnValue() + ".");
                }
            }
        }
    }

    @Override
    @RemapForJS("isMoving")
    public boolean entityJs$isMoving() {
        return this.entityJs$isMoving;
    }

    @Override
    @HideFromJS
    public boolean entityJs$beforeTick(Runnable vanillaTick) {
        if (entityjs$isBaseOperation("tick")) return false;
        Entity entity = entityJs$getLivingEntity();
        entityJs$isMoving = entityJs$movementTracker.isMoving(entity);
        if (!(entityJs$builder instanceof ModifyEntityBuilder builder)) return false;
        Runnable callback;
        if (builder instanceof ModifyLivingEntityBuilder living && entity instanceof LivingEntity livingEntity) {
            if (living.tick == null) return false;
            callback = () -> EntityJSHelperClass.consumerCallback(living.tick, livingEntity, "[EntityJS]: Error in tick.");
        } else {
            if (builder.tick == null) return false;
            callback = () -> EntityJSHelperClass.consumerCallback(builder.tick, entity, "[EntityJS]: Error in tick.");
        }
        CallbackInfo ci = new CallbackInfo("tick", true);
        Throwable[] tickFailure = {null};
        entityJs$withMixinFallback("tick", ci, () -> {
            try {
                vanillaTick.run();
            } catch (RuntimeException | Error failure) {
                tickFailure[0] = failure;
                throw failure;
            }
        }, callback);
        if (tickFailure[0] instanceof RuntimeException failure) throw failure;
        if (tickFailure[0] instanceof Error failure) throw failure;
        return ci.isCancelled();
    }

    @Inject(method = "moveOrInterpolateTo(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/Optional;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void entityjs$moveOrInterpolateTo(Optional<Vec3> position, Optional<Float> yaw, Optional<Float> pitch, CallbackInfo ci) {
        if (OverrideUtils.isCallingFallback()) return;
        Entity entity = entityJs$getLivingEntity();
        Consumer<ContextUtils.MoveOrInterpolateToContext> callback = entityjs$movementCallback(entity);
        if (callback == null) return;

        var context = new ContextUtils.MoveOrInterpolateToContext(entity, position, yaw, pitch);
        CallbackUtils.with("moveOrInterpolateTo", ci, () -> {
            entity.moveOrInterpolateTo(position, yaw, pitch);
            ci.cancel();
            return null;
        }, () -> EntityJSHelperClass.consumerCallback(callback, context,
                "[EntityJS]: Error in " + entity.getType() + " builder for field: moveOrInterpolateTo."));
    }

    @Unique
    private Consumer<ContextUtils.MoveOrInterpolateToContext> entityjs$movementCallback(Entity entity) {
        if (entity instanceof IAnimatableJS living) {
            var builder = living.getBuilder();
            return builder == null ? null : builder.moveOrInterpolateTo;
        }
        if (entity instanceof IAnimatableJSNL nonliving) {
            var builder = nonliving.getBuilder();
            return builder == null ? null : builder.moveOrInterpolateTo;
        }
        if (entity instanceof IArrowEntityJS arrow) {
            var builder = arrow.getArrowBuilder();
            return builder == null ? null : builder.moveOrInterpolateTo;
        }
        if (entity instanceof IProjectileEntityJS projectile) {
            var builder = projectile.getProjectileBuilder();
            return builder == null ? null : builder.moveOrInterpolateTo;
        }
        if (entity instanceof PartEntityJS<?> part) {
            var builder = part.getPartBuilder();
            return builder == null ? null : builder.moveOrInterpolateTo;
        }
        return entityJs$builder instanceof ModifyEntityBuilder builder ? builder.moveOrInterpolateTo : null;
    }

    @Unique
    private boolean entityjs$isBaseOperation(String method) {
        var operation = entityJs$baseOperation.get();
        return operation != null && operation.getKey() == (Object) this && operation.getValue().equals(method);
    }

    @Unique
    private <T> T entityjs$baseResult(String method, Supplier<T> original, Consumer<CallbackInfoReturnable<T>> callback) {
        T result;
        try (var scope = entityJs$baseOperation.push(Map.entry(entityJs$getLivingEntity(), method))) {
            result = original.get();
        }
        CallbackInfoReturnable<T> cir = new CallbackInfoReturnable<>(method, true, result);
        callback.accept(cir);
        return cir.getReturnValue();
    }

    @WrapOperation(method = "processFlappingMovement", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;isFlapping()Z"), require = 1)
    private boolean entityjs$dispatchIsFlapping(Entity entity, Operation<Boolean> original) {
        if (!(entityJs$builder instanceof ModifyEntityBuilder builder) || builder.isFlapping == null) return original.call(entity);
        return entityjs$baseResult("isFlapping", () -> original.call(entity), this::isFlapping);
    }

    @WrapOperation(method = "load", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;repositionEntityAfterLoad()Z"), require = 1)
    private boolean entityjs$dispatchRepositionEntityAfterLoad(Entity entity, Operation<Boolean> original) {
        if (!(entityJs$builder instanceof ModifyEntityBuilder builder) || builder.repositionEntityAfterLoad == null) return original.call(entity);
        return entityjs$baseResult("repositionEntityAfterLoad", () -> original.call(entity), this::repositionEntityAfterLoad);
    }

    @WrapOperation(method = "playSwimSound", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getSwimSound()Lnet/minecraft/sounds/SoundEvent;"), require = 1)
    private SoundEvent entityjs$dispatchGetSwimSound(Entity entity, Operation<SoundEvent> original) {
        if (!(entityJs$builder instanceof ModifyEntityBuilder builder) || builder.setSwimSound == null) return original.call(entity);
        return entityjs$baseResult("getSwimSound", () -> original.call(entity), this::getSwimSound);
    }

    @WrapOperation(method = "doWaterSplashEffect", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;getSwimSplashSound()Lnet/minecraft/sounds/SoundEvent;"), require = 1)
    private SoundEvent entityjs$dispatchGetSwimSplashSound(Entity entity, Operation<SoundEvent> original) {
        if (!(entityJs$builder instanceof ModifyEntityBuilder builder) || builder.setSwimSplashSound == null) return original.call(entity);
        return entityjs$baseResult("getSwimSplashSound", () -> original.call(entity), this::getSwimSplashSound);
    }

    @WrapOperation(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;canAddPassenger(Lnet/minecraft/world/entity/Entity;)Z"), require = 1)
    private boolean entityjs$dispatchCanAddPassenger(Entity vehicle, Entity passenger, Operation<Boolean> original) {
        EntityMixin owner = (EntityMixin) (Object) vehicle;
        if (!(owner.entityJs$builder instanceof ModifyEntityBuilder builder) || builder.canAddPassenger == null) return original.call(vehicle, passenger);
        return owner.entityjs$baseResult("canAddPassenger", () -> original.call(vehicle, passenger), cir -> owner.canAddPassenger(passenger, cir));
    }

    @WrapMethod(method = "move")
    private void entityjs$moveWithOriginal(MoverType type, Vec3 delta, Operation<Void> original) {
        if (entityjs$isBaseOperation("move") || !(entityJs$builder instanceof ModifyEntityBuilder builder) || builder.move == null) {
            original.call(type, delta);
            return;
        }
        CallbackInfo ci = new CallbackInfo("move", true);
        ContextUtils.MovementContext context = new ContextUtils.MovementContext(type, delta, entityJs$getLivingEntity());
        entityJs$withMixinFallback("move", ci, () -> original.call(type, delta), () ->
                EntityJSHelperClass.consumerCallback(builder.move, context, "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: move."));
        if (!ci.isCancelled()) {
            original.call(type, delta);
        }
    }

    @Inject(method = "playerTouch", at = @At(value = "HEAD", ordinal = 0), remap = true, cancellable = true)
    public void playerTouch(Player pPlayer, CallbackInfo ci) {
        if (entityjs$isBaseOperation("playerTouch")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (entityJs$builder != null && builder.playerTouch != null) {
                final ContextUtils.EntityPlayerContext context = new ContextUtils.EntityPlayerContext(pPlayer, entityJs$getLivingEntity());
                entityJs$withMixinFallback("playerTouch", ci, () -> entityJs$getLivingEntity().playerTouch(pPlayer), () ->
                        EntityJSHelperClass.consumerCallback(builder.playerTouch, context, "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: playerTouch."));
            }
        }
    }

    @Inject(method = "onRemovedFromLevel", at = @At(value = "HEAD", ordinal = 0), remap = false, cancellable = true)
    public void onRemovedFromWorld(CallbackInfo ci) {
        if (entityjs$isBaseOperation("onRemovedFromWorld")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.onRemovedFromWorld != null) {
                entityJs$withMixinFallback("onRemovedFromWorld", ci, () -> entityJs$getLivingEntity().onRemovedFromLevel(), () ->
                        EntityJSHelperClass.consumerCallback(builder.onRemovedFromWorld, entityJs$getLivingEntity(), "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: onRemovedFromWorld."));
            }
        }
    }

    @Inject(method = "thunderHit", at = @At(value = "HEAD", ordinal = 0), remap = true, cancellable = true)
    public void thunderHit(ServerLevel pLevel, LightningBolt pLightning, CallbackInfo ci) {
        if (entityjs$isBaseOperation("thunderHit")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.thunderHit != null) {
                final ContextUtils.EThunderHitContext context = new ContextUtils.EThunderHitContext(pLevel, pLightning, entityJs$getLivingEntity());
                entityJs$withMixinFallback("thunderHit", ci, () -> entityJs$getLivingEntity().thunderHit(pLevel, pLightning), () ->
                        EntityJSHelperClass.consumerCallback(builder.thunderHit, context, "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: thunderHit."));
            }
        }
    }

    @Inject(method = "causeFallDamage", at = @At("RETURN"), remap = true, cancellable = true)
    public void causeFallDamage(double pFallDistance, float pMultiplier, DamageSource pSource, CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.onFall != null) {
                final ContextUtils.EEntityFallDamageContext context = new ContextUtils.EEntityFallDamageContext(entityJs$getLivingEntity(), pMultiplier, pFallDistance, pSource);
                Object obj = entityJs$withReturnFallback("onFall", cir, () -> {
                    EntityJSHelperClass.consumerCallback(builder.onFall, context, "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: onLivingFall.");
                    return cir.getReturnValue();
                });
                if (obj instanceof Boolean b) {
                    cir.setReturnValue(b);
                }
            }
        }
    }

    @Inject(method = "onAddedToLevel", at = @At(value = "HEAD", ordinal = 0), remap = false, cancellable = true)
    public void onAddedToWorld(CallbackInfo ci) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.onAddedToWorld != null && !entityJs$getLivingEntity().level().isClientSide()) {
                entityJs$withAlreadyCalled("onAddedToWorld", ci, () ->
                        EntityJSHelperClass.consumerCallback(builder.onAddedToWorld, entityJs$getLivingEntity(), "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: onAddedToWorld."));
            }
        }
        if (!(entityJs$getLivingEntity() instanceof IAnimatableJS)) {
            if (entityJs$getLivingEntity() instanceof Mob m) {
                if (EventHandlers.addGoalTargets.hasListeners(entityJs$getTypeId())) {
                    EventHandlers.addGoalTargets.post(new AddGoalTargetsEventJS<>(m, m.targetSelector), entityJs$getTypeId());
                }
                if (EventHandlers.addGoalSelectors.hasListeners(entityJs$getTypeId())) {
                    EventHandlers.addGoalSelectors.post(new AddGoalSelectorsEventJS<>(m, m.goalSelector), entityJs$getTypeId());
                }
            }
        }
        Entity self = (Entity) (Object) this;
        if (entityJs$definedOnce) return;
        if (!entityjs$isServerSyncedDataSide(self)) return;
        if (!(entityJs$builder instanceof ModifyEntityBuilder b)) return;
        if (b.defineSyncedData == null) return;

        InitDecl.begin(self);
        b.defineSyncedData.accept(entityJs$getLivingEntity());
        entityJs$definedOnce = true;
        ((net.minecraft.server.level.ServerLevel) self.level()).getServer().execute(() -> InitDecl.finalizeFor(self));

    }


    @Unique
    private ResourceKey<EntityType<?>> entityJs$getTypeId() {
        return Objects.requireNonNull(BuiltInRegistries.ENTITY_TYPE.getResourceKey(entityJs$getLivingEntity().getType())).get();
    }

    @Inject(method = "setSprinting", at = @At(value = "HEAD", ordinal = 0), remap = true, cancellable = true)
    public void setSprinting(boolean pSprinting, CallbackInfo ci) {
        if (entityjs$isBaseOperation("onSprint")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.onSprint != null) {
                entityJs$withMixinFallback("onSprint", ci, () -> entityJs$getLivingEntity().setSprinting(pSprinting), () ->
                        EntityJSHelperClass.consumerCallback(builder.onSprint, entityJs$getLivingEntity(), "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: onSprint."));
            }
        }
    }


    @Inject(method = "stopRiding", at = @At(value = "HEAD", ordinal = 0), remap = true, cancellable = true)
    public void stopRiding(CallbackInfo ci) {
        if (entityjs$isBaseOperation("onStopRiding")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.onStopRiding != null) {
                entityJs$withMixinFallback("onStopRiding", ci, () -> entityJs$getLivingEntity().stopRiding(), () ->
                        EntityJSHelperClass.consumerCallback(builder.onStopRiding, entityJs$getLivingEntity(), "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: onStopRiding."));
            }
        }
    }


    @WrapOperation(method = "rideTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;tick()V"), require = 1)
    private void entityjs$passengerTick(Entity entity, Operation<Void> original,
                                      @Share("entityjs$cancelledPassengerTick") LocalBooleanRef cancelledTick) {
        cancelledTick.set(true);
        Runnable vanillaTick = () -> {
            original.call(entity);
            cancelledTick.set(false);
        };
        if (!entityJs$beforeTick(vanillaTick)) vanillaTick.run();
    }

    @WrapOperation(method = "rideTick", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/event/EventHooks;fireEntityTickPost(Lnet/minecraft/world/entity/Entity;)V",
            remap = false), require = 1)
    private void entityjs$passengerPostTick(Entity entity, Operation<Void> original,
                                          @Share("entityjs$cancelledPassengerTick") LocalBooleanRef cancelledTick) {
        if (!cancelledTick.get()) original.call(entity);
    }

    @Inject(method = "rideTick", at = @At(value = "HEAD", ordinal = 0), remap = true, cancellable = true)
    public void rideTick(CallbackInfo ci) {
        if (entityjs$isBaseOperation("rideTick")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.rideTick != null) {
                entityJs$withMixinFallback("rideTick", ci, () -> entityJs$getLivingEntity().rideTick(), () ->
                        EntityJSHelperClass.consumerCallback(builder.rideTick, entityJs$getLivingEntity(), "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: rideTick."));
            }
        }
    }

    @Inject(method = "onClientRemoval", at = @At(value = "HEAD", ordinal = 0), remap = true, cancellable = true)
    public void onClientRemoval(CallbackInfo ci) {
        if (entityjs$isBaseOperation("onClientRemoval")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.onClientRemoval != null) {
                entityJs$withMixinFallback("onClientRemoval", ci, () -> entityJs$getLivingEntity().onClientRemoval(), () ->
                        EntityJSHelperClass.consumerCallback(builder.onClientRemoval, entityJs$getLivingEntity(), "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: onClientRemoval."));
            }
        }
    }


    @Inject(method = "lavaHurt", at = @At(value = "HEAD", ordinal = 0), remap = true, cancellable = true)
    public void lavaHurt(CallbackInfo ci) {
        if (entityjs$isBaseOperation("lavaHurt")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.lavaHurt != null) {
                entityJs$withMixinFallback("lavaHurt", ci, () -> entityJs$getLivingEntity().lavaHurt(), () ->
                        EntityJSHelperClass.consumerCallback(builder.lavaHurt, entityJs$getLivingEntity(), "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: lavaHurt."));
            }
        }
    }


    @Inject(method = "onFlap", at = @At(value = "HEAD", ordinal = 0), remap = true, cancellable = true)
    protected void onFlap(CallbackInfo ci) {
        if (entityjs$isBaseOperation("onFlap")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.onFlap != null) {
                entityJs$withMixinFallback("onFlap", ci, () -> this.onFlap(), () ->
                        EntityJSHelperClass.consumerCallback(builder.onFlap, entityJs$getLivingEntity(), "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: onFlap."));
            }
        }
    }


    @Inject(method = "shouldRenderAtSqrDistance", at = @At("RETURN"), remap = true, cancellable = true)
    public void shouldRenderAtSqrDistance(double pDistance, CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.shouldRenderAtSqrDistance != null) {
                final ContextUtils.EntitySqrDistanceContext context = new ContextUtils.EntitySqrDistanceContext(pDistance, entityJs$getLivingEntity());
                Object obj = entityJs$withReturnFallback("shouldRenderAtSqrDistance", cir, () -> builder.shouldRenderAtSqrDistance.test(context));
                if (obj instanceof Boolean b) {
                    cir.setReturnValue(b);
                } else
                    EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid shouldRenderAtSqrDistance for arrow builder: " + obj + ". Must be a boolean. Defaulting to super method: " + cir.getReturnValue());
            }
        }
    }

    @Inject(method = "isAttackable", at = @At("RETURN"), remap = true, cancellable = true)
    public void isAttackable(CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.isAttackable == null) return;
            cir.setReturnValue(builder.isAttackable);
        }
    }


    @Inject(method = "getControllingPassenger", at = @At("RETURN"), remap = true, cancellable = true)
    public void getControllingPassenger(CallbackInfoReturnable<LivingEntity> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.controlledByFirstPassenger != null) {
                if (!builder.controlledByFirstPassenger) return;
                Entity var2 = entityJs$getLivingEntity().getFirstPassenger();
                LivingEntity var10000;
                if (var2 instanceof LivingEntity entity) {
                    var10000 = entity;
                } else {
                    var10000 = null;
                }

                cir.setReturnValue(var10000);
            }
        }
    }

    @Inject(method = "canCollideWith", at = @At("RETURN"), remap = true, cancellable = true)
    public void canCollideWith(Entity pEntity, CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.canCollideWith != null) {
                final ContextUtils.ECollidingEntityContext context = new ContextUtils.ECollidingEntityContext(entityJs$getLivingEntity(), pEntity);
                Object obj = entityJs$withReturnFallback("canCollideWith", cir, () -> builder.canCollideWith.test(context));
                if (obj instanceof Boolean b) {
                    cir.setReturnValue(b);
                } else
                    EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for canCollideWith from entity: " + entityJs$entityName() + ". Value: " + obj + ". Must be a boolean. Defaulting to " + cir.getReturnValue());
            }
        }
    }


    @Inject(method = "getBlockJumpFactor", at = @At("RETURN"), remap = true, cancellable = true)
    protected void getBlockJumpFactor(CallbackInfoReturnable<Float> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.setBlockJumpFactor == null) return;
            Object obj = EntityJSHelperClass.convertObjectToDesired(entityJs$withReturnFallback("setBlockJumpFactor", cir, () -> builder.setBlockJumpFactor.apply(entityJs$getLivingEntity())), "float");
            if (obj != null) {
                cir.setReturnValue((float) obj);
            } else
                EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for setBlockJumpFactor from entity: " + entityJs$entityName() + ". Value: " + builder.setBlockJumpFactor.apply(entityJs$getLivingEntity()) + ". Must be a float. Defaulting to " + cir.getReturnValue());
        }
    }

    @Inject(method = "isPickable", at = @At("RETURN"), remap = true, cancellable = true)
    public void isPickable(CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.isPickable == null) return;
            Object obj = EntityJSHelperClass.convertObjectToDesired(entityJs$withReturnFallback("isPickable", cir, () -> builder.isPickable.test(entityJs$getLivingEntity())), "boolean");
            if (obj != null) {
                cir.setReturnValue((boolean) obj);
            } else
                EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for isPickable from entity: " + entityJs$entityName() + ". Must be a boolean. Defaulting to " + cir.getReturnValue());
        }
    }

    @Inject(method = "isPushable", at = @At("RETURN"), remap = true, cancellable = true)
    public void isPushable(CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.isPushable == null) return;
            cir.setReturnValue(builder.isPushable);
        }
    }

    @Inject(method = "canBeHitByProjectile", at = @At("RETURN"), remap = true, cancellable = true)
    public void canBeHitByProjectile(CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.canBeHitByProjectile == null) return;
            Object obj = EntityJSHelperClass.convertObjectToDesired(entityJs$withReturnFallback("canBeHitByProjectile", cir, () -> builder.canBeHitByProjectile.test(entityJs$getLivingEntity())), "boolean");
            if (obj != null) {
                cir.setReturnValue((boolean) obj);
            } else
                EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for canBeHitByProjectile from entity: " + entityJs$entityName() + ". Must be a boolean. Defaulting to " + cir.getReturnValue());
        }
    }
    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), remap = true, cancellable = true)
    public void push(Entity pEntity, CallbackInfo ci) {
        if (entityjs$isBaseOperation("onEntityCollision")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.onEntityCollision != null) {
                final ContextUtils.CollidingProjectileEntityContext context = new ContextUtils.CollidingProjectileEntityContext(entityJs$getLivingEntity(), pEntity);
                entityJs$withMixinFallback("onEntityCollision", ci, () -> entityJs$getLivingEntity().push(pEntity), () ->
                        EntityJSHelperClass.consumerCallback(builder.onEntityCollision, context, "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: onEntityCollision."));
            }
        }
    }

    @Inject(method = "getBlockSpeedFactor", at = @At("RETURN"), remap = true, cancellable = true)
    protected void getBlockSpeedFactor(CallbackInfoReturnable<Float> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.blockSpeedFactor == null) return;
            Object obj = EntityJSHelperClass.convertObjectToDesired(entityJs$withReturnFallback("blockSpeedFactor", cir, () -> builder.blockSpeedFactor.apply(entityJs$getLivingEntity())), "float");
            if (obj != null) {
                cir.setReturnValue((float) obj);
            } else {
                EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for blockSpeedFactor from entity: " + entityJs$entityName() + ". Value: " + builder.blockSpeedFactor.apply(entityJs$getLivingEntity()) + ". Must be a float, defaulting to " + cir.getReturnValue());
            }
        }
    }

    @WrapOperation(method = "positionRider(Lnet/minecraft/world/entity/Entity;)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;positionRider(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V"), require = 1)
    private void entityjs$dispatchPositionRider(Entity vehicle, Entity passenger, Entity.MoveFunction moveFunction, Operation<Void> original) {
        entityjs$wrapPositionRider(vehicle, passenger, moveFunction, original);
    }

    @WrapOperation(method = "lambda$teleportPassengers$0", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;positionRider(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V"), require = 1)
    private static void entityjs$dispatchTeleportPositionRider(Entity vehicle, Entity passenger, Entity.MoveFunction moveFunction, Operation<Void> original) {
        entityjs$wrapPositionRider(vehicle, passenger, moveFunction, original);
    }

    @Unique
    private static void entityjs$wrapPositionRider(Entity vehicle, Entity passenger, Entity.MoveFunction moveFunction, Operation<Void> original) {
        EntityMixin owner = (EntityMixin) (Object) vehicle;
        if (!(owner.entityJs$builder instanceof ModifyEntityBuilder builder) || builder.positionRider == null) {
            original.call(vehicle, passenger, moveFunction);
            return;
        }
        CallbackInfo ci = new CallbackInfo("positionRider", true);
        owner.entityjs$positionRider(passenger, moveFunction, ci, () -> original.call(vehicle, passenger, moveFunction));
        if (!ci.isCancelled()) original.call(vehicle, passenger, moveFunction);
    }

    @Inject(method = "positionRider(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V", at = @At("HEAD"), cancellable = true, require = 1)
    protected void positionRider(Entity passenger, Entity.MoveFunction moveFunction, CallbackInfo ci) {
        entityjs$positionRider(passenger, moveFunction, ci, () -> this.positionRider(passenger, moveFunction));
    }

    @Unique
    private void entityjs$positionRider(Entity passenger, Entity.MoveFunction moveFunction, CallbackInfo ci, Runnable vanilla) {
        if (entityjs$isBaseOperation("positionRider")) return;
        if (entityJs$builder instanceof ModifyEntityBuilder builder && builder.positionRider != null) {
            var context = new ContextUtils.PositionRiderContext(entityJs$getLivingEntity(), passenger, moveFunction);
            entityJs$withMixinFallback("positionRider", ci, vanilla,
                    () -> EntityJSHelperClass.consumerCallback(builder.positionRider, context, "[EntityJS]: Error in positionRider."));
            ci.cancel();
        }
    }

    @Inject(method = "canAddPassenger", at = @At("RETURN"), remap = true, cancellable = true)
    protected void canAddPassenger(Entity pPassenger, CallbackInfoReturnable<Boolean> cir) {
        if (entityjs$isBaseOperation("canAddPassenger")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.canAddPassenger == null) {
                return;
            }
            final ContextUtils.EPassengerEntityContext context = new ContextUtils.EPassengerEntityContext(pPassenger, entityJs$getLivingEntity());
            Object obj = entityJs$withReturnFallback("canAddPassenger", cir, () -> builder.canAddPassenger.test(context));
            if (obj instanceof Boolean) {
                cir.setReturnValue((boolean) obj);
            } else
                EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for canAddPassenger from entity: " + entityJs$entityName() + ". Value: " + obj + ". Must be a boolean, defaulting to " + cir.getReturnValue());

        }
    }


    @Inject(method = "isFlapping", at = @At("RETURN"), remap = true, cancellable = true)
    protected void isFlapping(CallbackInfoReturnable<Boolean> cir) {
        if (entityjs$isBaseOperation("isFlapping")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.isFlapping != null) {
                Object obj = entityJs$withReturnFallback("isFlapping", cir, () -> builder.isFlapping.test(entityJs$getLivingEntity()));
                if (obj instanceof Boolean) {
                    cir.setReturnValue((boolean) obj);
                } else
                    EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for isFlapping from entity: " + entityJs$entityName() + ". Value: " + obj + ". Must be a boolean. Defaulting to " + cir.getReturnValue());
            }
        }
    }


    @Inject(method = "processFlappingMovement", at = @At(value = "HEAD", ordinal = 0), remap = true, cancellable = true)
    protected void processFlappingMovement(CallbackInfo ci) {
        if (entityjs$isBaseOperation("processFlappingMovement")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.processFlappingMovement != null) {
                entityJs$withMixinFallback("processFlappingMovement", ci, () -> this.processFlappingMovement(), () ->
                        EntityJSHelperClass.consumerCallback(builder.processFlappingMovement, entityJs$getLivingEntity(), "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: processFlappingMovement."));
                ci.cancel();
            }
        }
    }


    @Inject(method = "repositionEntityAfterLoad", at = @At("RETURN"), remap = true, cancellable = true)
    protected void repositionEntityAfterLoad(CallbackInfoReturnable<Boolean> cir) {
        if (entityjs$isBaseOperation("repositionEntityAfterLoad")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.repositionEntityAfterLoad == null) return;
            cir.setReturnValue(builder.repositionEntityAfterLoad);
        }
    }


    @Inject(method = "getSwimSplashSound", at = @At("RETURN"), remap = true, cancellable = true)
    protected void getSwimSplashSound(CallbackInfoReturnable<SoundEvent> cir) {
        if (entityjs$isBaseOperation("getSwimSplashSound")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.setSwimSplashSound == null) return;
            cir.setReturnValue(Objects.requireNonNull(BuiltInRegistries.SOUND_EVENT.getValue((Identifier) builder.setSwimSplashSound)));

        }
    }

    @Inject(method = "doWaterSplashEffect", at = @At(value = "HEAD", ordinal = 0), remap = true, cancellable = true)
    protected void doWaterSplashEffect(CallbackInfo ci) {
        if (entityjs$isBaseOperation("doWaterSplashEffect")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.doWaterSplashEffect != null) {
                entityJs$withMixinFallback("doWaterSplashEffect", ci, () -> this.doWaterSplashEffect(), () ->
                        EntityJSHelperClass.consumerCallback(builder.doWaterSplashEffect, entityJs$getLivingEntity(), "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: doWaterSplashEffect."));
                ci.cancel();
            }
        }
    }


    @Inject(method = "getSwimSound", at = @At("RETURN"), remap = true, cancellable = true)
    protected void getSwimSound(CallbackInfoReturnable<SoundEvent> cir) {
        if (entityjs$isBaseOperation("getSwimSound")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.setSwimSound == null) return;
            cir.setReturnValue(Objects.requireNonNull(BuiltInRegistries.SOUND_EVENT.getValue((Identifier) builder.setSwimSound)));

        }
    }

    @Inject(method = "playSwimSound", at = @At(value = "HEAD", ordinal = 0), remap = true, cancellable = true)
    protected void playSwimSound(float volume, CallbackInfo ci) {
        if (entityjs$isBaseOperation("playSwimSound")) return;
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.playSwimSound != null) {
                final ContextUtils.PlaySwimSoundContext context = new ContextUtils.PlaySwimSoundContext(entityJs$getLivingEntity(), volume);
                entityJs$withMixinFallback("playSwimSound", ci, () -> this.playSwimSound(volume), () ->
                        EntityJSHelperClass.consumerCallback(builder.playSwimSound, context, "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: playSwimSound."));
                ci.cancel();
            }
        }
    }


    @Inject(method = "canFreeze", at = @At("RETURN"), remap = true, cancellable = true)
    public void canFreeze(CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.canFreeze != null) {
                Object obj = entityJs$withReturnFallback("canFreeze", cir, () -> builder.canFreeze.test(entityJs$getLivingEntity()));
                if (obj instanceof Boolean) {
                    cir.setReturnValue((boolean) obj);
                } else
                    EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for canFreeze from entity: " + entityJs$entityName() + ". Value: " + obj + ". Must be a boolean. Defaulting to " + cir.getReturnValue());
            }
        }
    }

    @Inject(method = "canTeleport", at = @At("RETURN"), remap = true, cancellable = true)
    private void entityjs$canTeleport(Level from, Level to, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) {
            return;
        }
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.canTeleport != null) {
                var context = new ContextUtils.TeleportContext(entityJs$getLivingEntity(), from, to);
                Object obj = entityJs$withReturnFallback("canTeleport", cir, () -> builder.canTeleport.test(context));
                if (obj instanceof Boolean) {
                    cir.setReturnValue((boolean) obj);
                } else
                    EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for canTeleport from entity: " + entityJs$entityName() + ". Value: " + obj + ". Must be a boolean. Defaulting to " + cir.getReturnValue());
            }
        }
    }

    @Inject(method = "isFreezing", at = @At("RETURN"), remap = true, cancellable = true)
    public void isFreezing(CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.isFreezing != null) {
                Object obj = entityJs$withReturnFallback("isFreezing", cir, () -> builder.isFreezing.test(entityJs$getLivingEntity()));
                if (obj instanceof Boolean) {
                    cir.setReturnValue((boolean) obj);
                } else
                    EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for isFreezing from entity: " + entityJs$entityName() + ". Value: " + obj + ". Must be a boolean. Defaulting to " + cir.getReturnValue());
            }
        }
    }


    @Inject(method = "isCurrentlyGlowing", at = @At("RETURN"), remap = true, cancellable = true)
    public void isCurrentlyGlowing(CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (entityJs$builder != null && builder.isCurrentlyGlowing != null && !entityJs$getLivingEntity().level().isClientSide()) {
                Object obj = entityJs$withReturnFallback("isCurrentlyGlowing", cir, () -> builder.isCurrentlyGlowing.test(entityJs$getLivingEntity()));
                if (obj instanceof Boolean) {
                    cir.setReturnValue((boolean) obj);
                } else
                    EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for isCurrentlyGlowing from entity: " + entityJs$entityName() + ". Value: " + obj + ". Must be a boolean. Defaulting to " + cir.getReturnValue());
            }
        }
    }


    @Inject(method = "showVehicleHealth", at = @At("RETURN"), remap = true, cancellable = true)
    public void showVehicleHealth(CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.showVehicleHealth != null) {
                Object obj = entityJs$withReturnFallback("showVehicleHealth", cir, () -> builder.showVehicleHealth.test(entityJs$getLivingEntity()));
                if (obj instanceof Boolean) {
                    cir.setReturnValue((boolean) obj);
                } else
                    EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for showVehicleHealth from entity: " + entityJs$entityName() + ". Value: " + obj + ". Must be a boolean. Defaulting to " + cir.getReturnValue());
            }
        }
    }


    @Inject(method = "isInvulnerableToBase", at = @At("RETURN"), remap = true, cancellable = true)
    public void isInvulnerableTo(DamageSource pSource, CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.isInvulnerableTo != null) {
                final ContextUtils.EDamageContext context = new ContextUtils.EDamageContext(entityJs$getLivingEntity(), pSource, entityJs$getLivingEntity().level() instanceof ServerLevel level ? level : null);
                Object obj = entityJs$withReturnFallback("isInvulnerableTo", cir, () -> builder.isInvulnerableTo.test(context));
                if (obj instanceof Boolean) {
                    cir.setReturnValue((boolean) obj);
                } else
                    EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for isInvulnerableTo from entity: " + entityJs$entityName() + ". Value: " + obj + ". Must be a boolean. Defaulting to " + cir.getReturnValue());
            }
        }
    }

    @Inject(method = "isAlliedTo(Lnet/minecraft/world/entity/Entity;)Z", at = @At("RETURN"), remap = true, cancellable = true)
    private void entityJs$isAlliedTo(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder instanceof ModifyLivingEntityBuilder builder
                && entityJs$getLivingEntity() instanceof LivingEntity livingEntity
                && builder.isAlliedTo != null) {
            ContextUtils.LineOfSightContext context =
                    new ContextUtils.LineOfSightContext(target, livingEntity);
            Object result = entityJs$withReturnFallback("isAlliedTo", cir,
                    () -> builder.isAlliedTo.test(context));
            if (result instanceof Boolean value) {
                cir.setReturnValue(value);
            } else {
                EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for isAlliedTo from entity: "
                        + entityJs$entityName() + ". Value: " + result
                        + ". Must be a boolean. Defaulting to " + cir.getReturnValue());
            }
        }
    }
    @Inject(method = "interact", at = @At("RETURN"), remap = true, cancellable = true)
    public void onInteract(Player pPlayer, InteractionHand pHand, Vec3 hitLocation, CallbackInfoReturnable<InteractionResult> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.onInteract != null) {
                final ContextUtils.EntityInteractContext context = new ContextUtils.EntityInteractContext(entityJs$getLivingEntity(), pPlayer, pHand);
                Object obj = entityJs$withReturnFallback("onInteract", cir, () -> {
                    EntityJSHelperClass.consumerCallback(builder.onInteract, context, "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: onInteract.");
                    return cir.getReturnValue();
                });
                if (obj instanceof InteractionResult result) {
                    cir.setReturnValue(result);
                }
            }
        }

    }

    @Inject(method = "mayInteract", at = @At("RETURN"), remap = true, cancellable = true)
    public void mayInteract(ServerLevel pLevel, BlockPos pPos, CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.mayInteract != null) {
                final ContextUtils.EMayInteractContext context = new ContextUtils.EMayInteractContext(pLevel, pPos, entityJs$getLivingEntity());
                Object obj = entityJs$withReturnFallback("mayInteract", cir, () -> builder.mayInteract.test(context));
                if (obj instanceof Boolean) {
                    cir.setReturnValue((boolean) obj);
                } else
                    EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for mayInteract from entity: " + entityJs$entityName() + ". Value: " + obj + ". Must be a boolean. Defaulting to " + cir.getReturnValue());
            }
        }
    }


    @Inject(method = "canTrample", at = @At("RETURN"), remap = false, cancellable = true)
    public void canTrample(ServerLevel level, BlockState state, BlockPos pos, double fallDistance, CallbackInfoReturnable<Boolean> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.canTrample != null) {
                final ContextUtils.ECanTrampleContext context = new ContextUtils.ECanTrampleContext(level, state, pos, fallDistance, entityJs$getLivingEntity());
                Object obj = entityJs$withReturnFallback("canTrample", cir, () -> builder.canTrample.test(context));
                if (obj instanceof Boolean) {
                    cir.setReturnValue((boolean) obj);
                } else
                    EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for canTrample from entity: " + entityJs$entityName() + ". Value: " + obj + ". Must be a boolean. Defaulting to " + cir.getReturnValue());
            }
        }
    }

    @Redirect(method = "walkingStepSound", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;playStepSound(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"), remap = true)
    protected void entityJs$playStepSound(Entity entity, BlockPos pos, BlockState blockState) {
        if (entityJs$builder instanceof ModifyEntityBuilder builder && builder.playStepSound != null) {
            final ContextUtils.PlayStepSoundContext context = new ContextUtils.PlayStepSoundContext(entityJs$getLivingEntity(), pos, blockState);
            CallbackUtils.with("playStepSound", null, () -> {
                this.playStepSound(pos, blockState);
                return null;
            }, () -> EntityJSHelperClass.consumerCallback(builder.playStepSound, context, "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: playStepSound."));
            return;
        }
        this.playStepSound(pos, blockState);
    }

    @Inject(method = "playMuffledStepSound", at = @At("HEAD"), remap = false, cancellable = true)
    protected void entityJs$playMuffledStepSound(BlockState blockState, BlockPos pos, CallbackInfo ci) {
        if (entityjs$isBaseOperation("playMuffledStepSound")) return;
        if (entityJs$builder instanceof ModifyEntityBuilder builder && builder.playMuffledStepSound != null) {
            final ContextUtils.PlayMuffledStepSoundContext context = new ContextUtils.PlayMuffledStepSoundContext(entityJs$getLivingEntity(), blockState, pos);
            entityJs$withMixinFallback("playMuffledStepSound", ci, () -> this.playMuffledStepSound(blockState, pos), () ->
                    EntityJSHelperClass.consumerCallback(builder.playMuffledStepSound, context, "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: playMuffledStepSound."));
            ci.cancel();
        }
    }

    @Inject(method = "playCombinationStepSounds", at = @At("HEAD"), remap = false, cancellable = true)
    protected void entityJs$playCombinationStepSounds(BlockState primaryStepSound, BlockState secondaryStepSound, BlockPos primaryPos, BlockPos secondaryPos, CallbackInfo ci) {
        if (entityjs$isBaseOperation("playCombinationStepSounds")) return;
        if (entityJs$builder instanceof ModifyEntityBuilder builder && builder.playCombinationStepSounds != null) {
            final ContextUtils.PlayCombinationStepSoundsContext context = new ContextUtils.PlayCombinationStepSoundsContext(entityJs$getLivingEntity(), primaryStepSound, secondaryStepSound, primaryPos, secondaryPos);
            entityJs$withMixinFallback("playCombinationStepSounds", ci, () -> this.playCombinationStepSounds(primaryStepSound, secondaryStepSound, primaryPos, secondaryPos), () ->
                    EntityJSHelperClass.consumerCallback(builder.playCombinationStepSounds, context, "[EntityJS]: Error in " + entityJs$entityName() + "builder for field: playCombinationStepSounds."));
            ci.cancel();
        }
    }

    @Inject(method = "getMaxFallDistance", at = @At("RETURN"), remap = true, cancellable = true)
    public void getMaxFallDistance(CallbackInfoReturnable<Integer> cir) {
        if (entityJs$builder != null && entityJs$builder instanceof ModifyEntityBuilder builder) {
            if (builder.setMaxFallDistance == null) return;
            Object obj = EntityJSHelperClass.convertObjectToDesired(entityJs$withReturnFallback("setMaxFallDistance", cir, () -> builder.setMaxFallDistance.apply(entityJs$getLivingEntity())), "integer");
            if (obj != null) {
                cir.setReturnValue((int) obj);
            } else
                EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for setMaxFallDistance from entity: " + entityJs$entityName() + ". Value: " + builder.setMaxFallDistance.apply(entityJs$getLivingEntity()) + ". Must be an integer. Defaulting to " + cir.getReturnValue());
        }
    }
}