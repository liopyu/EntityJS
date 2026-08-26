package net.liopyu.entityjs.client.nonliving;

import net.minecraft.client.renderer.rendertype.RenderTypes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.geckolib.constant.DataTickets;
import com.geckolib.renderer.base.RenderPassInfo;
import net.liopyu.entityjs.builders.nonliving.BaseEntityBuilder;
import net.liopyu.entityjs.builders.nonliving.entityjs.ProjectileAnimatableJSBuilder;
import net.liopyu.entityjs.client.nonliving.model.NLGeoLayerJS;
import net.liopyu.entityjs.client.nonliving.model.NLGeoLayerJSBuilder;
import net.liopyu.entityjs.client.nonliving.model.NLGlowingGeoLayerJS;
import net.liopyu.entityjs.client.nonliving.model.NonLivingEntityModel;
import net.liopyu.entityjs.client.renderstate.EntityJSGeoEntityRenderState;
import net.liopyu.entityjs.client.renderstate.EntityJSRenderStateData;
import net.liopyu.entityjs.entities.nonliving.entityjs.IAnimatableJSNL;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;

import javax.annotation.Nullable;


public class KubeJSNLEntityRenderer<T extends Entity & IAnimatableJSNL> extends GeoEntityRenderer<T, EntityJSGeoEntityRenderState> {

    private final BaseEntityBuilder<T> builder;

    public KubeJSNLEntityRenderer(EntityRendererProvider.Context renderManager, BaseEntityBuilder<T> builder) {
        super(renderManager, new NonLivingEntityModel<>(builder));
        this.builder = builder;
        this.scaleHeight = getScaleHeight();
        this.scaleWidth = getScaleWidth();
        for (NLGeoLayerJSBuilder<T> geoBuilder : builder.layerList) {
            NLGeoLayerJS<T> layerPart = geoBuilder.build(this, builder);
            withRenderLayer(layerPart);
        }
        for (NLGeoLayerJSBuilder<T> geoBuilder : builder.glowingLayerList) {
            NLGlowingGeoLayerJS<T> layerPart = geoBuilder.buildGlowing(this, builder);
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
    public EntityJSGeoEntityRenderState createRenderState(T animatable, Void relatedObject) {
        return new EntityJSGeoEntityRenderState();
    }

    @Override
    public void captureDefaultRenderState(T animatable, Void relatedObject, EntityJSGeoEntityRenderState renderState, float partialTick) {
        super.captureDefaultRenderState(animatable, relatedObject, renderState, partialTick);
        long instanceId = getInstanceId(animatable, relatedObject);
        renderState.addGeckolibData(DataTickets.ANIMATABLE_INSTANCE_ID, instanceId);
        renderState.addGeckolibData(DataTickets.ANIMATABLE_MANAGER, animatable.getAnimatableInstanceCache().getManagerForId(instanceId));
    }

    @Override
    public void addRenderData(T animatable, Void relatedObject, EntityJSGeoEntityRenderState renderState, float partialTick) {
        super.addRenderData(animatable, relatedObject, renderState, partialTick);
        renderState.addGeckolibData(EntityJSRenderStateData.ENTITY, animatable);
    }

    private T getRenderedEntity(EntityJSGeoEntityRenderState renderState) {
        return (T) renderState.getGeckolibData(EntityJSRenderStateData.ENTITY);
    }

    @Override
    public void scaleModelForRender(RenderPassInfo<EntityJSGeoEntityRenderState> renderPass, float widthScale, float heightScale) {
        T animatable = getRenderedEntity(renderPass.renderState());

        if (builder.scaleModelForRender != null && animatable != null) {
            final ContextUtils.ScaleModelRenderContextNL<T> context = new ContextUtils.ScaleModelRenderContextNL<>(widthScale, heightScale, renderPass.poseStack(), animatable, renderPass.model(), false, renderPass.renderState().getPartialTick(), renderPass.packedLight(), renderPass.packedOverlay());
            EntityJSHelperClass.consumerCallback(builder.scaleModelForRender, context, "[EntityJS]: Error in " + entityName() + "builder for field: scaleModelForRender.");
        }
        super.scaleModelForRender(renderPass, widthScale, heightScale);
    }

    @Override
    public Identifier getTextureLocation(EntityJSGeoEntityRenderState renderState) {
        return (Identifier) builder.textureResource.apply(getRenderedEntity(renderState));
    }

    @Override
    public RenderType getRenderType(EntityJSGeoEntityRenderState renderState, Identifier texture) {
        T animatable = getRenderedEntity(renderState);
        RenderType defaultRenderType = switch (builder.renderType) {
            case SOLID -> RenderTypes.entitySolid(texture);
            case CUTOUT -> RenderTypes.entityCutout(texture);
            case TRANSLUCENT -> RenderTypes.entityTranslucent(texture);
        };
        if (builder.renderTypeFunction != null) {
            try {
                if (animatable != null) {
                    return EntityJSHelperClass.convertToRenderType(builder.renderTypeFunction.apply(animatable), defaultRenderType);
                }
            } catch (RuntimeException e) {
                EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Error in renderTypeFunction.", e);
            }
        }
        return defaultRenderType;
    }

    @Override
    public void submit(EntityJSGeoEntityRenderState renderState, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState cameraRenderState) {
        T animatable = getRenderedEntity(renderState);
        if (builder.facesTrajectory && animatable != null) {
            Vec3 velocity = animatable.getDeltaMovement();
            double velX = velocity.x();
            double velY = velocity.y();
            double velZ = velocity.z();
            float yaw = (float) (Math.atan2(velZ, velX) * (180 / Math.PI) - 90);
            float pitch = (float) (Math.atan2(velY, Math.sqrt(velX * velX + velZ * velZ)) * (180 / Math.PI));
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
        }
        if (builder.render != null && animatable != null) {
            float entityYaw = renderState.getOrDefaultGeckolibData(DataTickets.ENTITY_YAW, 0.0F);
            final ContextUtils.NLRenderContext<T> context = new ContextUtils.NLRenderContext<>(animatable, entityYaw, renderState.getPartialTick(), poseStack, renderState, submitNodeCollector, cameraRenderState, renderState.getPackedLight());
            EntityJSHelperClass.consumerCallback(builder.render, context, "[EntityJS]: Error in " + entityName() + "builder for field: render.");
        }
        super.submit(renderState, poseStack, submitNodeCollector, cameraRenderState);
    }
}

