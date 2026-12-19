package net.liopyu.entityjs.item;

import dev.latvian.mods.kubejs.item.ItemBuilder;
import dev.latvian.mods.kubejs.registry.BuilderBase;
import dev.latvian.mods.kubejs.typings.Info;
import net.minecraft.resources.Identifier;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;


public class ProjectileItemBuilder extends ItemBuilder {
    public transient final BuilderBase<?> parent;
    public transient boolean canThrow;
    public transient float projectileZ;
    public transient float projectileVelocity;
    public transient float projectileInaccuracy;


    public ProjectileItemBuilder(Identifier i, BuilderBase<?> parent) {
        super(i);
        this.parent = parent;
        canThrow = true;
        projectileZ = 0.0F;
        projectileVelocity = 1.5F;
        projectileInaccuracy = 1.0F;
        baseTexture = i.getNamespace() + ":item/" + i.getPath();
    }

    @Override
    public Item createObject() {
        return new ProjectileItemJS(createItemProperties(), parent) {
            @Override
            public InteractionResult use(Level pLevel, Player pPlayer, InteractionHand pUsedHand) {

                if (behavior.use != null) {
                    if (behavior.use.use(pLevel, pPlayer, pUsedHand)) {
                        ItemUtils.startUsingInstantly(pLevel, pPlayer, pUsedHand);
                    }
                }
                if (!canThrow) {
                    return super.use(pLevel, pPlayer, pUsedHand);
                }
                if (pLevel.isClientSide()) {
                    return InteractionResult.SUCCESS;
                }

                ItemStack stack = pPlayer.getItemInHand(pUsedHand);
                Projectile projectile = createProjectile(pLevel, stack, EntitySpawnReason.TRIGGERED);
                if (projectile == null) {
                    return InteractionResult.FAIL;
                }
                projectile.setPos(pPlayer.getX(), pPlayer.getEyeY() - 0.1F, pPlayer.getZ());
                projectile.setOwner(pPlayer);
                projectile.shootFromRotation(pPlayer, pPlayer.getXRot(), pPlayer.getYRot(), projectileZ, projectileVelocity, projectileInaccuracy);
                if (!pLevel.addFreshEntity(projectile)) {
                    return InteractionResult.FAIL;
                }

                pPlayer.awardStat(Stats.ITEM_USED.get(this));
                if (!pPlayer.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                return InteractionResult.SUCCESS_SERVER;
            }
        };
    }

    @Info(value = """
            Sets whether the item can be thrown.
            
            @param canThrow True if the item can be thrown, false otherwise.
            
            Example usage:
            ```javascript
            itemBuilder.canThrow(true);
            ```
            """)
    public ItemBuilder canThrow(boolean canThrow) {
        this.canThrow = canThrow;
        return this;
    }


    @Info(value = """
            Sets the Z offset for the projectile.
            
            @param projectileZ The Z offset for the projectile.
            
            Example usage:
            ```javascript
            itemBuilder.projectileZ(0.5f);
            ```
            """)
    public ItemBuilder projectileZ(float projectileZ) {
        this.projectileZ = projectileZ;
        return this;
    }

    @Info(value = """
            Sets the velocity of the projectile.
            
            @param projectileVelocity The velocity of the projectile.
            
            Example usage:
            ```javascript
            itemBuilder.projectileVelocity(1.5f);
            ```
            """)
    public ItemBuilder projectileVelocity(float projectileVelocity) {
        this.projectileVelocity = projectileVelocity;
        return this;
    }

    @Info(value = """
            Sets the inaccuracy of the projectile.
            
            @param projectileInaccuracy The inaccuracy of the projectile.
            
            Example usage:
            ```javascript
            itemBuilder.projectileInaccuracy(0.1f);
            ```
            """)
    public ItemBuilder projectileInaccuracy(float projectileInaccuracy) {
        this.projectileInaccuracy = projectileInaccuracy;
        return this;
    }
}