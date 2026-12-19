package net.liopyu.entityjs.builders.nonliving.entityjs;

import dev.latvian.mods.kubejs.typings.Info;
import net.liopyu.entityjs.builders.nonliving.BaseEntityBuilder;
import net.liopyu.entityjs.entities.nonliving.entityjs.ProjectileEntityJS;
import net.liopyu.entityjs.item.ProjectileItemBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;


public class ProjectileEntityJSBuilder extends ProjectileEntityBuilder<ProjectileEntityJS> {

    public ProjectileEntityJSBuilder(Identifier i) {
        super(i);
    }

    public transient Level level;


    @Override
    public EntityType.EntityFactory<ProjectileEntityJS> factory() {
        return (type, level) -> new ProjectileEntityJS(this, type, level);
    }


    @Override
    @Info(value = "Indicates that no projectile item should be created for this entity type")
    public ProjectileEntityJSBuilder noItem() {
        super.noItem();
        return this;
    }

    @Override
    @Info(value = "Creates the arrow item for this entity type")
    public ProjectileEntityJSBuilder item(Consumer<ProjectileItemBuilder> item) {
        super.item(item);
        return this;
    }
}