package net.liopyu.entityjs.client.living;

import net.minecraft.client.renderer.rendertype.RenderTypes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.geckolib.constant.DataTickets;
import com.geckolib.renderer.base.RenderPassInfo;
import net.liopyu.entityjs.builders.misc.CustomEntityJSBuilder;
import net.liopyu.entityjs.client.living.model.*;
import net.liopyu.entityjs.client.renderstate.EntityJSLivingEntityRenderState;
import net.liopyu.entityjs.client.renderstate.EntityJSRenderStateData;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJS;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJSCustom;
import net.liopyu.entityjs.entities.living.entityjs.WrappedAnimatableEntity;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.liopyu.entityjs.util.implementation.ILivingEntityJS;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import com.geckolib.util.RenderUtil;

import javax.annotation.Nullable;

/**
 * The default implementation of GeckoLib's {@link GeoEntityRenderer} which delegates to the entity
 * type builder and {@link EntityModelJS} where it makes sense
 */
public class CustomKubeJSEntityRenderer<T extends LivingEntity & IAnimatableJSCustom> extends GeoEntityRenderer<T, EntityJSLivingEntityRenderState> {

    private final CustomEntityJSBuilder builder;

    public CustomKubeJSEntityRenderer(EntityRendererProvider.Context renderManager, CustomEntityJSBuilder builder) {
        super(renderManager, new CustomEntityModelJS<>(builder));
        this.builder = builder;
        this.scaleHeight = getScaleHeight();
        this.scaleWidth = getScaleWidth();
        for (CustomGeoLayerJSBuilder geoBuilder : builder.layerList) {
            CustomGeoLayerJS layerPart = geoBuilder.build(this, builder);
            withRenderLayer(layerPart);
        }
        for (CustomGeoLayerJSBuilder geoBuilder : builder.glowingLayerList) {
            CustomGlowingGeoLayerJS layerPart = geoBuilder.buildGlowing(this, builder);
            withRenderLayer(layerPart);
        }
    }

    public String entityName() {
        return builder.get().toString();
    }

    public float getScaleHeight() {
        return builder.scaleHeight;
    }

    public float getScaleWidth() {
        return builder.scaleWidth;
    }

    @Override
    public EntityJSLivingEntityRenderState createRenderState(T animatable, Void relatedObject) {
        return new EntityJSLivingEntityRenderState();
    }

    @Override
    public void captureDefaultRenderState(T animatable, Void relatedObject, EntityJSLivingEntityRenderState renderState, float partialTick) {
        T wrappedAnimatable = ensureIAnimatableJS(animatable);
        super.captureDefaultRenderState(wrappedAnimatable, relatedObject, renderState, partialTick);
        long instanceId = getInstanceId(wrappedAnimatable, relatedObject);
        renderState.addGeckolibData(DataTickets.ANIMATABLE_INSTANCE_ID, instanceId);
        renderState.addGeckolibData(DataTickets.ANIMATABLE_MANAGER, wrappedAnimatable.getAnimatableInstanceCache().getManagerForId(instanceId));
    }

    @Override
    public void addRenderData(T animatable, Void relatedObject, EntityJSLivingEntityRenderState renderState, float partialTick) {
        super.addRenderData(ensureIAnimatableJS(animatable), relatedObject, renderState, partialTick);
        renderState.addGeckolibData(EntityJSRenderStateData.ENTITY, animatable);
    }

    private T getRenderedEntity(EntityJSLivingEntityRenderState renderState) {
        return (T) renderState.getGeckolibData(EntityJSRenderStateData.ENTITY);
    }

    @Override
    public void scaleModelForRender(RenderPassInfo<EntityJSLivingEntityRenderState> renderPass, float widthScale, float heightScale) {
        LivingEntity animatable = getRenderedEntity(renderPass.renderState());
        if (animatable instanceof WrappedAnimatableEntity wrappedAnimatableEntity) {
            animatable = wrappedAnimatableEntity.getOriginalEntity();
        }
        if (builder.scaleModelForRender != null && animatable != null) {
            final ContextUtils.ScaleModelRenderContext context = new ContextUtils.ScaleModelRenderContext(this, widthScale, heightScale, renderPass.poseStack(), animatable, renderPass.model(), false, renderPass.renderState().getPartialTick(), renderPass.packedLight(), renderPass.packedOverlay());
            EntityJSHelperClass.consumerCallback(builder.scaleModelForRender, context, "[EntityJS]: Error in " + entityName() + "builder for field: scaleModelForRender.");
        }
        super.scaleModelForRender(renderPass, widthScale, heightScale);
    }

    @Override
    public Identifier getTextureLocation(EntityJSLivingEntityRenderState renderState) {
        return (Identifier) builder.textureResource.apply(getRenderedEntity(renderState));
    }

    @Override
    public RenderType getRenderType(EntityJSLivingEntityRenderState renderState, Identifier texture) {
        T animatable = getRenderedEntity(renderState);
        RenderType defaultRenderType = switch (builder.renderType) {
            case SOLID -> RenderTypes.entitySolid(texture);
            case CUTOUT -> RenderTypes.entityCutout(texture);
            case TRANSLUCENT -> RenderTypes.entityTranslucent(texture);
        };
        try {
            if (builder.renderTypeFunction != null && animatable != null) {
                return EntityJSHelperClass.convertToRenderType(builder.renderTypeFunction.apply(ensureIAnimatableJS(animatable)), defaultRenderType);
            }
        } catch (Exception e) {
            EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Error in " + entityName() + "builder for field: renderTypeFunction.", e);
        }
        return defaultRenderType;
    }


    @Override
    public void submit(EntityJSLivingEntityRenderState renderState, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState cameraRenderState) {
        LivingEntity animatable = getRenderedEntity(renderState);
        if (animatable instanceof WrappedAnimatableEntity wrappedAnimatableEntity) {
            animatable = wrappedAnimatableEntity.getOriginalEntity();
        }
        if (builder.render != null && animatable != null) {
            float entityYaw = renderState.getOrDefaultGeckolibData(DataTickets.ENTITY_YAW, 0.0F);
            final ContextUtils.RenderContextCustom<T> context = new ContextUtils.RenderContextCustom<>(ensureIAnimatableJS(animatable), entityYaw, renderState.getPartialTick(), poseStack, renderState, submitNodeCollector, cameraRenderState, renderState.getPackedLight());
            EntityJSHelperClass.consumerCallback(builder.render, context, "[EntityJS]: Error in " + entityName() + "builder for field: render.");
        }
        super.submit(renderState, poseStack, submitNodeCollector, cameraRenderState);
    }

    @Override
    protected void applyRotations(RenderPassInfo<EntityJSLivingEntityRenderState> renderPass, PoseStack poseStack, float nativeScale) {
        super.applyRotations(renderPass, poseStack, nativeScale);
    }

    /**
     * Ensures that the given entity is always an instance of IAnimatableJS.
     */
    private T ensureIAnimatableJS(LivingEntity entity) {
        if (entity instanceof IAnimatableJSCustom animatableJS) {
            return (T) animatableJS;
        } else if (entity instanceof ILivingEntityJS iLivingEntityJS) {
            return (T) iLivingEntityJS.entityJs$getAnimatableEntity();
        }

        return (T) new WrappedAnimatableEntity(entity, builder);
    }
}
