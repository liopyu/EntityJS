package net.liopyu.entityjs.client.nonliving.model;

import net.liopyu.entityjs.builders.misc.CustomEntityJSBuilder;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJSCustom;
import net.liopyu.entityjs.entities.nonliving.entityjs.WrappedNonLivingAnimatableEntity;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.liopyu.entityjs.client.renderstate.EntityJSRenderStateData;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;

public class CustomNonLivingGeoModelJS<T extends Entity & IAnimatableJSCustom> extends GeoModel<T> {
    private final CustomEntityJSBuilder builder;

    public CustomNonLivingGeoModelJS(CustomEntityJSBuilder builder) {
        this.builder = builder;
    }

    @Override
    public Identifier getModelResource(GeoRenderState renderState) {
        return EntityJSHelperClass.normalizeGeckoLibResource((Identifier) builder.modelResource.apply(unwrap(renderState)));
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        return (Identifier) builder.textureResource.apply(unwrap(renderState));
    }

    @Override
    public Identifier getAnimationResource(T animatable) {
        return EntityJSHelperClass.normalizeGeckoLibResource((Identifier) builder.animationResource.apply(unwrap(animatable)));
    }

    private Entity unwrap(GeoRenderState renderState) {
        Entity entity = renderState.getGeckolibData(EntityJSRenderStateData.ENTITY);
        if (entity instanceof WrappedNonLivingAnimatableEntity wrappedEntity) {
            return wrappedEntity.getOriginalEntity();
        }
        return entity;
    }

    private Entity unwrap(T entity) {
        return entity instanceof WrappedNonLivingAnimatableEntity wrappedEntity ? wrappedEntity.getOriginalEntity() : entity;
    }
}
