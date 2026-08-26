package net.liopyu.entityjs.item;

import dev.latvian.mods.kubejs.generator.KubeAssetGenerator;
import dev.latvian.mods.kubejs.item.ItemBuilder;
import dev.latvian.mods.kubejs.registry.BuilderBase;
import dev.latvian.mods.kubejs.typings.Info;
import net.liopyu.entityjs.builders.living.entityjs.MobBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;


public class SpawnEggItemBuilder extends ItemBuilder {

    public transient int backgroundColor = 0xFFFFFFFF;
    public transient int highlightColor = 0xFFFFFFFF;
    public transient final BuilderBase<?> parent;

    public SpawnEggItemBuilder(Identifier i, BuilderBase<?> parent) {
        super(i);
        this.parent = parent;
    }

    @Info(value = "Sets the background color of the egg item")
    public SpawnEggItemBuilder backgroundColor(int i) {
        backgroundColor = i;
        return this;
    }

    @Info(value = "Sets the highlight color of the egg item")
    public SpawnEggItemBuilder highlightColor(int i) {
        highlightColor = i;
        return this;
    }

    @Override
    public Item createObject() {
        return new SpawnEggItem(createItemProperties().component(
                DataComponents.ENTITY_DATA,
                TypedEntityData.of((EntityType<?>) parent.get(), new CompoundTag())
        ));
    }

    @Override
    public void generateAssets(KubeAssetGenerator generator) {
        generator.itemModel(id, m -> {
            if (modelGenerator != null) {
                modelGenerator.accept(m);
                return;
            }
            if (parentModel != null) {
                m.parent(parentModel);

                if (textures.isEmpty()) {
                    texture(newID("item/", "").toString());
                }
                m.textures(textures);
            } else {
                m.parent(Identifier.parse("minecraft:item/template_spawn_egg"));

                if (!textures.isEmpty()) {
                    m.textures(textures);
                }
            }
        });
    }
}
