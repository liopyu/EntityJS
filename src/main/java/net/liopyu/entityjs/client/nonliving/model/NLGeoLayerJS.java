package net.liopyu.entityjs.client.nonliving.model;

import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.TextureLayerGeoLayer;
import net.liopyu.entityjs.builders.nonliving.BaseEntityBuilder;
import net.liopyu.entityjs.client.nonliving.KubeJSNLEntityRenderer;
import net.liopyu.entityjs.client.renderstate.EntityJSGeoEntityRenderState;
import net.liopyu.entityjs.client.renderstate.EntityJSRenderStateData;
import net.liopyu.entityjs.entities.nonliving.entityjs.IAnimatableJSNL;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

public class NLGeoLayerJS<T extends Entity & IAnimatableJSNL> extends TextureLayerGeoLayer<T, Void, EntityJSGeoEntityRenderState> {
    public final NLGeoLayerJSBuilder<T> geoBuilder;
    public final KubeJSNLEntityRenderer<T> renderer;
    public final BaseEntityBuilder<T> builder;

    public NLGeoLayerJS(KubeJSNLEntityRenderer<T> entityRendererIn, NLGeoLayerJSBuilder<T> geoBuilder, BaseEntityBuilder<T> builder) {
        super(entityRendererIn, null);
        this.geoBuilder = geoBuilder;
        this.renderer = entityRendererIn;
        this.builder = builder;
    }

    public String entityName() {
        return builder.get().toString();
    }

    protected T getEntity(EntityJSGeoEntityRenderState renderState) {
        return (T) renderState.getGeckolibData(EntityJSRenderStateData.ENTITY);
    }

    @Override
    protected Identifier getTextureResource(EntityJSGeoEntityRenderState renderState) {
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
    protected RenderType getRenderType(EntityJSGeoEntityRenderState renderState) {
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
    public void preRender(RenderPassInfo<EntityJSGeoEntityRenderState> renderPass, SubmitNodeCollector submitNodeCollector) {
        T animatable = getEntity(renderPass.renderState());
        if (geoBuilder.preRender != null && animatable != null) {
            RenderType renderType = getRenderType(renderPass.renderState());
            final ContextUtils.PreRenderContext<T> context = new ContextUtils.PreRenderContext<>(renderPass.poseStack(), animatable, renderPass.model(), renderType, renderPass.renderState(), submitNodeCollector, renderPass.cameraState(), renderPass.renderState().getPartialTick(), renderPass.packedLight(), renderPass.packedOverlay());
            EntityJSHelperClass.consumerCallback(geoBuilder.preRender, context, "[EntityJS]: Error in " + entityName() + "builder for field: preRender");
        }
        super.preRender(renderPass, submitNodeCollector);
    }

    @Override
    public void submitRenderTask(RenderPassInfo<EntityJSGeoEntityRenderState> renderPass, SubmitNodeCollector submitNodeCollector) {
        T animatable = getEntity(renderPass.renderState());
        if (geoBuilder.render != null && animatable != null) {
            RenderType renderType = getRenderType(renderPass.renderState());
            final ContextUtils.PreRenderContext<T> context = new ContextUtils.PreRenderContext<>(renderPass.poseStack(), animatable, renderPass.model(), renderType, renderPass.renderState(), submitNodeCollector, renderPass.cameraState(), renderPass.renderState().getPartialTick(), renderPass.packedLight(), renderPass.packedOverlay());
            EntityJSHelperClass.consumerCallback(geoBuilder.render, context, "[EntityJS]: Error in " + entityName() + "builder for field: render");
        }
        super.submitRenderTask(renderPass, submitNodeCollector);
    }
}
