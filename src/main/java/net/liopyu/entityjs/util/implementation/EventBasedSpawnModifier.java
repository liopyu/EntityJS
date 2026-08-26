package net.liopyu.entityjs.util.implementation;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.MapCodec;
import net.liopyu.entityjs.builders.living.BaseLivingEntityBuilder;
import net.liopyu.entityjs.events.BiomeSpawnsEventJS;
import net.liopyu.entityjs.util.EventHandlers;
import net.liopyu.entityjs.util.RegistryUtil;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.MobSpawnSettingsBuilder;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

public class EventBasedSpawnModifier implements BiomeModifier {

    private final BiomeSpawnsEventJS event;

    public EventBasedSpawnModifier() {
        if (EventHandlers.biomeSpawns.hasListeners()) {
            event = new BiomeSpawnsEventJS();
            EventHandlers.biomeSpawns.post(event);
        } else {
            event = null;
        }
    }

    // TODO: This could probably be cleaned up in some way
    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        final MobSpawnSettingsBuilder spawnsBuilder = builder.getMobSpawnSettings();
        if (phase == Phase.ADD) {
            for (BiomeSpawn biomeSpawn : BaseLivingEntityBuilder.biomeSpawnList) {
                final MobSpawnSettings.SpawnerData spawnerData = biomeSpawn.spawnerData().get();
                for (Either<Identifier, TagKey<Biome>> either : biomeSpawn.biomes()) {
                    either.map(rl -> {
                        if (biome.is(rl)) {
                            spawnsBuilder.addSpawn(spawnerData.type().getCategory(), biomeSpawn.weight(), spawnerData);
                        }
                        return rl;
                    }, tag -> {
                        if (biome.is(tag)) {
                            spawnsBuilder.addSpawn(spawnerData.type().getCategory(), biomeSpawn.weight(), spawnerData);
                        }
                        return tag;
                    });
                }
            }

            if (event != null) {
                for (BiomeSpawnsEventJS.Addition addition : event.additions) {
                    for (Either<Identifier, TagKey<Biome>> either : addition.biomes()) {
                        either.map(rl -> {
                            if (biome.is(rl)) {
                                spawnsBuilder.addSpawn(addition.entityType().getCategory(), addition.weight(), addition.spawnData());
                            }
                            return rl;
                        }, tag -> {
                            if (biome.is(tag)) {
                                spawnsBuilder.addSpawn(addition.entityType().getCategory(), addition.weight(), addition.spawnData());
                            }
                            return tag;
                        });
                    }
                }
            }
        }

        if (event != null && phase == Phase.REMOVE) {
            for (BiomeSpawnsEventJS.Removal removal : event.removals) {
                final AtomicBoolean atomicBoolean = new AtomicBoolean(false);
                for (Either<Identifier, TagKey<Biome>> either : removal.biomes()) {
                    either.map(rl -> {
                        if (biome.is(rl)) {
                            atomicBoolean.set(true);
                        }
                        return rl;
                    }, tag -> {
                        if (biome.is(tag)) {
                            atomicBoolean.set(true);
                        }
                        return tag;
                    });
                    if (atomicBoolean.get()) {
                        break;
                    }
                }
                if (atomicBoolean.get()) {
                    final EntityType<?> type = removal.entityType();
                    spawnsBuilder.getSpawner(type.getCategory()).removeIf(entry -> entry.value().type() == type);
                }
            }
        }
    }

    @Override
    public MapCodec<? extends BiomeModifier> codec() {
        return RegistryUtil.EVENT_SPAWN_MODIFIER.get();
    }

    public record BiomeSpawn(List<Either<Identifier, TagKey<Biome>>> biomes, int weight,
                             Supplier<MobSpawnSettings.SpawnerData> spawnerData) {
    }
}
