package net.liopyu.entityjs.client.nonliving;

import com.mojang.blaze3d.vertex.PoseStack;
import com.geckolib.constant.DataTickets;
import com.geckolib.renderer.base.RenderPassInfo;
import net.liopyu.entityjs.builders.misc.CustomEntityJSBuilder;
import net.liopyu.entityjs.client.nonliving.model.CustomNonLivingGeoModelJS;
import net.liopyu.entityjs.client.renderstate.EntityJSGeoEntityRenderState;
import net.liopyu.entityjs.client.renderstate.EntityJSRenderStateData;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJSCustom;
import net.liopyu.entityjs.entities.nonliving.entityjs.WrappedNonLivingAnimatableEntity;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.liopyu.entityjs.util.overrides.ICallbackWrapperCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import com.geckolib.renderer.GeoEntityRenderer;

import javax.annotation.Nullable;

public class CustomKubeJSNonLivingEntityRenderer<T extends Entity & IAnimatableJSCustom> extends GeoEntityRenderer<T, EntityJSGeoEntityRenderState> {
    private final CustomEntityJSBuilder builder;

    public CustomKubeJSNonLivingEntityRenderer(EntityRendererProvider.Context renderManager, CustomEntityJSBuilder builder) {
        super(renderManager, new CustomNonLivingGeoModelJS<>(builder));
        this.builder = builder;
        this.scaleHeight = builder.scaleHeight;
        this.scaleWidth = builder.scaleWidth;
    }

    public String entityName() {
        return builder.get().toString();
    }

    @Override
    public EntityJSGeoEntityRenderState createRenderState(T animatable, Void relatedObject) {
        return new EntityJSGeoEntityRenderState();
    }

    @Override
    public void captureDefaultRenderState(T animatable, Void relatedObject, EntityJSGeoEntityRenderState renderState, float partialTick) {
        T wrappedAnimatable = ensureIAnimatableJS(animatable);
        super.captureDefaultRenderState(wrappedAnimatable, relatedObject, renderState, partialTick);
        long instanceId = getInstanceId(wrappedAnimatable, relatedObject);
        renderState.addGeckolibData(DataTickets.ANIMATABLE_INSTANCE_ID, instanceId);
        renderState.addGeckolibData(DataTickets.ANIMATABLE_MANAGER, wrappedAnimatable.getAnimatableInstanceCache().getManagerForId(instanceId));
    }

    @Override
    public void addRenderData(T animatable, Void relatedObject, EntityJSGeoEntityRenderState renderState, float partialTick) {
        super.addRenderData(ensureIAnimatableJS(animatable), relatedObject, renderState, partialTick);
        renderState.addGeckolibData(EntityJSRenderStateData.ENTITY, animatable);
    }

    private T getRenderedEntity(EntityJSGeoEntityRenderState renderState) {
        return (T) renderState.getGeckolibData(EntityJSRenderStateData.ENTITY);
    }

    @Override
    public Identifier getTextureLocation(EntityJSGeoEntityRenderState renderState) {
        return (Identifier) builder.textureResource.apply(unwrap(getRenderedEntity(renderState)));
    }

    @Override
    public RenderType getRenderType(EntityJSGeoEntityRenderState renderState, Identifier texture) {
        T animatable = getRenderedEntity(renderState);
        try {
            if (builder.renderTypeFunction != null) {
                return EntityJSHelperClass.convertToRenderType(builder.renderTypeFunction.apply(unwrap(animatable)), defaultRenderType(texture));
            }
        } catch (Exception e) {
            EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Error in " + entityName() + "builder for field: renderTypeFunction.", e);
        }
        return defaultRenderType(texture);
    }

    private RenderType defaultRenderType(Identifier texture) {
        return switch (builder.renderType) {
            case SOLID -> RenderTypes.entitySolid(texture);
            case CUTOUT -> RenderTypes.entityCutout(texture);
            case TRANSLUCENT -> RenderTypes.entityTranslucent(texture);
        };
    }

    @Override
    public void submit(EntityJSGeoEntityRenderState renderState, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState cameraRenderState) {
        T renderEntity = ensureIAnimatableJS(getRenderedEntity(renderState));
        Entity originalEntity = unwrap(renderEntity);
        if (builder.render != null) {
            float entityYaw = renderState.getOrDefaultGeckolibData(DataTickets.ENTITY_YAW, 0.0F);
            final ContextUtils.NLRenderContext<Entity> context = new ContextUtils.NLRenderContext<>(originalEntity, entityYaw, renderState.getPartialTick(), poseStack, renderState, submitNodeCollector, cameraRenderState, renderState.getPackedLight());
            EntityJSHelperClass.consumerCallback(builder.render, context, "[EntityJS]: Error in " + originalEntity.getType() + "builder for field: render.");
        }
        super.submit(renderState, poseStack, submitNodeCollector, cameraRenderState);
    }

    private Entity unwrap(Entity entity) {
        if (entity instanceof WrappedNonLivingAnimatableEntity wrappedEntity) {
            return wrappedEntity.getOriginalEntity();
        }
        return entity;
    }

    private T ensureIAnimatableJS(Entity entity) {
        if (entity instanceof IAnimatableJSCustom animatableJS) {
            return (T) animatableJS;
        }
        if (entity instanceof ICallbackWrapperCache cache) {
            Object cached = cache.entityJs$getCachedCallbackWrapper(this);
            if (cached instanceof WrappedNonLivingAnimatableEntity wrapped) {
                return (T) wrapped.syncFromOriginal();
            }
            WrappedNonLivingAnimatableEntity wrapped = new WrappedNonLivingAnimatableEntity(entity, builder);
            cache.entityJs$putCachedCallbackWrapper(this, wrapped);
            return (T) wrapped.syncFromOriginal();
        }
        return (T) new WrappedNonLivingAnimatableEntity(entity, builder).syncFromOriginal();
    }
}