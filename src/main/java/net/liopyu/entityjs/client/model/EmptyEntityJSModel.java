package net.liopyu.entityjs.client.model;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

import java.util.List;
import java.util.Map;

public class EmptyEntityJSModel extends EntityModel<EntityRenderState> {
    public EmptyEntityJSModel() {
        super(new ModelPart(List.of(), Map.of()));
    }

    @Override
    public void setupAnim(EntityRenderState state) {
    }
}
