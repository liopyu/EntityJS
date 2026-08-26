package net.liopyu.entityjs.client.living.model;

import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.TextureLayerGeoLayer;
import net.liopyu.entityjs.builders.living.BaseLivingEntityBuilder;
import net.liopyu.entityjs.client.living.KubeJSEntityRenderer;
import net.liopyu.entityjs.client.renderstate.EntityJSLivingEntityRenderState;
import net.liopyu.entityjs.client.renderstate.EntityJSRenderStateData;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJS;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;

public class GeoLayerJS<T extends LivingEntity & IAnimatableJS> extends TextureLayerGeoLayer<T, Void, EntityJSLivingEntityRenderState> {
    public final GeoLayerJSBuilder<T> geoBuilder;
    public final KubeJSEntityRenderer<T> renderer;
    public final BaseLivingEntityBuilder<T> builder;

    public GeoLayerJS(KubeJSEntityRenderer<T> entityRendererIn, GeoLayerJSBuilder<T> geoBuilder, BaseLivingEntityBuilder<T> builder) {
        super(entityRendererIn, null);
        this.geoBuilder = geoBuilder;
        this.renderer = entityRendererIn;
        this.builder = builder;
    }

    public String entityName() {
        return builder.get().toString();
    }

    protected T getEntity(EntityJSLivingEntityRenderState renderState) {
        return (T) renderState.getGeckolibData(EntityJSRenderStateData.ENTITY);
    }

    @Override
    protected Identifier getTextureResource(EntityJSLivingEntityRenderState renderState) {
        T animatable = getEntity(renderState);
        Identifier fallback = renderer.getTextureLocation(renderState);
        if (geoBuilder.textureResource != null && animatable != null) {
            Object obj = geoBuilder.textureResource.apply(animatable);
            if (obj instanceof Identifier r) return r;
            EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid return value for textureResource in newGeoLayer builder. Value: " + obj + ". Must be a Identifier. Defaulting to " + fallback);
        }
        return fallback;
    }

    @Override
    protected RenderType getRenderType(EntityJSLivingEntityRenderState renderState) {
        T animatable = getEntity(renderState);
        try {
            if (geoBuilder.renderTypeFunction != null && animatable != null) {
                return geoBuilder.renderTypeFunction.apply(animatable);
            }
        } catch (Exception e) {
            EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Error in " + entityName() + "builder for field: renderType.", e);
        }
        if (geoBuilder.setRenderType != null) return geoBuilder.setRenderType;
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
}
