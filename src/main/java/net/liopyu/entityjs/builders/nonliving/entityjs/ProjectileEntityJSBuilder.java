package net.liopyu.entityjs.builders.nonliving.entityjs;

import dev.latvian.mods.kubejs.typings.Info;
import net.liopyu.entityjs.entities.nonliving.entityjs.ProjectileEntityJS;
import net.liopyu.entityjs.item.ProjectileItemBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

import java.util.function.Consumer;


public class ProjectileEntityJSBuilder extends ProjectileEntityBuilder<ProjectileEntityJS> {

    public ProjectileEntityJSBuilder(ResourceLocation i) {
        super(i);
    }

    @Override
    public EntityType.EntityFactory<ProjectileEntityJS> factory() {
        return (type, level) -> new ProjectileEntityJS(this, type, level);
    }
    
    @Info(value = "Indicates that no projectile item should be created for this entity type")
    public ProjectileEntityJSBuilder noItem() {
        this.noItem = true;
        return this;
    }

    @Info(value = "Creates the arrow item for this entity type")
    public ProjectileEntityJSBuilder item(Consumer<ProjectileItemBuilder> item) {

        this.item = new ProjectileItemBuilder(id, this);
        item.accept(this.item);

        return this;
    }
}
