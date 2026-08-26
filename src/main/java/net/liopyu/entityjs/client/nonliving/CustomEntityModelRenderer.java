package net.liopyu.entityjs.client.nonliving;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.liopyu.entityjs.builders.misc.CustomEntityBuilder;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;

public class CustomEntityModelRenderer<T extends Entity> extends EntityRenderer<T, EntityRenderState> {
    private final CustomEntityBuilder builder;
    private final EntityModel model;
    private final Class<? extends EntityRenderState> renderStateClass;
    private final Map<EntityRenderState, RenderData> renderData = new WeakHashMap<>();

    public CustomEntityModelRenderer(EntityRendererProvider.Context context, CustomEntityBuilder builder) {
        super(context);
        this.builder = builder;
        this.model = (EntityModel<?>) builder.createEntityModel(context);
        this.renderStateClass = findRenderStateClass(model);
    }

    @Override
    public EntityRenderState createRenderState() {
        try {
            return renderStateClass.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("[EntityJS]: Unable to create render state " + renderStateClass.getName()
                    + " for custom entity " + builder.id + ".", exception);
        }
    }

    @Override
    public void extractRenderState(T entity, EntityRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        renderData.put(state, new RenderData(entity, entity.getYRot(partialTick)));
    }

    public Identifier getTextureLocation(EntityRenderState state) {
        return (Identifier) builder.textureResource.apply(data(state).entity());
    }

    @Override
    public void submit(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState cameraRenderState) {
        RenderData data = data(state);
        Entity renderEntity = data.entity();
        Identifier texture = getTextureLocation(state);
        RenderType renderType = getRenderType(renderEntity, texture);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - data.entityYaw()));
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);

        model.setupAnim(state);
        submitNodeCollector.submitModel(model, state, poseStack, renderType, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);

        if (builder.render != null) {
            final ContextUtils.NLRenderContext<Entity> context = new ContextUtils.NLRenderContext<>(renderEntity, data.entityYaw(), state.partialTick, poseStack, state, submitNodeCollector, cameraRenderState, state.lightCoords);
            EntityJSHelperClass.consumerCallback(builder.render, context, "[EntityJS]: Error in " + renderEntity.getType() + " builder for field: render.");
        }

        poseStack.popPose();
        super.submit(state, poseStack, submitNodeCollector, cameraRenderState);
    }

    private RenderType getRenderType(Entity entity, Identifier texture) {
        RenderType fallback = switch (builder.renderType) {
            case SOLID -> RenderTypes.entitySolid(texture);
            case CUTOUT -> RenderTypes.entityCutout(texture);
            case TRANSLUCENT -> RenderTypes.entityTranslucent(texture);
        };
        try {
            if (builder.renderTypeFunction != null) {
                return EntityJSHelperClass.convertToRenderType(builder.renderTypeFunction.apply(entity), fallback);
            }
        } catch (Exception e) {
            EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Error in custom EntityModel renderTypeFunction.", e);
        }
        return fallback;
    }

    private static Class<? extends EntityRenderState> findRenderStateClass(EntityModel<?> model) {
        for (Class<?> type = model.getClass(); type != null; type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                if (!method.isBridge() && method.getName().equals("setupAnim") && method.getParameterCount() == 1
                        && EntityRenderState.class.isAssignableFrom(method.getParameterTypes()[0])) {
                    return method.getParameterTypes()[0].asSubclass(EntityRenderState.class);
                }
            }
        }
        return EntityRenderState.class;
    }

    private RenderData data(EntityRenderState state) {
        RenderData data = renderData.get(state);
        if (data == null) {
            throw new IllegalStateException("[EntityJS]: Missing render data for custom entity " + builder.id + ".");
        }
        return data;
    }

    private record RenderData(Entity entity, float entityYaw) {
    }
}
