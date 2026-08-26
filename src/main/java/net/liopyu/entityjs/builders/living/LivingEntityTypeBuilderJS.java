package net.liopyu.entityjs.builders.living;

import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJS;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;

public class LivingEntityTypeBuilderJS<B extends LivingEntity & IAnimatableJS> {
    private final BaseLivingEntityBuilder<?> builder;

    public <T extends BaseLivingEntityBuilder<B>> LivingEntityTypeBuilderJS(T builder) {
        this.builder = builder;
    }

    public EntityType<B> get() {
        var js = this.builder;

        var builder = EntityType.Builder.of(js.factory(), js.mobCategory);
        builder
                .sized(js.width, js.height)
                .clientTrackingRange(js.clientTrackingRange)
                .updateInterval(js.updateInterval);

        if (js.spawnFarFromPlayer) {
            builder.canSpawnFarFromPlayer();
        }
        if (js.fireImmune) {
            builder.fireImmune();
        }
        if (!js.save) {
            builder.noSave();
        }
        if (js.immuneTo != null && js.immuneTo.length > 0) {
            final Block[] blocks = new Block[js.immuneTo.length];

            var blockRegistry = BuiltInRegistries.BLOCK;

            for (int i = 0; i < js.immuneTo.length; i++) {
                blocks[i] = blockRegistry.getValue(js.immuneTo[i]);
            }

            builder.immuneTo(blocks);
        }
        if (!js.summonable) {
            builder.noSummon();
        }
        if (js.shouldDespawnInPeaceful) {
            builder.notInPeaceful();
        }
        ResourceKey<EntityType<?>> key = ResourceKey.create(
                Registries.ENTITY_TYPE,
                js.id
        );

        return (EntityType<B>) builder.build(key);// If this fails, uh... do better?
    }
}
