package net.liopyu.entityjs.mixin;

import dev.latvian.mods.rhino.util.RemapForJS;

import com.geckolib.animation.AnimationController;
import net.liopyu.entityjs.util.implementation.IAnimationControllerJS;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = AnimationController.class, remap = false)
public abstract class AnimationControllerMixin implements IAnimationControllerJS {
    @Override
    @RemapForJS("getCurrentAnimationTick")
    public double entityJs$getCurrentAnimationTick() {
        return ((AnimationController<?>)(Object)this).getCurrentAnimationTime();
    }
}