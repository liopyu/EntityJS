package net.liopyu.entityjs.mixin;

import net.liopyu.entityjs.builders.modification.ModifyEntityBuilder;
import net.liopyu.entityjs.events.EntityModificationEventJS;
import net.liopyu.entityjs.util.EntityJSUtils;
import net.liopyu.entityjs.util.overrides.EntityJSRenderOverrides;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRendererMixin {
    @Inject(method = "extractEntity", at = @At("RETURN"))
    private <E extends Entity> void entityjs$captureEntity(E entity, float partialTicks, CallbackInfoReturnable<EntityRenderState> cir) {
        if (cir.getReturnValue() != null) EntityJSRenderOverrides.capture(cir.getReturnValue(), entity);
    }

    @ModifyVariable(method = "submit", at = @At("HEAD"), argsOnly = true)
    private SubmitNodeCollector entityjs$wrapCollector(SubmitNodeCollector collector, EntityRenderState state) {
        Entity entity = EntityJSRenderOverrides.entity(state);
        if (entity == null || EntityJSUtils.handlesOwnEntityJsCallbacks(entity)) return collector;
        EntityRenderer<?, ?> renderer = ((EntityRenderDispatcher) (Object) this).getRenderer(state);
        if (renderer instanceof LivingEntityRenderer<?, ?, ?>) return collector;
        Object candidate = EntityModificationEventJS.getOrCreate(entity.getType(), entity).getBuilder();
        if (!(candidate instanceof ModifyEntityBuilder builder)
                || (builder.setTextureLocation == null && builder.setRenderType == null)) return collector;
        return (SubmitNodeCollector) entityjs$proxyCollector(collector, SubmitNodeCollector.class, entity, renderer, state, builder, new boolean[]{false});
    }

    @Unique
    private Object entityjs$proxyCollector(Object collector, Class<?> surface, Entity entity, EntityRenderer<?, ?> renderer,
                                          EntityRenderState state, ModifyEntityBuilder builder, boolean[] bodySubmitted) {
        return Proxy.newProxyInstance(surface.getClassLoader(), new Class<?>[]{surface}, (proxy, method, args) -> {
            if (method.isDefault() && method.getName().startsWith("submitModel")) {
                return InvocationHandler.invokeDefault(proxy, method, args);
            }
            Object[] submitted = args;
            if (!bodySubmitted[0] && (method.getName().startsWith("submitModel") || method.getName().equals("submitCustomGeometry")) && args != null) {
                for (int i = 0; i < args.length; i++) {
                    if (!(args[i] instanceof RenderType vanilla)) continue;
                    bodySubmitted[0] = true;
                    EntityModel<?> model = args[0] instanceof EntityModel<?> entityModel ? entityModel : null;
                    RenderType override = EntityJSRenderOverrides.apply(entity, renderer, model, state, builder,
                            EntityJSRenderOverrides.texture(vanilla), vanilla);
                    if (override != vanilla) {
                        submitted = args.clone();
                        submitted[i] = override;
                    }
                    break;
                }
            }
            try {
                Object result = method.invoke(collector, submitted);
                return result instanceof OrderedSubmitNodeCollector ordered
                        ? entityjs$proxyCollector(ordered, OrderedSubmitNodeCollector.class, entity, renderer, state, builder, bodySubmitted)
                        : result;
            } catch (InvocationTargetException failure) {
                throw failure.getCause();
            }
        });
    }
}