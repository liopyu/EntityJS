package net.liopyu.entityjs.mixin;

import com.geckolib.animation.AnimationController;
import net.liopyu.entityjs.util.implementation.IAnimationControllerJS;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = AnimationController.class, remap = false)
public abstract class AnimationControllerMixin implements IAnimationControllerJS {
    @Override
    public double entityJs$getCurrentAnimationTick() {
        return ((AnimationController<?>)(Object)this).getCurrentAnimationTime();
    }
}


