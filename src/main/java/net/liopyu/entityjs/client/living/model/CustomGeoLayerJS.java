package net.liopyu.entityjs.client.living.model;

import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.TextureLayerGeoLayer;
import net.liopyu.entityjs.builders.misc.CustomEntityJSBuilder;
import net.liopyu.entityjs.client.living.CustomKubeJSEntityRenderer;
import net.liopyu.entityjs.client.renderstate.EntityJSLivingEntityRenderState;
import net.liopyu.entityjs.client.renderstate.EntityJSRenderStateData;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJSCustom;
import net.liopyu.entityjs.entities.living.entityjs.WrappedAnimatableEntity;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.liopyu.entityjs.util.implementation.ILivingEntityJS;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;

public class CustomGeoLayerJS<T extends LivingEntity & IAnimatableJSCustom> extends TextureLayerGeoLayer<T, Void, EntityJSLivingEntityRenderState> {
    public final CustomGeoLayerJSBuilder<T> geoBuilder;
    public final CustomKubeJSEntityRenderer<T> renderer;
    public final CustomEntityJSBuilder builder;

    public CustomGeoLayerJS(CustomKubeJSEntityRenderer<T> entityRendererIn, CustomGeoLayerJSBuilder<T> geoBuilder, CustomEntityJSBuilder builder) {
        super(entityRendererIn, null);
        this.geoBuilder = geoBuilder;
        this.renderer = entityRendererIn;
        this.builder = builder;
    }

    public String entityName() {
        return builder.get().toString();
    }

    private T getEntity(EntityJSLivingEntityRenderState renderState) {
        LivingEntity entity = (LivingEntity) renderState.getGeckolibData(EntityJSRenderStateData.ENTITY);
        return entity == null ? null : ensureIAnimatableJS(entity);
    }

    @Override
    protected Identifier getTextureResource(EntityJSLivingEntityRenderState renderState) {
        T animatable = getEntity(renderState);
        if (geoBuilder.textureResource != null && animatable != null) {
            Object obj = geoBuilder.textureResource.apply(animatable);
            if (obj instanceof Identifier r) return r;
            EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for textureResource in newGeoLayer builder. Value: " + obj + ". Must be a Identifier. Defaulting to " + super.getTextureResource(renderState));
        }
        return super.getTextureResource(renderState);
    }

    @Override
    protected RenderType getRenderType(EntityJSLivingEntityRenderState renderState) {
        return RenderTypes.entityCutout(getTextureResource(renderState));
    }

    @Override
    public void preRender(RenderPassInfo<EntityJSLivingEntityRenderState> renderPass, SubmitNodeCollector submitNodeCollector) {
        T animatable = getEntity(renderPass.renderState());
        if (geoBuilder.preRender != null && animatable != null) {
            RenderType renderType = getRenderType(renderPass.renderState());
            final ContextUtils.PreRenderContext<T> context = new ContextUtils.PreRenderContext<>(renderPass.poseStack(), animatable, renderPass.model(), renderType, renderPass.renderState(), submitNodeCollector, renderPass.cameraState(), renderPass.renderState().getPartialTick(), renderPass.packedLight(), renderPass.packedOverlay());
            EntityJSHelperClass.consumerCallback(geoBuilder.preRender, context, "[EntityJS]: Error in " + entityName() + "builder for field: preRender");
        }
        super.preRender(renderPass, submitNodeCollector);
    }

    @Override
    public void submitRenderTask(RenderPassInfo<EntityJSLivingEntityRenderState> renderPass, SubmitNodeCollector submitNodeCollector) {
        T animatable = getEntity(renderPass.renderState());
        if (geoBuilder.render != null && animatable != null) {
            RenderType renderType = getRenderType(renderPass.renderState());
            final ContextUtils.PreRenderContext<T> context = new ContextUtils.PreRenderContext<>(renderPass.poseStack(), animatable, renderPass.model(), renderType, renderPass.renderState(), submitNodeCollector, renderPass.cameraState(), renderPass.renderState().getPartialTick(), renderPass.packedLight(), renderPass.packedOverlay());
            EntityJSHelperClass.consumerCallback(geoBuilder.render, context, "[EntityJS]: Error in " + entityName() + "builder for field: render");
        }
        super.submitRenderTask(renderPass, submitNodeCollector);
    }

    private T ensureIAnimatableJS(LivingEntity entity) {
        if (entity instanceof IAnimatableJSCustom animatableJS) {
            return (T) animatableJS;
        } else if (entity instanceof ILivingEntityJS iLivingEntityJS) {
            return (T) iLivingEntityJS.entityJs$getAnimatableEntity();
        }

        return (T) new WrappedAnimatableEntity(entity, builder);
    }
}
