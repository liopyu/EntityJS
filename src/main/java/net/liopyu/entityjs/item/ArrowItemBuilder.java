package net.liopyu.entityjs.item;

import dev.latvian.mods.kubejs.item.ItemBuilder;
import dev.latvian.mods.kubejs.typings.Info;
import net.liopyu.entityjs.builders.nonliving.entityjs.ArrowEntityJSBuilder;
import net.liopyu.entityjs.entities.nonliving.entityjs.ArrowEntityJS;
import net.minecraft.resources.Identifier;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;


public class ArrowItemBuilder extends ItemBuilder {
    public transient final ArrowEntityJSBuilder parent;
    public transient boolean canBePickedUp;

    public ArrowItemBuilder(Identifier i, ArrowEntityJSBuilder parent) {
        super(i);
        this.parent = parent;
        canBePickedUp = true;
        baseTexture = i.getNamespace() + ":item/" + i.getPath();
    }

    @Info(value = "Sets if the arrow can be picked up")
    public ArrowItemBuilder canBePickedup(boolean canBePickedUp) {
        this.canBePickedUp = canBePickedUp;
        return this;
    }

    @Override
    public Item createObject() {
        return new ArrowItemJS(createItemProperties(), parent) {
            @Override
            public AbstractArrow createArrow(Level pLevel, ItemStack pStack, LivingEntity pShooter, @Nullable ItemStack weapon) {
                final ArrowEntityJS arrow = new ArrowEntityJS(parent, pLevel, pShooter, pStack.copyWithCount(1), weapon);
                if (!canBePickedUp) {
                    arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
                }
                return arrow;
            }

            @Override
            public Projectile asProjectile(Level level, Position position, ItemStack itemStack, Direction direction) {
                AbstractArrow arrow = (AbstractArrow) super.asProjectile(level, position, itemStack, direction);
                if (!canBePickedUp) {
                    arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
                }
                return arrow;
            }
        };
    }
}