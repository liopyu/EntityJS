package net.liopyu.entityjs.util.overrides;

import net.minecraft.world.entity.LivingEntity;
import java.util.function.Function;
import java.util.function.Supplier;

public final class BlockingDurationOverride {
    private static final ScopedVariable<Invocation> CURRENT = new ScopedVariable<>();

    private BlockingDurationOverride() {
    }

    public static float query(LivingEntity attacker, Supplier<Float> original, Function<Float, Float> fallback) {
        Invocation invocation = new Invocation(attacker);
        try (var scope = CURRENT.push(invocation)) {
            float value = original.get();
            return invocation.handled ? value : fallback.apply(value);
        }
    }

    public static void markHandled(LivingEntity attacker) {
        Invocation invocation = CURRENT.get();
        if (invocation != null && invocation.attacker == attacker) invocation.handled = true;
    }

    private static final class Invocation {
        private final LivingEntity attacker;
        private boolean handled;

        private Invocation(LivingEntity attacker) {
            this.attacker = attacker;
        }
    }
}