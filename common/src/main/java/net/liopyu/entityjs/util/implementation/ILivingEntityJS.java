package net.liopyu.entityjs.util.implementation;

import net.liopyu.entityjs.common.util.implementation.*;

import dev.latvian.mods.rhino.util.RemapPrefixForJS;
import net.liopyu.entityjs.entities.living.entityjs.WrappedAnimatableEntity;
import net.minecraft.world.entity.ai.Brain;

@RemapPrefixForJS("entityJs$")
public interface ILivingEntityJS {
    WrappedAnimatableEntity entityJs$getAnimatableEntity();

    boolean entityJs$markBrainEventPosted(Brain<?> brain);
}
