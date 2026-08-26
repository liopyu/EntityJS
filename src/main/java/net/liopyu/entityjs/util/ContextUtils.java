package net.liopyu.entityjs.util;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.latvian.mods.kubejs.typings.Info;
import dev.latvian.mods.rhino.BaseFunction;
import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.Scriptable;
import dev.latvian.mods.rhino.ScriptableObject;
import dev.latvian.mods.rhino.Symbol;
import dev.latvian.mods.rhino.type.TypeInfo;
import dev.latvian.mods.rhino.util.HideFromJS;
import dev.latvian.mods.rhino.util.RemapForJS;
import net.liopyu.entityjs.builders.misc.CustomEntityBuilder;
import net.liopyu.entityjs.builders.nonliving.entityjs.PartBuilder;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJS;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJSCustom;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import net.neoforged.neoforge.entity.PartEntity;
import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.layer.builtin.BlockAndItemGeoLayer;
import com.geckolib.renderer.layer.builtin.ItemArmorGeoLayer;

import java.util.Collections;
import java.util.Map;

public class ContextUtils {
    public static class AttackBoundingBoxContext {
        public final Entity entity;
        public final double horizontalExpansion;

        public AttackBoundingBoxContext(Entity entity, double horizontalExpansion) {
            this.entity = entity;
            this.horizontalExpansion = horizontalExpansion;
        }
    }

    public static class TeamEntityContext implements EntityJSCallbackControlContext {
        public final LivingEntity entity;
        public final Team team;

        public TeamEntityContext(LivingEntity entity, Team team) {
            this.entity = entity;
            this.team = team;
        }
    }

    public interface EntityJSCallbackControlContext {
        default Object superCall() {
            return EntityJSUtils.superCall();
        }

        default void cancel() {
            EntityJSUtils.getCallbackInfo().cancel();
        }

        default void setReturnValue(Object value) {
            EntityJSUtils.getCallbackInfo().setReturnValue(value);
        }

        default boolean isCancelled() {
            return EntityJSUtils.getCallbackInfo().isCancelled();
        }

        default boolean hasReturnValue() {
            return EntityJSUtils.getCallbackInfo().hasReturnValue();
        }

        default Object returnValue() {
            return EntityJSUtils.getCallbackInfo().returnValue();
        }
    }

    /**
     * Rhino object passed to {@code createCustom(...).override(...)} callbacks.
     * It exposes the entity, method key, named arguments, and a cached {@code superCall}
     * function as script-visible properties while adapting Java values into Rhino-friendly
     * values. Argument names come from {@link net.liopyu.entityjs.util.overrides.dynamic.DynamicOverrideMethodCatalog}
     * and its Parchment-backed parameter lookup.
     */
    public static class DynamicOverrideContext<T extends Entity> extends ScriptableObject {
        public final T entity;
        public final String method;
        public final Map<String, Object> args;
        private final SuperCall superCall;
        private final BaseFunction getFunction;
        private final BaseFunction superCallFunction;
        private boolean superCalled;
        private Object superValue;
        private boolean scriptScopeAttached;

        @HideFromJS
        public DynamicOverrideContext(T entity, String method, Map<String, Object> args, SuperCall superCall) {
            this.entity = entity;
            this.method = method;
            this.args = Collections.unmodifiableMap(args);
            this.superCall = superCall;
            this.getFunction = new BaseFunction() {
                @Override
                public Object call(Context cx, Scriptable scope, Scriptable thisObj, Object[] args) {
                    if (args.length == 0 || args[0] == null) {
                        return null;
                    }
                    return jsValue(cx, thisObj, DynamicOverrideContext.this.get(String.valueOf(args[0])));
                }
            };
            this.superCallFunction = new BaseFunction() {
                @Override
                public Object call(Context cx, Scriptable scope, Scriptable thisObj, Object[] args) {
                    return jsValue(cx, thisObj, superCall(javaArgs(cx, args)));
                }
            };
        }

        @Override
        public String getClassName() {
            return "EntityJSDynamicOverrideContext";
        }

        @Override
        public boolean has(Context cx, String name, Scriptable start) {
            return isContextProperty(name) || args.containsKey(name) || super.has(cx, name, start);
        }

        @Override
        public Object get(Context cx, String name, Scriptable start) {
            return switch (name) {
                case "entity" -> jsValue(cx, start, entity);
                case "method" -> method;
                case "args" -> jsValue(cx, start, args);
                case "get" -> getFunction;
                case "superCall" -> superCallFunction;
                default -> args.containsKey(name) ? jsValue(cx, start, args.get(name)) : super.get(cx, name, start);
            };
        }

        @Override
        public Object[] getIds(Context cx) {
            Object[] ids = new Object[args.size() + 5];
            int index = 0;
            ids[index++] = "entity";
            ids[index++] = "method";
            ids[index++] = "args";
            ids[index++] = "get";
            ids[index++] = "superCall";
            for (String key : args.keySet()) {
                ids[index++] = key;
            }
            return ids;
        }

        @HideFromJS
        public void entityJs$attachScriptScope(Scriptable parentScope, Scriptable objectPrototype, Scriptable functionPrototype) {
            if (!scriptScopeAttached) {
                super.setParentScope(parentScope);
                super.setPrototype(objectPrototype);
                getFunction.setParentScope(parentScope);
                getFunction.setPrototype(functionPrototype);
                superCallFunction.setParentScope(parentScope);
                superCallFunction.setPrototype(functionPrototype);
                scriptScopeAttached = true;
            }
        }

        @Override
        public void put(Context cx, String name, Scriptable start, Object value) {
        }

        @Override
        public void put(Context cx, int index, Scriptable start, Object value) {
        }

        @Override
        public void put(Context cx, Symbol key, Scriptable start, Object value) {
        }

        @Override
        public void delete(Context cx, String name) {
        }

        @Override
        public void delete(Context cx, int index) {
        }

        @Override
        public void delete(Context cx, Symbol key) {
        }

        @Override
        public void setParentScope(Scriptable parentScope) {
            if (!scriptScopeAttached) {
                super.setParentScope(parentScope);
            }
        }

        @Override
        public void setPrototype(Scriptable prototype) {
            if (!scriptScopeAttached) {
                super.setPrototype(prototype);
            }
        }

        @Override
        protected void defineOwnProperty(Context cx, Object id, ScriptableObject desc, boolean checkValid) {
        }

        public Object get(String name) {
            return args.get(name);
        }

        public Object superCall() {
            if (!superCalled) {
                superValue = superCall.call();
                superCalled = true;
            }
            return superValue;
        }

        public Object superCall(Object... args) {
            if (!superCalled) {
                superValue = superCall.call(args);
                superCalled = true;
            }
            return superValue;
        }

        private boolean isContextProperty(String name) {
            return name.equals("entity") || name.equals("method") || name.equals("args") || name.equals("get") || name.equals("superCall");
        }

        private Object jsValue(Context cx, Scriptable scope, Object value) {
            return value == null || value instanceof Scriptable ? value : cx.wrap(ScriptableObject.getTopLevelScope(scope == null ? this : scope), value);
        }

        private Object[] javaArgs(Context cx, Object[] args) {
            Object[] values = args == null ? new Object[0] : args;
            Object[] converted = new Object[values.length];
            for (int i = 0; i < values.length; i++) {
                converted[i] = cx.jsToJava(values[i], TypeInfo.OBJECT);
            }
            return converted;
        }

        @FunctionalInterface
        public interface SuperCall {
            Object call(Object... args);
        }
    }

    public static class VanillaArmorRenderContext<T extends LivingEntity & IAnimatableJS> {
        public final ItemArmorGeoLayer<T, Void, net.liopyu.entityjs.client.renderstate.EntityJSLivingEntityRenderState> renderer;
        public final PoseStack poseStack;
        public final T entity;
        public final GeoBone bone;
        public final EquipmentSlot slot;
        public final ItemStack armorStack;
        public final ModelPart modelPart;
        public final EntityRenderState renderState;
        public final SubmitNodeCollector submitNodeCollector;
        public final CameraRenderState cameraRenderState;
        public final float partialTick;
        public final int packedLight;
        public final int packedOverlay;

        public VanillaArmorRenderContext(ItemArmorGeoLayer<T, Void, net.liopyu.entityjs.client.renderstate.EntityJSLivingEntityRenderState> renderer, PoseStack poseStack, T animatable, GeoBone bone,
                                         EquipmentSlot slot, ItemStack armorStack, ModelPart modelPart,
                                         EntityRenderState renderState, SubmitNodeCollector submitNodeCollector, CameraRenderState cameraRenderState,
                                         float partialTick, int packedLight, int packedOverlay) {
            this.renderer = renderer;
            this.poseStack = poseStack;
            this.entity = animatable;
            this.bone = bone;
            this.slot = slot;
            this.armorStack = armorStack;
            this.modelPart = modelPart;
            this.renderState = renderState;
            this.submitNodeCollector = submitNodeCollector;
            this.cameraRenderState = cameraRenderState;
            this.partialTick = partialTick;
            this.packedLight = packedLight;
            this.packedOverlay = packedOverlay;
        }
    }

    public static class RenderBoneContext<T extends LivingEntity & IAnimatableJS> {
        public final ItemArmorGeoLayer<T, Void, net.liopyu.entityjs.client.renderstate.EntityJSLivingEntityRenderState> renderer;
        public final PoseStack poseStack;
        public final T entity;
        public final GeoBone bone;
        public final EntityRenderState renderState;
        public final SubmitNodeCollector submitNodeCollector;
        public final CameraRenderState cameraRenderState;
        public final float partialTick;
        public final int packedLight;
        public final int packedOverlay;

        public RenderBoneContext(ItemArmorGeoLayer<T, Void, net.liopyu.entityjs.client.renderstate.EntityJSLivingEntityRenderState> renderer,
                                 PoseStack poseStack,
                                 T entity,
                                 GeoBone bone,
                                 EntityRenderState renderState,
                                 SubmitNodeCollector submitNodeCollector,
                                 CameraRenderState cameraRenderState,
                                 float partialTick,
                                 int packedLight,
                                 int packedOverlay) {
            this.renderer = renderer;
            this.poseStack = poseStack;
            this.entity = entity;
            this.bone = bone;
            this.renderState = renderState;
            this.submitNodeCollector = submitNodeCollector;
            this.cameraRenderState = cameraRenderState;
            this.partialTick = partialTick;
            this.packedLight = packedLight;
            this.packedOverlay = packedOverlay;
        }
    }

    public static class ItemBoneRenderContext<T extends LivingEntity & IAnimatableJS> {
        public final BlockAndItemGeoLayer<T, Void, net.liopyu.entityjs.client.renderstate.EntityJSLivingEntityRenderState> layer;
        public final PoseStack poseStack;
        public final GeoBone bone;
        public final ItemStack item;
        public final T entity;
        public final EntityRenderState renderState;
        public final SubmitNodeCollector submitNodeCollector;
        public final float partialTick;
        public final int packedLight;
        public final int packedOverlay;

        public ItemBoneRenderContext(BlockAndItemGeoLayer<T, Void, net.liopyu.entityjs.client.renderstate.EntityJSLivingEntityRenderState> layer, PoseStack poseStack, GeoBone bone, ItemStack stack, T animatable,
                                     EntityRenderState renderState, SubmitNodeCollector submitNodeCollector,
                                     float partialTick, int packedLight, int packedOverlay) {
            this.layer = layer;
            this.poseStack = poseStack;
            this.bone = bone;
            this.item = stack;
            this.entity = animatable;
            this.renderState = renderState;
            this.submitNodeCollector = submitNodeCollector;
            this.partialTick = partialTick;
            this.packedLight = packedLight;
            this.packedOverlay = packedOverlay;
        }
    }

    public static class PassengerVehicleContext {

        public final Entity vehicle;


        public final LivingEntity entity;

        public PassengerVehicleContext(Entity vehicle, LivingEntity entity) {
            this.vehicle = vehicle;
            this.entity = entity;
        }
    }

    public static class ApplyRotationsContext<T extends LivingEntity> {
        public final GeoEntityRenderer renderer;
        public final T entity;
        public final PoseStack poseStack;
        public final float ageInTicks;
        public final float rotationYaw;
        public final float partialTick;

        public ApplyRotationsContext(GeoEntityRenderer renderer, T animatable, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
            this.renderer = renderer;
            this.entity = animatable;
            this.poseStack = poseStack;
            this.ageInTicks = ageInTicks;
            this.rotationYaw = rotationYaw;
            this.partialTick = partialTick;
        }
    }

    public static class FinalRenderContext<T extends LivingEntity & IAnimatableJS> {
        public final GeoEntityRenderer<T, ?> renderer;
        public final PoseStack poseStack;
        public final T entity;
        public final BakedGeoModel model;
        public final EntityRenderState renderState;
        public final SubmitNodeCollector submitNodeCollector;
        public final CameraRenderState cameraRenderState;
        public final float partialTick;
        public final int packedLight;
        public final int packedOverlay;
        public final float colour;

        public FinalRenderContext(GeoEntityRenderer<T, ?> renderer, PoseStack poseStack, T animatable, BakedGeoModel model,
                                  EntityRenderState renderState, SubmitNodeCollector submitNodeCollector, CameraRenderState cameraRenderState,
                                  float partialTick, int packedLight, int packedOverlay, float colour) {
            this.renderer = renderer;
            this.poseStack = poseStack;
            this.entity = animatable;
            this.model = model;
            this.renderState = renderState;
            this.submitNodeCollector = submitNodeCollector;
            this.cameraRenderState = cameraRenderState;
            this.partialTick = partialTick;
            this.packedLight = packedLight;
            this.packedOverlay = packedOverlay;
            this.colour = colour;
        }
    }

    public static class RenderContextCustom<T extends LivingEntity & IAnimatableJSCustom> {
        @Info("The animatable entity being rendered")
        public final T entity;

        @Info("The yaw of the entity")
        public final float entityYaw;

        @Info("The partial tick")
        public final float partialTick;

        @Info("The pose stack for transformations")
        public final PoseStack poseStack;

        @Info("The captured entity render state")
        public final EntityRenderState renderState;

        @Info("The collector used to submit render nodes")
        public final SubmitNodeCollector submitNodeCollector;

        @Info("The captured camera render state")
        public final CameraRenderState cameraRenderState;

        @Info("The packed light information")
        public final int packedLight;

        public RenderContextCustom(T entity, float entityYaw, float partialTick,
                                   PoseStack poseStack, EntityRenderState renderState, SubmitNodeCollector submitNodeCollector,
                                   CameraRenderState cameraRenderState, int packedLight) {
            this.entity = entity;
            this.entityYaw = entityYaw;
            this.partialTick = partialTick;
            this.poseStack = poseStack;
            this.renderState = renderState;
            this.submitNodeCollector = submitNodeCollector;
            this.cameraRenderState = cameraRenderState;
            this.packedLight = packedLight;
        }
    }

    public static class IsWalkableContext {
        public final float pRelativeX;
        public final float pRelativeZ;

        public IsWalkableContext(float pRelativeX, float pRelativeZ) {
            this.pRelativeX = pRelativeX;
            this.pRelativeZ = pRelativeZ;
        }
    }

    public static class RotLerpContext {
        public final float sourceAngle;
        public final float targetAngle;
        public final float maximumChange;

        public RotLerpContext(float sourceAngle, float targetAngle, float maximumChange) {
            this.sourceAngle = sourceAngle;
            this.targetAngle = targetAngle;
            this.maximumChange = maximumChange;
        }
    }

    public static class SetWantedPositionContext {
        public final double wantedX;
        public final double wantedY;
        public final double wantedZ;
        public final double speedModifier;

        public SetWantedPositionContext(double wantedX, double wantedY, double wantedZ, double speedModifier) {
            this.wantedX = wantedX;
            this.wantedY = wantedY;
            this.wantedZ = wantedZ;
            this.speedModifier = speedModifier;
        }
    }

    public static class StrafeContext {
        public final float forward;
        public final float strafe;

        public StrafeContext(float forward, float strafe) {
            this.forward = forward;
            this.strafe = strafe;
        }
    }

    public static class RotationContext {
        public final double wantedX;
        public final double wantedY;
        public final double wantedZ;
        public final Mob entity;

        public RotationContext(double wantedX, double wantedY, double wantedZ, Mob entity) {
            this.wantedX = wantedX;
            this.wantedY = wantedY;
            this.wantedZ = wantedZ;
            this.entity = entity;
        }
    }

    public static class RotationTowardsContext {
        public final float from;
        public final float to;
        public final float maxDelta;

        public RotationTowardsContext(float from, float to, float maxDelta) {
            this.from = from;
            this.to = to;
            this.maxDelta = maxDelta;
        }
    }

    public static class RendererModelContext implements EntityJSCallbackControlContext {
        @Info("The entity")
        public final Entity entity;
        @Info("The entity's renderer")
        public final EntityRenderer<?, ?> renderer;
        @Info("The entity's model")
        public final EntityModel<?> model;
        @Info("The entity render state, when available")
        public final EntityRenderState renderState;
        @Info("The renderer's default texture location for this render pass, when available")
        public final Identifier textureLocation;
        @Info("The renderer's default render type for this render pass, when available")
        public final RenderType renderType;

        public RendererModelContext(Entity entity, EntityRenderer<?, ?> renderer, EntityModel<?> model) {
            this(entity, renderer, model, null, null, null);
        }

        public RendererModelContext(Entity entity, EntityRenderer<?, ?> renderer, EntityModel<?> model, EntityRenderState renderState, Identifier textureLocation, RenderType renderType) {
            this.entity = entity;
            this.renderer = renderer;
            this.model = model;
            this.renderState = renderState;
            this.textureLocation = textureLocation;
            this.renderType = renderType;
        }
    }

    public static class ChangeDimensionsContext {
        public final Entity entity;
        public final Level to;
        public final Level from;

        public ChangeDimensionsContext(Entity entity, Level to, Level from) {
            this.entity = entity;
            this.to = to;
            this.from = from;
        }
    }

    public static class EntityModelFactoryContext {
        @Info("The renderer context")
        public final Object rendererContext;
        @Info("The custom entity builder")
        public final CustomEntityBuilder builder;
        @Info("The entity type id")
        public final Identifier id;

        public EntityModelFactoryContext(Object rendererContext, CustomEntityBuilder builder) {
            this.rendererContext = rendererContext;
            this.builder = builder;
            this.id = builder.id;
        }

        @Info("Bakes a model layer into a ModelPart")
        public ModelPart bakeLayer(ModelLayerLocation layer) {
            return rendererContext().bakeLayer(layer);
        }

        @Info("Returns Minecraft's entity model set")
        public EntityModelSet getModelSet() {
            return rendererContext().getModelSet();
        }

        @Info("Returns Minecraft's item renderer")
        public ItemModelResolver getItemRenderer() {
            return rendererContext().getItemModelResolver();
        }

        @Info("Returns Minecraft's block render dispatcher")
        public BlockModelResolver getBlockRenderDispatcher() {
            return rendererContext().getBlockModelResolver();
        }

        @Info("Returns Minecraft's item-in-hand renderer")
        public ItemModelResolver getItemInHandRenderer() {
            return rendererContext().getItemModelResolver();
        }

        @Info("Returns Minecraft's resource manager")
        public ResourceManager getResourceManager() {
            return rendererContext().getResourceManager();
        }

        @Info("Returns Minecraft's model manager")
        public EntityModelSet getModelManager() {
            return rendererContext().getModelSet();
        }

        @Info("Returns Minecraft's entity render dispatcher")
        public EntityRenderDispatcher getEntityRenderDispatcher() {
            return rendererContext().getEntityRenderDispatcher();
        }

        @Info("Returns Minecraft's font renderer")
        public Font getFont() {
            return rendererContext().getFont();
        }

        private EntityRendererProvider.Context rendererContext() {
            return (EntityRendererProvider.Context) rendererContext;
        }
    }

    public static class EntityRendererFactoryContext {
        @Info("The renderer context")
        public final Object rendererContext;
        @Info("The custom entity builder")
        public final CustomEntityBuilder builder;
        @Info("The entity type id")
        public final Identifier id;

        public EntityRendererFactoryContext(Object rendererContext, CustomEntityBuilder builder) {
            this.rendererContext = rendererContext;
            this.builder = builder;
            this.id = builder.id;
        }

        @Info("Bakes a model layer into a ModelPart")
        public ModelPart bakeLayer(ModelLayerLocation layer) {
            return rendererContext().bakeLayer(layer);
        }

        @Info("Returns Minecraft's entity model set")
        public EntityModelSet getModelSet() {
            return rendererContext().getModelSet();
        }

        @Info("Returns Minecraft's item renderer")
        public ItemModelResolver getItemRenderer() {
            return rendererContext().getItemModelResolver();
        }

        @Info("Returns Minecraft's block render dispatcher")
        public BlockModelResolver getBlockRenderDispatcher() {
            return rendererContext().getBlockModelResolver();
        }

        @Info("Returns Minecraft's item-in-hand renderer")
        public ItemModelResolver getItemInHandRenderer() {
            return rendererContext().getItemModelResolver();
        }

        @Info("Returns Minecraft's resource manager")
        public ResourceManager getResourceManager() {
            return rendererContext().getResourceManager();
        }

        @Info("Returns Minecraft's model manager")
        public EntityModelSet getModelManager() {
            return rendererContext().getModelSet();
        }

        @Info("Returns Minecraft's entity render dispatcher")
        public EntityRenderDispatcher getEntityRenderDispatcher() {
            return rendererContext().getEntityRenderDispatcher();
        }

        @Info("Returns Minecraft's font renderer")
        public Font getFont() {
            return rendererContext().getFont();
        }

        private EntityRendererProvider.Context rendererContext() {
            return (EntityRendererProvider.Context) rendererContext;
        }
    }

    public static class GoalContext {
        @Info("The mob entity")
        public final Mob entity;
        @Info("The goal from the mob's current goal list")
        public final Goal goal;

        public GoalContext(Mob entity, Goal goal) {
            this.entity = entity;
            this.goal = goal;
        }
    }

    public static class PositionRiderContext implements EntityJSCallbackControlContext {
        @Info("The vehicle entity")
        public final Entity entity;

        @Info("The passenger")
        public final Entity passenger;
        @Info("The move function")
        public final Entity.MoveFunction moveFunction;

        public PositionRiderContext(Entity entity, Entity passenger, Entity.MoveFunction moveFunction) {
            this.entity = entity;
            this.passenger = passenger;
            this.moveFunction = moveFunction;
        }
    }

    public static class PreRenderContext<T> {
        @Info("The PoseStack")
        public final PoseStack poseStack;

        @Info("The animatable entity")
        public final T entity;

        @Info("The baked model")
        public final BakedGeoModel bakedModel;

        @Info("The render type")
        public final RenderType renderType;

        @Info("The captured entity render state")
        public final EntityRenderState renderState;

        @Info("The collector used to submit render nodes")
        public final SubmitNodeCollector submitNodeCollector;

        @Info("The captured camera render state")
        public final CameraRenderState cameraRenderState;

        @Info("The partial tick")
        public final float partialTick;

        @Info("The packed light")
        public final int packedLight;

        @Info("The packed overlay")
        public final int packedOverlay;

        public PreRenderContext(PoseStack poseStack, T entity, BakedGeoModel bakedModel, RenderType renderType,
                                EntityRenderState renderState, SubmitNodeCollector submitNodeCollector, CameraRenderState cameraRenderState,
                                float partialTick,
                                int packedLight, int packedOverlay) {
            this.poseStack = poseStack;
            this.entity = entity;
            this.bakedModel = bakedModel;
            this.renderType = renderType;
            this.renderState = renderState;
            this.submitNodeCollector = submitNodeCollector;
            this.cameraRenderState = cameraRenderState;
            this.partialTick = partialTick;
            this.packedLight = packedLight;
            this.packedOverlay = packedOverlay;
        }
    }

    public static class ScaleModelRenderContext {
        public final GeoEntityRenderer renderer;
        public final float widthScale;
        public final float heightScale;
        public final PoseStack poseStack;
        public final LivingEntity entity;
        public final BakedGeoModel model;
        public final boolean isReRender;
        public final float partialTick;
        public final int packedLight;
        public final int packedOverlay;

        public ScaleModelRenderContext(GeoEntityRenderer renderer, float widthScale, float heightScale, PoseStack poseStack, LivingEntity entity, BakedGeoModel model, boolean isReRender, float partialTick, int packedLight, int packedOverlay) {
            this.renderer = renderer;
            this.widthScale = widthScale;
            this.heightScale = heightScale;
            this.poseStack = poseStack;
            this.entity = entity;
            this.model = model;
            this.isReRender = isReRender;
            this.partialTick = partialTick;
            this.packedLight = packedLight;
            this.packedOverlay = packedOverlay;
        }
    }

    public static class ScaleModelRenderContextNL<T extends Entity> {
        public final float widthScale;
        public final float heightScale;
        public final PoseStack poseStack;
        public final T entity;
        public final BakedGeoModel model;
        public final boolean isReRender;
        public final float partialTick;
        public final int packedLight;
        public final int packedOverlay;

        public ScaleModelRenderContextNL(float widthScale, float heightScale, PoseStack poseStack, T entity, BakedGeoModel model, boolean isReRender, float partialTick, int packedLight, int packedOverlay) {
            this.widthScale = widthScale;
            this.heightScale = heightScale;
            this.poseStack = poseStack;
            this.entity = entity;
            this.model = model;
            this.isReRender = isReRender;
            this.partialTick = partialTick;
            this.packedLight = packedLight;
            this.packedOverlay = packedOverlay;
        }
    }

    public static class PartEntityParams<T extends LivingEntity> {
        public final String name;
        public final float width;
        public final float height;
        public final PartBuilder<T> builder;

        public PartEntityParams(String name, float width, float height, PartBuilder<T> builder) {
            this.name = name;
            this.width = width;
            this.height = height;
            this.builder = builder;
        }
    }


    public static class PlayerEntityContext implements EntityJSCallbackControlContext {
        @Info("The living entity associated with the player")
        public final LivingEntity entity;

        @Info("The player entity")
        public final Player player;

        public PlayerEntityContext(Player player, LivingEntity entity) {
            this.entity = entity;
            this.player = player;
        }
    }

    public static class EntityLevelContext implements EntityJSCallbackControlContext {
        @Info("The living entity")
        public final LivingEntity entity;

        @Info("The level")
        public final Level level;

        public EntityLevelContext(Level level, LivingEntity entity) {
            this.entity = entity;
            this.level = level;
        }
    }

    public static class CollidingProjectileEntityContext implements EntityJSCallbackControlContext {
        @Info("The colliding entity")
        public final Entity entity;

        @Info("The the target being collided with")
        public final Entity target;

        public CollidingProjectileEntityContext(Entity entity, Entity target) {
            this.entity = entity;
            this.target = target;
        }
    }

    public static class CollidingEntityContext {
        @Info("The entity getting collided with")
        public final LivingEntity entity;

        @Info("The entity colliding")
        public final Entity collidingEntity;

        public CollidingEntityContext(LivingEntity entity, Entity collidingEntity) {
            this.entity = entity;
            this.collidingEntity = collidingEntity;
        }
    }

    public static class BreedableEntityContext {
        @Info("The entity who mated.")
        public final AgeableMob entity;
        @Info("The other parent the entity mated with.")
        public final AgeableMob mate;

        @Info("The Server Level")
        public final ServerLevel level;

        public BreedableEntityContext(AgeableMob entity, AgeableMob mate, ServerLevel level) {
            this.entity = entity;
            this.mate = mate;
            this.level = level;
        }
    }

    public static class EntityBlockPosContext implements EntityJSCallbackControlContext {
        @Info("The living entity")
        public final LivingEntity entity;

        @Info("The block position")
        public final BlockPos blockPos;

        public EntityBlockPosContext(LivingEntity entity, BlockPos blockPos) {
            this.entity = entity;
            this.blockPos = blockPos;
        }
    }

    public static class PassengerEntityContext {

        public final Entity passenger;


        public final LivingEntity entity;

        public PassengerEntityContext(Entity passenger, LivingEntity entity) {
            this.passenger = passenger;
            this.entity = entity;
        }
    }

    public static class LivingEntityContext implements EntityJSCallbackControlContext {

        public final LivingEntity entity;


        public final LivingEntity target;

        public LivingEntityContext(LivingEntity entity, LivingEntity target) {
            this.entity = entity;
            this.target = target;
        }
    }


    public static class EntityItemLevelContext implements EntityJSCallbackControlContext {
        @Info("The living entity")
        public final LivingEntity entity;

        @Info("The item stack")
        public final ItemStack itemStack;

        @Info("The level")
        public final Level level;

        public EntityItemLevelContext(LivingEntity entity, ItemStack itemStack, Level level) {
            this.entity = entity;
            this.itemStack = itemStack;
            this.level = level;
        }
    }

    public static class FoodItemLevelContext {
        @Info("The living entity")
        public final LivingEntity entity;

        @Info("The item stack")
        public final ItemStack itemStack;

        @Info("The level")
        public final Level level;
        @Info("The food properties of the itemStack being eaten")
        public final FoodProperties foodProperties;

        public FoodItemLevelContext(LivingEntity entity, ItemStack itemStack, Level level, FoodProperties properties) {
            this.entity = entity;
            this.itemStack = itemStack;
            this.level = level;
            this.foodProperties = properties;
        }
    }


    public static class DamageContext {
        @Info("The living entity that is the target of the damage")
        public final LivingEntity entity;

        @Info("The server level where the damage is being checked, when available")
        public final ServerLevel level;

        @Info("The source of the damage")
        public final DamageSource damageSource;

        public DamageContext(LivingEntity entity, DamageSource damageSource) {
            this(entity, damageSource, null);
        }

        public DamageContext(LivingEntity entity, DamageSource damageSource, ServerLevel level) {
            this.entity = entity;
            this.damageSource = damageSource;
            this.level = level;
        }
    }


    public static class DeathContext implements EntityJSCallbackControlContext {
        @Info("The living entity that has died")
        public final LivingEntity entity;

        @Info("The source of the damage causing the death")
        public final DamageSource damageSource;

        public DeathContext(LivingEntity entity, DamageSource damageSource) {
            this.entity = entity;
            this.damageSource = damageSource;
        }
    }

    public static class HurtContext {
        @Info("The living entity that was hurt")
        public final LivingEntity entity;

        @Info("The source of the damage")
        public final DamageSource damageSource;

        public HurtContext(LivingEntity entity, DamageSource damageSource) {
            this.entity = entity;
            this.damageSource = damageSource;
        }
    }

    public static class EntityHurtContext {
        @Info("The entity that was hurt")
        public final Entity entity;

        @Info("The source of the damage")
        public final DamageSource damageSource;
        @Info("The source of the damage")
        public final float damageAmount;

        public EntityHurtContext(Entity entity, DamageSource damageSource, float damageAmount) {
            this.entity = entity;
            this.damageSource = damageSource;
            this.damageAmount = damageAmount;
        }
    }

    public static class PartHurtContext<T extends LivingEntity> {
        @Info("The part of the entity that was hurt")
        public final PartEntity<T> part;
        @Info("The source of the damage")
        public final DamageSource source;
        @Info("The source of the damage")
        public final float amount;
        @Info("The parent of the part entity")
        public final LivingEntity entity;

        public PartHurtContext(PartEntity<T> part, DamageSource source, float amount, LivingEntity entity) {
            this.part = part;
            this.source = source;
            this.amount = amount;
            this.entity = entity;
        }
    }

    public static class EntityDamageContext implements EntityJSCallbackControlContext {
        @Info("The source of the damage")
        public final DamageSource damageSource;

        @Info("The amount of damage inflicted")
        public final float damageAmount;

        @Info("The living entity receiving the damage")
        public final LivingEntity entity;

        @Info("The server level where the damage was applied, when available")
        public final ServerLevel level;

        public EntityDamageContext(DamageSource damageSource, float damageAmount, LivingEntity entity) {
            this(damageSource, damageAmount, entity, null);
        }

        public EntityDamageContext(DamageSource damageSource, float damageAmount, LivingEntity entity, ServerLevel level) {
            this.damageSource = damageSource;
            this.damageAmount = damageAmount;
            this.entity = entity;
            this.level = level;
        }
    }


    public static class MayInteractContext {
        @Info("The level where the interaction may occur")
        public final Level level;

        @Info("The position where the interaction may occur")
        public final BlockPos pos;

        @Info("The living entity involved in the interaction")
        public final LivingEntity entity;

        public MayInteractContext(Level level, BlockPos pos, LivingEntity entity) {
            this.level = level;
            this.pos = pos;
            this.entity = entity;
        }
    }


    public static class CanTrampleContext {
        @Info("The server level where trampling is being checked")
        public final ServerLevel level;

        @Info("The block state at the position")
        public final BlockState state;

        @Info("The position of the block being considered for trampling")
        public final BlockPos pos;

        @Info("The distance fallen before trampling (if applicable)")
        public final double fallDistance;

        @Info("The living entity attempting to trample the block")
        public final LivingEntity entity;

        public CanTrampleContext(BlockState state, BlockPos pos, float fallDistance, LivingEntity entity) {
            this(null, state, pos, fallDistance, entity);
        }

        public CanTrampleContext(ServerLevel level, BlockState state, BlockPos pos, double fallDistance, LivingEntity entity) {
            this.level = level;
            this.state = state;
            this.pos = pos;
            this.fallDistance = fallDistance;
            this.entity = entity;
        }
    }

    public static class ItemUseContext {
        @Info("The level of the entity using the item")
        public final Level level;

        @Info("The player interacting with the item")
        public final Player player;

        @Info("The hand used for interaction")
        public final InteractionHand hand;

        public ItemUseContext(Level level, Player player, InteractionHand hand) {
            this.level = level;
            this.player = player;
            this.hand = hand;
        }
    }

    public static class EntityInteractContext implements EntityJSCallbackControlContext {
        @Info("The entity being interacted with")
        public final Entity entity;

        @Info("The player interacting with the entity")
        public final Player player;

        @Info("The hand used for interaction")
        public final InteractionHand hand;

        public EntityInteractContext(Entity entity, Player player, InteractionHand hand) {
            this.entity = entity;
            this.player = player;
            this.hand = hand;
        }
    }

    public static class MobInteractContext implements EntityJSCallbackControlContext {
        @Info("The living entity being interacted with")
        public final LivingEntity entity;

        @Info("The player interacting with the living entity")
        public final Player player;

        @Info("The hand used for interaction")
        public final InteractionHand hand;

        public MobInteractContext(LivingEntity entity, Player player, InteractionHand hand) {
            this.entity = entity;
            this.player = player;
            this.hand = hand;
        }
    }


    public static class OnEffectContext implements EntityJSCallbackControlContext {
        @Info("The living entity affected by the mob effect")
        public final LivingEntity entity;

        @Info("The mob effect instance applied to the living entity")
        public final MobEffectInstance effect;

        public OnEffectContext(MobEffectInstance effect, LivingEntity entity) {
            this.entity = entity;
            this.effect = effect;
        }
    }

    public static class ArrowLivingEntityContext {
        @Info("The living entity hit by the arrow.")
        public final LivingEntity entity;

        @Info("The arrow being fired.")
        public final AbstractArrow arrow;

        public ArrowLivingEntityContext(AbstractArrow arrow, LivingEntity entity) {
            this.entity = entity;
            this.arrow = arrow;
        }
    }

    public static class EntityServerLevelContext {
        @Info("The server level of the entity")
        public final ServerLevel level;

        @Info("The living entity")
        public final LivingEntity entity;

        public EntityServerLevelContext(ServerLevel level, LivingEntity entity) {
            this.level = level;
            this.entity = entity;
        }
    }

    public static class EntityEntityServerLevelContext implements EntityJSCallbackControlContext {
        @Info("The server level of the entity")
        public final ServerLevel level;

        @Info("The living entity")
        public final LivingEntity entity;

        @Info("The target entity")
        public final Entity target;

        public EntityEntityServerLevelContext(ServerLevel level, LivingEntity entity, Entity target) {
            this.level = level;
            this.entity = entity;
            this.target = target;
        }
    }

    public static class ThunderHitContext {
        @Info("The server level where the lightning strike occurred")
        public final ServerLevel level;

        @Info("The lightning bolt that struck")
        public final LightningBolt lightningBolt;

        @Info("The living entity affected by the lightning strike")
        public final LivingEntity entity;

        public ThunderHitContext(ServerLevel level, LightningBolt lightningBolt, LivingEntity entity) {
            this.level = level;
            this.lightningBolt = lightningBolt;
            this.entity = entity;
        }
    }


    public static class TargetChangeContext implements EntityJSCallbackControlContext {
        @Info("The new target entity")
        public final LivingEntity target;

        @Info("The entity whose target is changing")
        public final Mob entity;

        public TargetChangeContext(LivingEntity target, Mob entity) {
            this.target = target;
            this.entity = entity;
        }
    }


    public static class AutoAttackContext implements EntityJSCallbackControlContext {
        @Info("The target entity that is being attacked")
        public final LivingEntity target;

        @Info("The attacking entity")
        public final LivingEntity entity;

        public AutoAttackContext(LivingEntity target, LivingEntity entity) {
            this.target = target;
            this.entity = entity;
        }
    }


    public static class CalculateFallDamageContext implements EntityJSCallbackControlContext {
        @Info("The height from which the entity is falling")
        public final double fallHeight;

        @Info("The multiplier applied to calculate fall damage")
        public final float damageMultiplier;

        @Info("The living entity experiencing fall damage calculation")
        public final LivingEntity entity;

        public CalculateFallDamageContext(double fallHeight, float damageMultiplier, LivingEntity entity) {
            this.fallHeight = fallHeight;
            this.damageMultiplier = damageMultiplier;
            this.entity = entity;
        }
    }


    public static class EntityItemStackContext implements EntityJSCallbackControlContext {
        @Info("The item stack")
        public final ItemStack item;

        @Info("The living entity")
        public final LivingEntity entity;

        public EntityItemStackContext(ItemStack item, LivingEntity entity) {
            this.item = item;
            this.entity = entity;
        }
    }


    public static class EntityHealContext implements EntityJSCallbackControlContext {
        @Info("The living entity being healed")
        public final LivingEntity entity;

        @Info("The amount of healing applied to the living entity")
        public final float healAmount;

        public EntityHealContext(LivingEntity entity, float healAmount) {
            this.entity = entity;
            this.healAmount = healAmount;
        }
    }


    public static class EntityItemEntityContext implements EntityJSCallbackControlContext {
        @Info("The living entity involved")
        public final LivingEntity entity;

        @Info("The item entity associated with the living entity")
        public final ItemEntity itemEntity;

        public EntityItemEntityContext(LivingEntity entity, ItemEntity itemEntity) {
            this.entity = entity;
            this.itemEntity = itemEntity;
        }
    }


    public static class EntityTypeEntityContext {
        @Info("The living entity")
        public final LivingEntity entity;

        @Info("The target entity type")
        public final EntityType<?> targetType;

        public EntityTypeEntityContext(LivingEntity entity, EntityType<?> targetType) {
            this.entity = entity;
            this.targetType = targetType;
        }
    }


    public static class EntityFluidStateContext implements EntityJSCallbackControlContext {
        @Info("The living entity")
        public final LivingEntity entity;

        @Info("The fluid state associated with the living entity")
        public final FluidState fluidState;

        public EntityFluidStateContext(LivingEntity entity, FluidState fluidState) {
            this.entity = entity;
            this.fluidState = fluidState;
        }
    }


    public static class EntityFallDamageContext implements EntityJSCallbackControlContext {
        @Info("The living entity experiencing fall damage")
        public final LivingEntity entity;

        @Info("The distance fallen by the living entity")
        public final double distance;

        @Info("The multiplier applied to calculate fall damage")
        public final float damageMultiplier;

        @Info("The source of the fall damage")
        public final DamageSource damageSource;

        public EntityFallDamageContext(LivingEntity entity, float damageMultiplier, float distance, DamageSource damageSource) {
            this.entity = entity;
            this.distance = distance;
            this.damageMultiplier = damageMultiplier;
            this.damageSource = damageSource;
        }
    }


    public static class EntityLootContext implements EntityJSCallbackControlContext {
        @Info("The source of the damage causing the loot")
        public final DamageSource damageSource;

        @Info("The server level")
        public final ServerLevel serverLevel;

        @Info("Whether the entity was hit by a player or not")
        public final boolean hitByPlayer;

        @Info("The living entity involved")
        public final LivingEntity entity;

        public EntityLootContext(ServerLevel serverLevel, DamageSource damageSource, boolean hitByPlayer, LivingEntity entity) {
            this.damageSource = damageSource;
            this.serverLevel = serverLevel;
            this.hitByPlayer = hitByPlayer;
            this.entity = entity;
        }
    }


    public static class EntityEquipmentContext implements EntityJSCallbackControlContext {
        @Info("The equipment slot being modified")
        public final EquipmentSlot slot;

        @Info("The item stack previously in the equipment slot")
        public final ItemStack previousStack;

        @Info("The item stack currently in the equipment slot")
        public final ItemStack currentStack;

        @Info("The living entity associated with the equipment change")
        public final LivingEntity entity;

        public EntityEquipmentContext(EquipmentSlot slot, ItemStack previousStack, ItemStack currentStack, LivingEntity entity) {
            this.slot = slot;
            this.previousStack = previousStack;
            this.currentStack = currentStack;
            this.entity = entity;
        }
    }


    public static class EntityPoseDimensionsContext {
        @Info("The pose of the living entity")
        public final Pose pose;

        @Info("The dimensions of the living entity")
        public final EntityDimensions dimensions;

        @Info("The living entity associated with the pose and dimensions")
        public final LivingEntity entity;

        public EntityPoseDimensionsContext(Pose pose, EntityDimensions dimensions, LivingEntity entity) {
            this.pose = pose;
            this.dimensions = dimensions;
            this.entity = entity;
        }
    }


    public static class EntityProjectileWeaponContext {
        @Info("The projectile weapon being used")
        public final ItemStack projectileWeapon;

        @Info("The living entity using the projectile weapon")
        public final LivingEntity entity;

        public EntityProjectileWeaponContext(ItemStack projectileWeapon, LivingEntity entity) {
            this.projectileWeapon = projectileWeapon;
            this.entity = entity;
        }
    }

    public static class EntityBlockPathTypeContext {
        @Info("The type of block pathfinding being considered")
        public final PathType blockPathType;

        @Info("The living entity associated with the block path type")
        public final LivingEntity entity;

        public EntityBlockPathTypeContext(PathType blockPathType, LivingEntity entity) {
            this.blockPathType = blockPathType;
            this.entity = entity;
        }
    }


    public static class EntityAnimalContext {
        @Info("The main animal entity")
        public final Animal animal;

        @Info("The other animal entity")
        public final Animal otherAnimal;

        public EntityAnimalContext(Animal animal, Animal otherAnimal) {
            this.animal = animal;
            this.otherAnimal = otherAnimal;
        }
    }

    public static class LineOfSightContext implements EntityJSCallbackControlContext {
        @Info("The target entity")
        public final Entity targetEntity;

        @Info("The living entity associated with the target entity")
        public final LivingEntity entity;

        public LineOfSightContext(Entity targetEntity, LivingEntity entity) {
            this.targetEntity = targetEntity;
            this.entity = entity;
        }
    }

    public static class VisualContext implements EntityJSCallbackControlContext {
        @Info("The looking entity")
        public final Entity lookingEntity;

        @Info("Our entity which is looked at")
        public final LivingEntity entity;

        public VisualContext(Entity lookingEntity, LivingEntity entity) {
            this.lookingEntity = lookingEntity;
            this.entity = entity;
        }
    }


    public static class LerpToContext implements EntityJSCallbackControlContext {
        @Info("The target x-coordinate for lerping")
        public final double x;

        @Info("The target y-coordinate for lerping")
        public final double y;

        @Info("The target z-coordinate for lerping")
        public final double z;

        @Info("The target yaw for lerping")
        public final float yaw;

        @Info("The target pitch for lerping")
        public final float pitch;

        @Info("The number of position rotation increments")
        public final int posRotationIncrements;

        @Info("The entity to lerp")
        public final Entity entity;

        public LerpToContext(double x, double y, double z, float yaw, float pitch, int posRotationIncrements, Entity entity) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
            this.posRotationIncrements = posRotationIncrements;
            this.entity = entity;
        }
    }


    public static class LevelAnimalContext {
        @Info("The main animal entity")
        public final Animal entity;

        @Info("The mate animal entity")
        public final Animal mate;

        @Info("The server level where the animals reside")
        public final ServerLevel level;

        public LevelAnimalContext(Animal mate, Animal entity, ServerLevel level) {
            this.entity = entity;
            this.mate = mate;
            this.level = level;
        }
    }


    public static class EntityDistanceToPlayerContext implements EntityJSCallbackControlContext {
        @Info("The distance to the closest player")
        public final double distanceToClosestPlayer;

        @Info("The living entity")
        public final LivingEntity entity;

        public EntityDistanceToPlayerContext(double distanceToClosestPlayer, LivingEntity entity) {
            this.distanceToClosestPlayer = distanceToClosestPlayer;
            this.entity = entity;
        }
    }


    public static class EntitySqrDistanceContext implements EntityJSCallbackControlContext {
        @Info("The squared distance to the player")
        public final double distanceToPlayer;

        @Info("The entity")
        public final Entity entity;

        public EntitySqrDistanceContext(double distanceToPlayer, Entity entity) {
            this.distanceToPlayer = distanceToPlayer;
            this.entity = entity;
        }
    }


    public static class MovementContext implements EntityJSCallbackControlContext {
        @Info("The type of mover responsible for the movement")
        public final MoverType moverType;

        @Info("The position to which the entity is moving")
        public final Vec3 position;

        @Info("The entity undergoing movement")
        public final Entity entity;

        public MovementContext(MoverType moverType, Vec3 position, Entity entity) {
            this.moverType = moverType;
            this.position = position;
            this.entity = entity;
        }
    }

    public static class PlayStepSoundContext implements EntityJSCallbackControlContext {
        @Info("The entity playing the step sound")
        public final Entity entity;

        @Info("The position of the stepped block")
        public final BlockPos pos;

        @Info("The block state used for the step sound")
        public final BlockState blockState;

        public PlayStepSoundContext(Entity entity, BlockPos pos, BlockState blockState) {
            this.entity = entity;
            this.pos = pos;
            this.blockState = blockState;
        }
    }

    public static class PlaySwimSoundContext implements EntityJSCallbackControlContext {
        @Info("The entity playing the swim sound")
        public final Entity entity;

        @Info("The computed swim sound volume")
        public final float volume;

        public PlaySwimSoundContext(Entity entity, float volume) {
            this.entity = entity;
            this.volume = volume;
        }
    }

    public static class PlayMuffledStepSoundContext implements EntityJSCallbackControlContext {
        @Info("The entity playing the muffled step sound")
        public final Entity entity;

        @Info("The block state used for the muffled step sound")
        public final BlockState blockState;

        @Info("The position of the muffled step sound block")
        public final BlockPos pos;

        public PlayMuffledStepSoundContext(Entity entity, BlockState blockState, BlockPos pos) {
            this.entity = entity;
            this.blockState = blockState;
            this.pos = pos;
        }
    }

    public static class PlayCombinationStepSoundsContext implements EntityJSCallbackControlContext {
        @Info("The entity playing the combination step sounds")
        public final Entity entity;

        @Info("The primary block state used for the step sound")
        public final BlockState primaryStepSound;

        @Info("The secondary block state used for the muffled step sound")
        public final BlockState secondaryStepSound;

        @Info("The position of the primary step sound block")
        public final BlockPos primaryPos;

        @Info("The position of the secondary step sound block")
        public final BlockPos secondaryPos;

        public PlayCombinationStepSoundsContext(Entity entity, BlockState primaryStepSound, BlockState secondaryStepSound, BlockPos primaryPos, BlockPos secondaryPos) {
            this.entity = entity;
            this.primaryStepSound = primaryStepSound;
            this.secondaryStepSound = secondaryStepSound;
            this.primaryPos = primaryPos;
            this.secondaryPos = secondaryPos;
        }
    }

    public static class Vec3Context implements EntityJSCallbackControlContext {
        @Info("The Travel Vector of the entity.")
        public final Vec3 vec3;

        @Info("The entity undergoing movement")
        public final LivingEntity entity;

        public Vec3Context(Vec3 vec3, LivingEntity entity) {
            this.vec3 = vec3;
            this.entity = entity;
        }
    }

    public static class EntityBlockPosLevelContext implements EntityJSCallbackControlContext {
        @Info("The block position")
        public final BlockPos pos;

        @Info("The level reader")
        public final LevelReader levelReader;

        @Info("The living entity")
        public final LivingEntity entity;

        public EntityBlockPosLevelContext(BlockPos pos, LevelReader levelReader, LivingEntity entity) {
            this.pos = pos;
            this.levelReader = levelReader;
            this.entity = entity;
        }
    }


    public static class EntityPlayerContext implements EntityJSCallbackControlContext {
        @Info("The entity")
        public final Entity entity;

        @Info("The player")
        public final Player player;

        public EntityPlayerContext(Player player, Entity entity) {
            this.entity = entity;
            this.player = player;
        }
    }

    public static class ProjectileEntityHitContext implements EntityJSCallbackControlContext {
        @Info("The projectile that was thrown")
        public final Projectile entity;

        @Info("The result of the hit")
        public final EntityHitResult result;

        public ProjectileEntityHitContext(EntityHitResult result, Projectile entity) {
            this.entity = entity;
            this.result = result;
        }
    }


    public static class ProjectileBlockHitContext implements EntityJSCallbackControlContext {
        @Info("The throwable item projectile that hit the block")
        public final Projectile entity;

        @Info("The result of the hit on the block")
        public final BlockHitResult result;

        public ProjectileBlockHitContext(BlockHitResult result, Projectile entity) {
            this.entity = entity;
            this.result = result;
        }
    }


    public static class ArrowEntityHitContext {
        @Info("The abstract arrow entity")
        public final AbstractArrow entity;

        @Info("The result of the hit on the entity")
        public final EntityHitResult result;

        public ArrowEntityHitContext(EntityHitResult result, AbstractArrow entity) {
            this.entity = entity;
            this.result = result;
        }
    }


    public static class ArrowBlockHitContext {
        @Info("The abstract arrow entity")
        public final AbstractArrow entity;

        @Info("The result of the hit on the block")
        public final BlockHitResult result;

        public ArrowBlockHitContext(BlockHitResult result, AbstractArrow entity) {
            this.entity = entity;
            this.result = result;
        }
    }


    public static class ArrowPlayerContext {
        @Info("The abstract arrow entity")
        public final AbstractArrow entity;

        @Info("The player")
        public final Player player;

        public ArrowPlayerContext(Player player, AbstractArrow entity) {
            this.entity = entity;
            this.player = player;
        }
    }

    public static class RenderContext<T extends LivingEntity & IAnimatableJS> {
        public final GeoEntityRenderer<T, ?> renderer;
        @Info("The animatable entity being rendered")
        public final T entity;

        @Info("The yaw of the entity")
        public final float entityYaw;

        @Info("The partial tick")
        public final float partialTick;

        @Info("The pose stack for transformations")
        public final PoseStack poseStack;

        @Info("The captured entity render state")
        public final EntityRenderState renderState;

        @Info("The collector used to submit render nodes")
        public final SubmitNodeCollector submitNodeCollector;

        @Info("The captured camera render state")
        public final CameraRenderState cameraRenderState;

        @Info("The packed light information")
        public final int packedLight;

        public RenderContext(GeoEntityRenderer<T, ?> renderer, T entity, float entityYaw, float partialTick,
                             PoseStack poseStack, EntityRenderState renderState, SubmitNodeCollector submitNodeCollector,
                             CameraRenderState cameraRenderState, int packedLight) {
            this.renderer = renderer;
            this.entity = entity;
            this.entityYaw = entityYaw;
            this.partialTick = partialTick;
            this.poseStack = poseStack;
            this.renderState = renderState;
            this.submitNodeCollector = submitNodeCollector;
            this.cameraRenderState = cameraRenderState;
            this.packedLight = packedLight;
        }
    }

    public static class NLRenderContext<T extends Entity> {
        @Info("The animatable entity being rendered")
        public final T entity;

        @Info("The yaw of the entity")
        public final float entityYaw;

        @Info("The partial tick")
        public final float partialTick;

        @Info("The pose stack for transformations")
        public final PoseStack poseStack;

        @Info("The captured entity render state")
        public final EntityRenderState renderState;

        @Info("The collector used to submit render nodes")
        public final SubmitNodeCollector submitNodeCollector;

        @Info("The captured camera render state")
        public final CameraRenderState cameraRenderState;

        @Info("The packed light information")
        public final int packedLight;

        public NLRenderContext(T entity, float entityYaw, float partialTick,
                               PoseStack poseStack, EntityRenderState renderState, SubmitNodeCollector submitNodeCollector,
                               CameraRenderState cameraRenderState, int packedLight) {
            this.entity = entity;
            this.entityYaw = entityYaw;
            this.partialTick = partialTick;
            this.poseStack = poseStack;
            this.renderState = renderState;
            this.submitNodeCollector = submitNodeCollector;
            this.cameraRenderState = cameraRenderState;
            this.packedLight = packedLight;
        }
    }

    public static class EPassengerEntityContext implements EntityJSCallbackControlContext {

        public final Entity passenger;


        public final Entity entity;

        public EPassengerEntityContext(Entity passenger, Entity entity) {
            this.passenger = passenger;
            this.entity = entity;
        }
    }

    public static class ECollidingEntityContext implements EntityJSCallbackControlContext {
        @Info("The entity getting collided with")
        public final Entity entity;

        @Info("The entity colliding")
        public final Entity collidingEntity;

        public ECollidingEntityContext(Entity entity, Entity collidingEntity) {
            this.entity = entity;
            this.collidingEntity = collidingEntity;
        }
    }

    public static class ECanTrampleContext implements EntityJSCallbackControlContext {
        @Info("The server level where trampling is being checked")
        public final ServerLevel level;

        @Info("The block state at the position")
        public final BlockState state;

        @Info("The position of the block being considered for trampling")
        public final BlockPos pos;

        @Info("The distance fallen before trampling (if applicable)")
        public final double fallDistance;

        @Info("The entity attempting to trample the block")
        public final Entity entity;

        public ECanTrampleContext(ServerLevel level, BlockState state, BlockPos pos, double fallDistance, Entity entity) {
            this.level = level;
            this.state = state;
            this.pos = pos;
            this.fallDistance = fallDistance;
            this.entity = entity;
        }
    }

    public static class EDamageContext implements EntityJSCallbackControlContext {
        @Info("The entity that is the target of the damage")
        public final Entity entity;

        @Info("The source of the damage")
        public final DamageSource damageSource;

        @Info("The server level where the damage is being checked")
        public final ServerLevel level;

        public EDamageContext(Entity entity, DamageSource damageSource) {
            this(entity, damageSource, null);
        }

        public EDamageContext(Entity entity, DamageSource damageSource, ServerLevel level) {
            this.entity = entity;
            this.damageSource = damageSource;
            this.level = level;
        }
    }

    public static class EThunderHitContext implements EntityJSCallbackControlContext {
        @Info("The server level where the lightning strike occurred")
        public final ServerLevel level;

        @Info("The lightning bolt that struck")
        public final LightningBolt lightningBolt;

        @Info("The entity affected by the lightning strike")
        public final Entity entity;

        public EThunderHitContext(ServerLevel level, LightningBolt lightningBolt, Entity entity) {
            this.level = level;
            this.lightningBolt = lightningBolt;
            this.entity = entity;
        }
    }

    public static class EEntityFallDamageContext implements EntityJSCallbackControlContext {
        @Info("The entity experiencing fall damage")
        public final Entity entity;

        @Info("The distance fallen by the living entity")
        public final double distance;

        @Info("The multiplier applied to calculate fall damage")
        public final float damageMultiplier;

        @Info("The source of the fall damage")
        public final DamageSource damageSource;

        public EEntityFallDamageContext(Entity entity, float damageMultiplier, double distance, DamageSource damageSource) {
            this.entity = entity;
            this.distance = distance;
            this.damageMultiplier = damageMultiplier;
            this.damageSource = damageSource;
        }
    }

    public static class EMayInteractContext implements EntityJSCallbackControlContext {
        @Info("The level where the interaction may occur")
        public final Level level;

        @Info("The position where the interaction may occur")
        public final BlockPos pos;

        @Info("The entity involved in the interaction")
        public final Entity entity;

        public EMayInteractContext(Level level, BlockPos pos, Entity entity) {
            this.level = level;
            this.pos = pos;
            this.entity = entity;
        }
    }
}
