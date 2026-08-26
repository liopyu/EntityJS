package net.liopyu.entityjs.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.liopyu.entityjs.builders.modification.ModifyEntityBuilder;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.liopyu.entityjs.util.EntityJSUtils;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;

import static net.liopyu.entityjs.events.EntityModificationEventJS.getOrCreate;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRendererMixin {
    @Unique
    private Map<EntityType<?>, Object> entityJs$builders;
    @Unique
    private final Map<EntityRenderState, Entity> entityJs$entitiesByState = new WeakHashMap<>();
    @Unique
    private final Map<EntityRenderState, Object> entityJs$renderOverrides = new WeakHashMap<>();

    @Inject(method = "extractEntity", at = @At("RETURN"))
    private <E extends Entity> void entityjs$captureEntity(E entity, float partialTicks, CallbackInfoReturnable<EntityRenderState> cir) {
        EntityRenderState state = cir.getReturnValue();
        if (state != null) {
            entityJs$entitiesByState.put(state, entity);
        }
    }

    @Inject(method = "submit", at = @At("HEAD"))
    private <S extends EntityRenderState> void entityjs$prepareOverride(S state, CameraRenderState camera, double x, double y, double z,
                                                                        PoseStack poseStack, SubmitNodeCollector collector, CallbackInfo ci) {
        Entity entity = entityJs$entitiesByState.get(state);
        if (entity == null || EntityJSUtils.handlesOwnEntityJsCallbacks(entity)) {
            return;
        }
        Object candidate = entityJs$builder(entity.getType(), entity);
        if (!(candidate instanceof ModifyEntityBuilder builder)) {
            return;
        }
        if (builder.setTextureLocation != null && builder.setRenderType != null) {
            EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: You may not set both setRenderType and setTextureLocation at the same time for entity: " + entity.getType() + ".");
            return;
        }

        EntityRenderDispatcher dispatcher = (EntityRenderDispatcher) (Object) this;
        EntityRenderer<?, ?> renderer = dispatcher.getRenderer(state);
        ContextUtils.RendererModelContext context = new ContextUtils.RendererModelContext(entity, renderer, null, state, null, null);
        try {
            Object override = null;
            if (builder.setTextureLocation != null) {
                Object value = builder.setTextureLocation.apply(context);
                override = EntityJSHelperClass.convertObjectToDesired(value, "resourcelocation");
                if (value != null && override == null) {
                    EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid setTextureLocation value for entity " + entity.getType() + ": " + value);
                }
            } else if (builder.setRenderType != null) {
                Object value = builder.setRenderType.apply(context);
                override = EntityJSHelperClass.convertToRenderType(value, null);
                if (value != null && override == null) {
                    EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid setRenderType value for entity " + entity.getType() + ": " + value);
                }
            }
            if (override != null) {
                entityJs$renderOverrides.put(state, override);
            }
        } catch (Throwable throwable) {
            EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Error applying modifyEntity render override for " + entity.getType() + ".", throwable);
        }
    }

    @ModifyVariable(method = "submit", at = @At("HEAD"), argsOnly = true)
    private SubmitNodeCollector entityjs$wrapCollector(SubmitNodeCollector collector, EntityRenderState state) {
        Object override = entityJs$renderOverrides.remove(state);
        return override == null ? collector : entityjs$proxyCollector(collector, override);
    }

    @Unique
    private SubmitNodeCollector entityjs$proxyCollector(SubmitNodeCollector collector, Object override) {
        return (SubmitNodeCollector) Proxy.newProxyInstance(
                SubmitNodeCollector.class.getClassLoader(),
                new Class<?>[]{SubmitNodeCollector.class},
                (proxy, method, args) -> {
                    Object[] replaced = entityjs$replaceRenderArguments(args, override);
                    try {
                        Object result = method.invoke(collector, replaced);
                        if (result instanceof OrderedSubmitNodeCollector ordered) {
                            return entityjs$proxyOrderedCollector(ordered, override);
                        }
                        return result;
                    } catch (InvocationTargetException exception) {
                        throw exception.getCause();
                    }
                });
    }

    @Unique
    private OrderedSubmitNodeCollector entityjs$proxyOrderedCollector(OrderedSubmitNodeCollector collector, Object override) {
        return (OrderedSubmitNodeCollector) Proxy.newProxyInstance(
                OrderedSubmitNodeCollector.class.getClassLoader(),
                new Class<?>[]{OrderedSubmitNodeCollector.class},
                (proxy, method, args) -> {
                    try {
                        return method.invoke(collector, entityjs$replaceRenderArguments(args, override));
                    } catch (InvocationTargetException exception) {
                        throw exception.getCause();
                    }
                });
    }

    @Unique
    private Object[] entityjs$replaceRenderArguments(Object[] args, Object override) {
        if (args == null) return null;
        Object[] replaced = args.clone();
        for (int i = 0; i < replaced.length; i++) {
            if (override instanceof Identifier texture && replaced[i] instanceof Identifier) {
                replaced[i] = texture;
            } else if (replaced[i] instanceof RenderType) {
                replaced[i] = override instanceof RenderType type ? type : RenderTypes.entityCutout((Identifier) override);
            }
        }
        return replaced;
    }

    @Unique
    private Object entityJs$builder(EntityType<?> entityType, Entity entity) {
        if (entityJs$builders == null) {
            entityJs$builders = new IdentityHashMap<>();
        }
        return entityJs$builders.computeIfAbsent(entityType, key -> getOrCreate(key, entity).getBuilder());
    }
}
