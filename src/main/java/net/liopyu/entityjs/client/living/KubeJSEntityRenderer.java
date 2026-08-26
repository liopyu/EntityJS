package net.liopyu.entityjs.client.living;

import net.minecraft.client.renderer.rendertype.RenderTypes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.geckolib.constant.DataTickets;
import com.geckolib.renderer.base.RenderPassInfo;
import net.liopyu.entityjs.builders.living.BaseLivingEntityBuilder;
import net.liopyu.entityjs.client.living.model.*;
import net.liopyu.entityjs.client.renderstate.EntityJSLivingEntityRenderState;
import net.liopyu.entityjs.client.renderstate.EntityJSRenderStateData;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJS;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.minecraft.ChatFormatting;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.geckolib.animatable.GeoItem;
import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.renderer.GeoEntityRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import com.geckolib.renderer.layer.builtin.BlockAndItemGeoLayer;
import com.geckolib.renderer.layer.builtin.ItemArmorGeoLayer;
import com.geckolib.util.RenderUtil;

import javax.annotation.Nullable;

/**
 * The default implementation of GeckoLib's {@link GeoEntityRenderer} which delegates to the entity
 * type builder and {@link EntityModelJS} where it makes sense
 */
public class KubeJSEntityRenderer<T extends LivingEntity & IAnimatableJS> extends GeoEntityRenderer<T, EntityJSLivingEntityRenderState> {

    private final BaseLivingEntityBuilder<T> builder;

    public KubeJSEntityRenderer(EntityRendererProvider.Context renderManager, BaseLivingEntityBuilder<T> builder) {
        super(renderManager, new EntityModelJS<>(builder));
        this.builder = builder;
        this.scaleHeight = getScaleHeight();
        this.scaleWidth = getScaleWidth();
        for (GeoLayerJSBuilder<T> geoBuilder : builder.layerList) {
            GeoLayerJS<T> layerPart = geoBuilder.build(this, builder);
            withRenderLayer(layerPart);
        }
        for (GeoLayerJSBuilder<T> geoBuilder : builder.glowingLayerList) {
            GlowingGeoLayerJS<T> layerPart = geoBuilder.buildGlowing(this, builder);
            withRenderLayer(layerPart);
        }
        if (builder.itemArmorJSBuilder != null) {
            var armorBuilder = new ItemArmorJSBuilder<T>(null);
            builder.itemArmorJSBuilder.accept(armorBuilder);
            withRenderLayer(new EntityJSItemArmorGeoLayer<>(this, renderManager, armorBuilder, entityName()));
        }
        if (builder.addRenderItemLayer != null && builder.itemModelJSBuilder != null) {
            withRenderLayer(new EntityJSBlockAndItemGeoLayer<>(renderManager, this, builder));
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
        super.captureDefaultRenderState(animatable, relatedObject, renderState, partialTick);
        long instanceId = getInstanceId(animatable, relatedObject);
        renderState.addGeckolibData(DataTickets.ANIMATABLE_INSTANCE_ID, instanceId);
        renderState.addGeckolibData(DataTickets.ANIMATABLE_MANAGER, animatable.getAnimatableInstanceCache().getManagerForId(instanceId));
    }

    @Override
    public void addRenderData(T animatable, Void relatedObject, EntityJSLivingEntityRenderState renderState, float partialTick) {
        super.addRenderData(animatable, relatedObject, renderState, partialTick);
        renderState.addGeckolibData(EntityJSRenderStateData.ENTITY, animatable);
    }

    @Nullable
    private T getRenderedEntity(EntityJSLivingEntityRenderState renderState) {
        return (T) renderState.getGeckolibData(EntityJSRenderStateData.ENTITY);
    }

    @Override
    public void scaleModelForRender(RenderPassInfo<EntityJSLivingEntityRenderState> renderPass, float widthScale, float heightScale) {
        T animatable = getRenderedEntity(renderPass.renderState());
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
                return EntityJSHelperClass.convertToRenderType(builder.renderTypeFunction.apply(animatable), defaultRenderType);
            }
        } catch (Exception e) {
            EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Error in " + entityName() + "builder for field: renderTypeFunction.", e);
        }
        return defaultRenderType;
    }

    @Override
    public void postRenderPass(RenderPassInfo<EntityJSLivingEntityRenderState> renderPass, SubmitNodeCollector submitNodeCollector) {
        T animatable = getRenderedEntity(renderPass.renderState());
        if (builder.renderFinal != null && animatable != null) {
            final ContextUtils.FinalRenderContext<T> context = new ContextUtils.FinalRenderContext<>(this, renderPass.poseStack(), animatable, renderPass.model(), renderPass.renderState(), submitNodeCollector, renderPass.cameraState(), renderPass.renderState().getPartialTick(), renderPass.packedLight(), renderPass.packedOverlay(), renderPass.renderColor());
            EntityJSHelperClass.consumerCallback(builder.renderFinal, context, "[EntityJS]: Error in " + entityName() + "builder for field: renderFinal.");
        }
        super.postRenderPass(renderPass, submitNodeCollector);
    }

    @Override
    public void submit(EntityJSLivingEntityRenderState renderState, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState cameraRenderState) {
        T animatable = getRenderedEntity(renderState);
        if (builder.render != null && animatable != null) {
            float entityYaw = renderState.getOrDefaultGeckolibData(DataTickets.ENTITY_YAW, 0.0F);
            final ContextUtils.RenderContext<T> context = new ContextUtils.RenderContext<>(this, animatable, entityYaw, renderState.getPartialTick(), poseStack, renderState, submitNodeCollector, cameraRenderState, renderState.getPackedLight());
            EntityJSHelperClass.consumerCallback(builder.render, context, "[EntityJS]: Error in " + entityName() + "builder for field: render.");
        }
        super.submit(renderState, poseStack, submitNodeCollector, cameraRenderState);
    }

    @Override
    protected void applyRotations(RenderPassInfo<EntityJSLivingEntityRenderState> renderPass, PoseStack poseStack, float nativeScale) {
        super.applyRotations(renderPass, poseStack, nativeScale);
        T animatable = getRenderedEntity(renderPass.renderState());
        if (builder.applyRotations != null) {
            float rotationYaw = renderPass.renderState().getOrDefaultGeckolibData(DataTickets.ENTITY_YAW, 0.0F);
            ContextUtils.ApplyRotationsContext<T> context = new ContextUtils.ApplyRotationsContext<>(this, animatable, poseStack, renderPass.renderState().ageInTicks, rotationYaw, renderPass.renderState().getPartialTick());
            EntityJSHelperClass.consumerCallback(builder.applyRotations, context, "[EntityJS]: Error in " + entityName() + " builder for field: applyRotations.");
        }
    }

}

