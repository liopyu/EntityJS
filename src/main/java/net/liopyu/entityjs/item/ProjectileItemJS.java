package net.liopyu.entityjs.item;

import dev.latvian.mods.kubejs.registry.BuilderBase;
import net.liopyu.entityjs.builders.nonliving.entityjs.ProjectileAnimatableJSBuilder;
import net.liopyu.entityjs.builders.nonliving.entityjs.ProjectileEntityBuilder;
import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class ProjectileItemJS extends Item implements ProjectileItem {
    private final BuilderBase<?> builder;

    public ProjectileItemJS(Properties p_41383_, BuilderBase<?> builder) {
        super(p_41383_);
        this.builder = builder;
    }

    @Override
    public Projectile asProjectile(Level level, Position position, ItemStack itemStack, Direction direction) {
        Projectile projectile = createProjectile(level, itemStack, EntitySpawnReason.DISPENSER);
        if (projectile != null) {
            projectile.setPos(position.x(), position.y(), position.z());
        }
        return projectile;
    }

    @Nullable
    protected Projectile createProjectile(Level level, ItemStack itemStack, EntitySpawnReason reason) {
        if (!(builder instanceof ProjectileEntityBuilder<?> || builder instanceof ProjectileAnimatableJSBuilder)
                || !(builder.get() instanceof EntityType<?> type)
                || !(type.create(level, reason) instanceof Projectile projectile)) {
            return null;
        }
        if (projectile instanceof ThrowableItemProjectile throwable) {
            throwable.setItem(itemStack);
        }
        return projectile;
    }
}