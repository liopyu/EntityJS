package net.liopyu.entityjs.events;

import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.liopyu.entityjs.util.ai.Behaviors;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.schedule.Activity;

import java.util.List;
import java.util.Set;

public class BuildBrainEventJS<T extends LivingEntity> implements KubeEvent {

    private final Brain<T> base;

    public final Behaviors behaviors = Behaviors.INSTANCE;

    public BuildBrainEventJS(Brain<T> base) {
        this.base = base;
    }

    public void coreActivity(int i, List<Behavior<? super LivingEntity>> behaviors) {
        addActivityInternal(Activity.CORE, i, behaviors);
        base.setCoreActivities(Set.of(Activity.CORE));
    }

    public void idleActivity(int i, List<Behavior<? super LivingEntity>> behaviors) {
        addActivityInternal(Activity.IDLE, i, behaviors);
        base.setDefaultActivity(Activity.IDLE);
    }

    public void addActivity(Activity activity, int i, List<Behavior<? super LivingEntity>> behaviors) {
        addActivityInternal(activity, i, behaviors);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void addActivityInternal(Activity activity, int priority, List<Behavior<? super LivingEntity>> behaviors) {
        ImmutableList.Builder<Pair<Integer, ? extends BehaviorControl<? super T>>> entries = ImmutableList.builder();
        for (Behavior<? super LivingEntity> behavior : behaviors) {
            entries.add(Pair.of(priority, (BehaviorControl<? super T>) (BehaviorControl) behavior));
        }
        base.addActivity(activity, entries.build(), Set.of(), Set.of());
    }
}
