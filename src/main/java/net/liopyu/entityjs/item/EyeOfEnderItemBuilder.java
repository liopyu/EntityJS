package net.liopyu.entityjs.item;

import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import dev.latvian.mods.kubejs.item.ItemBuilder;
import dev.latvian.mods.kubejs.typings.Info;
import net.liopyu.entityjs.builders.nonliving.entityjs.ProjectileEntityJSBuilder;
import net.liopyu.entityjs.builders.nonliving.vanilla.EyeOfEnderJSBuilder;
import net.liopyu.entityjs.entities.nonliving.entityjs.ProjectileEntityJS;
import net.liopyu.entityjs.entities.nonliving.vanilla.EyeOfEnderEntityJS;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.EnderEyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Function;

public class EyeOfEnderItemBuilder extends ItemBuilder {
    public transient final EyeOfEnderJSBuilder parent;
    public transient boolean triggersCriteria;
    public transient Player sPlayer;
    public transient SoundEvent soundEvent;
    public transient SoundSource soundSource;
    public transient float soundVolume;
    public transient float soundPitch;
    public transient boolean overrideSound;
    public transient Function<ContextUtils.ItemUseContext, Object> signalTo;
    public transient Identifier structure;
    public transient Identifier structureTag;
    public transient int chunkRadius;

    public EyeOfEnderItemBuilder(Identifier i, EyeOfEnderJSBuilder parent) {
        super(i);
        this.parent = parent;
        baseTexture = i.getNamespace() + ":item/" + i.getPath();
        this.triggersCriteria = true;
        this.overrideSound = false;
    }

    @Info(value = """
            A function to determine where the thrown ender eye item will head towards.
            
            Example usage:
            ```javascript
            builder.signalTo(context => {
                let { level, player, hand } = context
                return // Some BlockPos for the eye to navigate to when thrown
            });
            ```
            """)
    public EyeOfEnderItemBuilder signalTo(Function<ContextUtils.ItemUseContext, Object> f) {
        this.signalTo = f;
        return this;
    }

    @Info(value = """
            A function to determine which structure tag the thrown ender eye item will head towards in a certain chunk radius.
            
            Example usage:
            ```javascript
            builder.signalToStructureTag("minecraft:village", 100);
            ```
            """)
    public EyeOfEnderItemBuilder signalToStructureTag(Identifier resourceLocation, int chunkRadius) {
        this.structureTag = resourceLocation;
        this.chunkRadius = chunkRadius;
        return this;
    }

    @Info(value = """
            A function to determine which structure tag the thrown ender eye item will head towards in a 100 chunk radius.
            
            Example usage:
            ```javascript
            builder.signalToStructureTag("minecraft:village");
            ```
            """)
    public EyeOfEnderItemBuilder signalToStructureTag(Identifier resourceLocation) {
        this.structureTag = resourceLocation;
        this.chunkRadius = 100;
        return this;
    }

    @Info(value = """
            A function to determine structure the thrown ender eye item will head towards in a certain chunk radius.
            
            Example usage:
            ```javascript
            builder.signalToStructure("minecraft:village_plains", 100);
            ```
            """)
    public EyeOfEnderItemBuilder signalToStructure(Identifier resourceLocation, int chunkRadius) {
        this.structure = resourceLocation;
        this.chunkRadius = chunkRadius;
        return this;
    }

    @Info(value = """
            A function to determine structure the thrown ender eye item will head towards in a 100 chunk radius.
            
            Example usage:
            ```javascript
            builder.signalToStructure("minecraft:village_plains");
            ```
            """)
    public EyeOfEnderItemBuilder signalToStructure(Identifier resourceLocation) {
        this.structure = resourceLocation;
        this.chunkRadius = 100;
        return this;
    }

    @Info(value = """
            Sets the sound to play when the eye item is thrown at the coordinates of the player
            
            @param sPlayer The player to play the sound to, can be null.
            @param soundEvent The sound to play when the eye item is thrown
            @param soundSource The source of the sound in the mixer.
            @param soundVolume The volume of the sound.
            @param soundPitch The pitch of the sound.
            
            ```javascript
            item.playSoundOverride(null,"ambient.basalt_deltas.additions","ambient",1,1)
            ```
            """)
    public EyeOfEnderItemBuilder playSoundOverride(@Nullable Player player, SoundEvent soundEvent, SoundSource soundSource, float volume, float pitch) {
        this.sPlayer = player;
        this.soundEvent = soundEvent;
        this.soundSource = soundSource;
        this.soundVolume = volume;
        this.soundPitch = pitch;
        this.overrideSound = true;
        return this;
    }

    @Info(value = "Sets if the eye of ender triggers the USED_ENDER_EYE Criteria")
    public EyeOfEnderItemBuilder triggersCriteria(boolean triggersCriteria) {
        this.triggersCriteria = triggersCriteria;
        return this;
    }

    @Override
    public Item createObject() {
        return new EnderEyeItem(createItemProperties()) {
            @Override
            public InteractionResult use(Level level, Player player, InteractionHand hand) {
                if (behavior.use != null && behavior.use.use(level, player, hand)) {
                    ItemUtils.startUsingInstantly(level, player, hand);
                }
                ItemStack stack = player.getItemInHand(hand);
                BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
                if (hit.getType() == HitResult.Type.BLOCK && level.getBlockState(hit.getBlockPos()).is(Blocks.END_PORTAL_FRAME)) {
                    return InteractionResult.PASS;
                }
                player.startUsingItem(hand);
                if (!(level instanceof ServerLevel serverLevel)) {
                    return InteractionResult.CONSUME;
                }
                BlockPos target;
                if (signalTo != null) {
                    Object value = signalTo.apply(new ContextUtils.ItemUseContext(level, player, hand));
                    if (!(value instanceof BlockPos position)) {
                        return InteractionResult.CONSUME;
                    }
                    target = position;
                } else if (structureTag != null) {
                    TagKey<Structure> tag = TagKey.create(Registries.STRUCTURE, structureTag);
                    target = serverLevel.findNearestMapStructure(tag, player.blockPosition(), chunkRadius, false);
                } else if (structure != null) {
                    var registry = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
                    Optional<Holder.Reference<Structure>> holder = registry.get(ResourceKey.create(Registries.STRUCTURE, structure));
                    if (holder.isEmpty()) {
                        EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Could not find registry for structure: " + structure + " in method signalToStructure");
                        return InteractionResult.CONSUME;
                    }
                    HolderSet<Structure> holders = HolderSet.direct(holder.get());
                    Pair<BlockPos, Holder<Structure>> result = serverLevel.getChunkSource().getGenerator()
                            .findNearestMapStructure(serverLevel, holders, player.blockPosition(), chunkRadius, false);
                    target = result == null ? null : result.getFirst();
                } else {
                    target = serverLevel.findNearestMapStructure(StructureTags.EYE_OF_ENDER_LOCATED, player.blockPosition(), 100, false);
                }
                if (target == null) {
                    return InteractionResult.CONSUME;
                }
                EyeOfEnderEntityJS eye = new EyeOfEnderEntityJS(parent, level, parent.get(), player.getX(), player.getY(0.5), player.getZ());
                eye.setItem(stack);
                eye.signalTo(target);
                level.gameEvent(GameEvent.PROJECTILE_SHOOT, eye.position(), GameEvent.Context.of(player));
                level.addFreshEntity(eye);
                if (triggersCriteria && player instanceof ServerPlayer serverPlayer) {
                    CriteriaTriggers.USED_ENDER_EYE.trigger(serverPlayer, target);
                }
                if (overrideSound) {
                    level.playSound(sPlayer, player.getX(), player.getY(), player.getZ(), soundEvent, soundSource, soundVolume, soundPitch);
                } else {
                    level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_EYE_LAUNCH, SoundSource.NEUTRAL, 0.5F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
                }
                level.levelEvent(null, 1003, player.blockPosition(), 0);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                player.awardStat(Stats.ITEM_USED.get(this));
                player.swing(hand, true);
                return InteractionResult.SUCCESS_SERVER;
            }
        };
    }
}