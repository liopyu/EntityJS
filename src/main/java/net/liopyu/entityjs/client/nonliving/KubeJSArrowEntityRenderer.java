package net.liopyu.entityjs.client.nonliving;


import com.mojang.blaze3d.vertex.PoseStack;
import net.liopyu.entityjs.builders.nonliving.entityjs.ArrowEntityBuilder;
import net.liopyu.entityjs.entities.nonliving.entityjs.IArrowEntityJS;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;


public class KubeJSArrowEntityRenderer<T extends AbstractArrow & IArrowEntityJS> extends ArrowRenderer<T, KubeJSArrowEntityRenderer.EntityJSArrowRenderState<T>> {

    private final ArrowEntityBuilder<T> builder;

    public KubeJSArrowEntityRenderer(EntityRendererProvider.Context renderManager, ArrowEntityBuilder<T> builder) {
        super(renderManager);
        this.builder = builder;
    }


    public void submit(EntityJSArrowRenderState<T> state, PoseStack pMatrixStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        if (builder.render != null) {
            var context = new ContextUtils.NLRenderContext<>(state.entity, state.entityYaw, state.partialTick, pMatrixStack, state, submitNodeCollector, camera, state.lightCoords);
            EntityJSHelperClass.consumerCallback(builder.render, context, "[EntityJS]: Error in " + state.entity.getType() + "builder for field: render.");
        }
        super.submit(state, pMatrixStack, submitNodeCollector, camera);
    }

    @Override
    protected Identifier getTextureLocation(EntityJSArrowRenderState<T> state) {
        return (Identifier) builder.textureLocation.apply(state.entity);
    }

    @Override
    public EntityJSArrowRenderState<T> createRenderState() {
        return new EntityJSArrowRenderState<>();
    }

    @Override
    public void extractRenderState(T entity, EntityJSArrowRenderState<T> state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.entity = entity;
        state.entityYaw = entity.getYRot(partialTicks);
    }

    public static class EntityJSArrowRenderState<T extends AbstractArrow & IArrowEntityJS> extends ArrowRenderState {
        public T entity;
        public float entityYaw;
    }
}

