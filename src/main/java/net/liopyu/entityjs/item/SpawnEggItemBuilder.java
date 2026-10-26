package net.liopyu.entityjs.item;

import dev.latvian.mods.kubejs.color.SimpleColor;
import dev.latvian.mods.kubejs.generator.KubeAssetGenerator;
import dev.latvian.mods.kubejs.item.ItemBuilder;
import dev.latvian.mods.kubejs.registry.BuilderBase;
import dev.latvian.mods.kubejs.typings.Info;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;

import java.util.Map;


public class SpawnEggItemBuilder extends ItemBuilder {

    private static final Identifier DEFAULT_EGG_TEXTURE = Identifier.parse("entityjs:item/spawn_egg_template");
    private static final SimpleColor TEMPLATE_SHADOW = new SimpleColor(0x404040);
    private static final SimpleColor TEMPLATE_BACKGROUND = new SimpleColor(0x808080);
    private static final SimpleColor TEMPLATE_HIGHLIGHT = new SimpleColor(0xC0C0C0);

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
        if (hasCustomModel()) {
            generateItemModels(generator);
            return;
        }

        Identifier textureId = newID("item/", "");
        generator.stencil(textureId, DEFAULT_EGG_TEXTURE, Map.of(
                TEMPLATE_SHADOW, new SimpleColor(shade(backgroundColor, 0.55F)),
                TEMPLATE_BACKGROUND, new SimpleColor(backgroundColor),
                TEMPLATE_HIGHLIGHT, new SimpleColor(highlightColor)
        ));
        generator.defaultItemModel(id);
    }

    private static int shade(int color, float factor) {
        int red = Math.min(255, Math.round(((color >>> 16) & 0xFF) * factor));
        int green = Math.min(255, Math.round(((color >>> 8) & 0xFF) * factor));
        int blue = Math.min(255, Math.round((color & 0xFF) * factor));
        return 0xFF000000 | (red << 16) | (green << 8) | blue;
    }
}
