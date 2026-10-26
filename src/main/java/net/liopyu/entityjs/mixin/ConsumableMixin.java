package net.liopyu.entityjs.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.liopyu.entityjs.builders.modification.ModifyLivingEntityBuilder;
import net.liopyu.entityjs.events.EntityModificationEventJS;
import net.liopyu.entityjs.util.EntityJSUtils;
import net.liopyu.entityjs.util.overrides.LivingEntityOverrides;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.Consumable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Consumable.class, remap = true)
public abstract class ConsumableMixin {
    @ModifyExpressionValue(method = "emitParticlesAndSounds", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/component/Consumable$OverrideConsumeSound;getConsumeSound(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/sounds/SoundEvent;"), require = 1)
    private SoundEvent entityjs$eatingSoundAtConsume(SoundEvent vanilla, RandomSource random, LivingEntity user,
                                                     ItemStack stack, int particleCount) {
        if (((Consumable) (Object) this).animation() != ItemUseAnimation.EAT
                || EntityJSUtils.handlesOwnEntityJsCallbacks(user)) {
            return vanilla;
        }
        Object builderObject = EntityModificationEventJS.getOrCreate(user.getType(), user).getBuilder();
        if (!(builderObject instanceof ModifyLivingEntityBuilder builder) || builder.eatingSound == null) {
            return vanilla;
        }
        return LivingEntityOverrides.resolveEatingSound(user, builder.eatingSound, vanilla);
    }
}