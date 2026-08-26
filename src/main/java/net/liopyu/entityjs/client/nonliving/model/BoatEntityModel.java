package net.liopyu.entityjs.client.nonliving.model;

import net.liopyu.entityjs.builders.nonliving.vanilla.BoatEntityBuilder;
import net.liopyu.entityjs.client.renderstate.EntityJSRenderStateData;
import net.liopyu.entityjs.entities.nonliving.entityjs.IAnimatableJSNL;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.vehicle.boat.Boat;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;

public class BoatEntityModel<T extends Boat & IAnimatableJSNL> extends GeoModel<T> {
    private final BoatEntityBuilder<T> builder;

    public BoatEntityModel(BoatEntityBuilder<?> builder) {
        this.builder = (BoatEntityBuilder<T>) builder;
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
