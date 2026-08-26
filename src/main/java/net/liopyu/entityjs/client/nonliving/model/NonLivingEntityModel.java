package net.liopyu.entityjs.client.nonliving.model;

import net.liopyu.entityjs.builders.nonliving.BaseEntityBuilder;
import net.liopyu.entityjs.client.renderstate.EntityJSRenderStateData;
import net.liopyu.entityjs.entities.nonliving.entityjs.IAnimatableJSNL;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;

public class NonLivingEntityModel<T extends Entity & IAnimatableJSNL> extends GeoModel<T> {
    private final BaseEntityBuilder<T> builder;

    public NonLivingEntityModel(BaseEntityBuilder<T> builder) {
        this.builder = builder;
    }


    @Override
    public Identifier getModelResource(GeoRenderState renderState) {
        return EntityJSHelperClass.normalizeGeckoLibResource((Identifier) builder.modelResource.apply((T) renderState.getGeckolibData(EntityJSRenderStateData.ENTITY)));
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        return (Identifier) builder.textureResource.apply((T) renderState.getGeckolibData(EntityJSRenderStateData.ENTITY));
    }

    @Override
    public Identifier getAnimationResource(T animatable) {
        return EntityJSHelperClass.normalizeGeckoLibResource((Identifier) builder.animationResource.apply(animatable));
    }
}
