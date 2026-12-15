package net.liopyu.entityjs.item;

import dev.latvian.mods.kubejs.item.ItemBuilder;
import dev.latvian.mods.kubejs.registry.BuilderBase;
import dev.latvian.mods.kubejs.typings.Info;
import net.liopyu.entityjs.builders.nonliving.BaseEntityBuilder;
import net.liopyu.entityjs.builders.nonliving.BaseNonAnimatableEntityBuilder;
import net.liopyu.entityjs.builders.nonliving.entityjs.ProjectileAnimatableJSBuilder;
import net.liopyu.entityjs.builders.nonliving.entityjs.ProjectileEntityBuilder;
import net.liopyu.entityjs.builders.nonliving.entityjs.ProjectileEntityJSBuilder;
import net.liopyu.entityjs.entities.nonliving.entityjs.ProjectileAnimatableJS;
import net.liopyu.entityjs.entities.nonliving.entityjs.ProjectileEntityJS;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;


public class ProjectileItemBuilder extends ItemBuilder {
    public transient final BuilderBase<?> parent;
    public transient boolean canThrow;
    public transient float projectileZ;
    public transient float projectileVelocity;
    public transient float projectileInaccuracy;


    public ProjectileItemBuilder(ResourceLocation i, BuilderBase<?> parent) {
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
            public InteractionResultHolder<ItemStack> use(Level pLevel, Player pPlayer, InteractionHand pUsedHand) {
                if (kjs$getOrCreateBehavior().use != null) {
                    if (kjs$getOrCreateBehavior().use.use(pLevel, pPlayer, pUsedHand)) {
                        ItemUtils.startUsingInstantly(pLevel, pPlayer, pUsedHand);
                    }
                }
                if (canThrow) {
                    ItemStack $$3 = pPlayer.getItemInHand(pUsedHand);
                    boolean thrown = false;
                    if (!pLevel.isClientSide) {
                        float pZ = projectileZ;
                        float pVelocity = projectileVelocity;
                        float pInaccuracy = projectileInaccuracy;
                        Consumer<Projectile> entitySetup = (entity) -> {
                            entity.shootFromRotation(pPlayer, pPlayer.getXRot(), pPlayer.getYRot(), pZ, pVelocity, pInaccuracy);
                            entity.setOwner(pPlayer);
                            entity.setPos(pPlayer.getX(), pPlayer.getEyeY() - 0.1F, pPlayer.getZ());
                        };
                        Projectile $$4 = null;
                        if (parent instanceof BaseNonAnimatableEntityBuilder<?> builder) {
                            if (builder instanceof ProjectileEntityBuilder<?> projectileEntityJSBuilder) {
                                if (builder instanceof ProjectileEntityJSBuilder p) {
                                    $$4 = new ProjectileEntityJS(p, p.get(), pPlayer, pLevel);
                                } else {
                                    $$4 = (Projectile) projectileEntityJSBuilder.get().create(pLevel);
                                }

                                if ($$4 instanceof ThrowableItemProjectile throwableItemProjectile) {
                                    throwableItemProjectile.setItem($$3);
                                }
                            }
                        } else if (parent instanceof BaseEntityBuilder<?> && parent instanceof ProjectileAnimatableJSBuilder newBuilder) {
                            $$4 = new ProjectileAnimatableJS(newBuilder, newBuilder.get(), pPlayer, pLevel);
                            ((ThrowableItemProjectile) $$4).setItem($$3);
                        }
                        if ($$4 != null) {
                            entitySetup.accept($$4);
                            thrown = pLevel.addFreshEntity($$4);
                        }
                        if (thrown) {
                            pPlayer.awardStat(Stats.ITEM_USED.get(this));
                            if (!pPlayer.getAbilities().instabuild) {
                                $$3.shrink(1);
                            }
                            return InteractionResultHolder.sidedSuccess($$3, false);
                        }
                        return InteractionResultHolder.fail($$3);
                    }
                    return InteractionResultHolder.sidedSuccess($$3, true);
                }
                return super.use(pLevel, pPlayer, pUsedHand);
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
