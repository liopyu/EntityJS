package net.liopyu.entityjs.client.nonliving;

import net.minecraft.client.renderer.rendertype.RenderTypes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.geckolib.constant.DataTickets;
import net.liopyu.entityjs.builders.nonliving.vanilla.BoatEntityBuilder;
import net.liopyu.entityjs.client.nonliving.model.BoatEntityModel;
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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import com.geckolib.renderer.GeoEntityRenderer;

import javax.annotation.Nullable;

public class KubeJSBoatRenderer<T extends Boat & IAnimatableJSNL> extends GeoEntityRenderer<T, EntityJSGeoEntityRenderState> {
    private final BoatEntityBuilder<T> builder;

    public KubeJSBoatRenderer(EntityRendererProvider.Context pContext, BoatEntityBuilder<?> builder) {
        super(pContext, new BoatEntityModel<>(builder));
        this.builder = (BoatEntityBuilder<T>) builder;
        this.shadowRadius = getShadowRadius();
    }

    private float getShadowRadius() {
        return builder.setShadowRadius;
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

    /*public void render(T pEntity, float pEntityYaw, float pPartialTicks, PoseStack pPoseStack, MultiBufferSource pBuffer, int pPackedLight) {
        pPoseStack.pushPose();
        pPoseStack.translate(0.0, 0.375, 0.0);
        pPoseStack.mulPose(Vector3f.YP.rotationDegrees(180.0F - pEntityYaw));
        pPoseStack.mulPose(Vector3f.YP.rotationDegrees(180.0F));
        float f = (float) pEntity.getHurtTime() - pPartialTicks;
        float f1 = pEntity.getDamage() - pPartialTicks;
        if (f1 < 0.0F) {
            f1 = 0.0F;
        }

        if (f > 0.0F) {
            pPoseStack.mulPose(Vector3f.XP.rotationDegrees(Mth.sin(f) * f * f1 / 10.0F * (float) pEntity.getHurtDir()));
        }

        float f2 = pEntity.getBubbleAngle(pPartialTicks);
        if (!Mth.equal(f2, 0.0F)) {
            pPoseStack.mulPose(new Quaternion(new Vector3f(1.0F, 0.0F, 1.0F), pEntity.getBubbleAngle(pPartialTicks), true));
        }

        super.render(pEntity, pEntityYaw, pPartialTicks, pPoseStack, pBuffer, pPackedLight);

        pPoseStack.popPose();
    }*/
    public void submit(EntityJSGeoEntityRenderState renderState, PoseStack pPoseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState cameraRenderState) {
        T pEntity = getRenderedEntity(renderState);
        if (pEntity == null) {
            super.submit(renderState, pPoseStack, submitNodeCollector, cameraRenderState);
            return;
        }
        float pPartialTicks = renderState.getPartialTick();
        float pEntityYaw = renderState.getOrDefaultGeckolibData(DataTickets.ENTITY_YAW, 0.0F);
        if (builder.render != null) {
            var context = new ContextUtils.NLRenderContext<>(pEntity, pEntityYaw, pPartialTicks, pPoseStack, renderState, submitNodeCollector, cameraRenderState, renderState.getPackedLight());
            EntityJSHelperClass.consumerCallback(builder.render, context, "[EntityJS]: Error in " + pEntity.getType() + "builder for field: render.");
        }
        pPoseStack.pushPose();
        pPoseStack.translate(0.0F, 0.375F, 0.0F);
        float entityYaw = Mth.lerp(pPartialTicks, pEntity.yRotO, pEntity.getYRot());
        pPoseStack.mulPose(Axis.YP.rotationDegrees(180.0F - entityYaw));
        pPoseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        float f = (float) pEntity.getHurtTime() - pPartialTicks;
        float f1 = pEntity.getDamage() - pPartialTicks;
        if (f1 < 0.0F) {
            f1 = 0.0F;
        }
        if (f > 0.0F) {
            pPoseStack.mulPose(Axis.XP.rotationDegrees(Mth.sin(f) * f * f1 / 10.0F * (float) pEntity.getHurtDir()));
        }
        float f2 = pEntity.getBubbleAngle(pPartialTicks);
        if (!Mth.equal(f2, 0.0F)) {
            pPoseStack.mulPose((new Quaternionf()).setAngleAxis(pEntity.getBubbleAngle(pPartialTicks) * 0.017453292F, 1.0F, 0.0F, 1.0F));
        }
        pPoseStack.popPose();
        super.submit(renderState, pPoseStack, submitNodeCollector, cameraRenderState);
    }
}
