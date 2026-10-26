package net.liopyu.entityjs.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.liopyu.entityjs.builders.modification.ModifyEntityBuilder;
import net.liopyu.entityjs.events.EntityModificationEventJS;
import net.liopyu.entityjs.util.EntityJSUtils;
import net.liopyu.entityjs.util.overrides.EntityJSRenderOverrides;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, S extends LivingEntityRenderState, M extends EntityModel<? super S>> {
    @Shadow
    protected M model;

    @Shadow
    public abstract Identifier getTextureLocation(S state);

    @WrapOperation(method = "submit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;getRenderType(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;ZZZ)Lnet/minecraft/client/renderer/rendertype/RenderType;"), require = 1)
    private RenderType entityjs$bodyRenderType(LivingEntityRenderer<?, ?, ?> renderer, S state, boolean visible,
                                             boolean translucent, boolean glowing, Operation<RenderType> original) {
        RenderType vanilla = original.call(renderer, state, visible, translucent, glowing);
        Entity entity = EntityJSRenderOverrides.entity(state);
        if (entity == null || EntityJSUtils.handlesOwnEntityJsCallbacks(entity)) return vanilla;
        Object candidate = EntityModificationEventJS.getOrCreate(entity.getType(), entity).getBuilder();
        if (!(candidate instanceof ModifyEntityBuilder builder)
                || (builder.setTextureLocation == null && builder.setRenderType == null)) return vanilla;
        return EntityJSRenderOverrides.apply(entity, renderer, model, state, builder, getTextureLocation(state), vanilla);
    }
}