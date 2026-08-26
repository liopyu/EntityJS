package net.liopyu.entityjs.entities.nonliving.entityjs;


import net.liopyu.entityjs.builders.misc.CustomEntityJSBuilder;
import net.liopyu.entityjs.entities.living.entityjs.IAnimatableJSCustom;
import net.liopyu.entityjs.util.EntityJSUtils;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.util.GeckoLibUtil;

public class WrappedNonLivingAnimatableEntity extends Entity implements IAnimatableJSCustom {
    private final Entity originalEntity;
    private final CustomEntityJSBuilder builder;
    private final AnimatableInstanceCache animatableCache;

    public WrappedNonLivingAnimatableEntity(Entity originalEntity, CustomEntityJSBuilder builder) {
        super((EntityType<? extends Entity>) originalEntity.getType(), originalEntity.level());
        this.originalEntity = originalEntity;
        this.builder = builder;
        this.animatableCache = GeckoLibUtil.createInstanceCache(this);
    }

    @Override
    public int getId() {
        return originalEntity.getId();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return originalEntity.hurtServer(level, source, amount);
    }


    public Entity getOriginalEntity() {
        return originalEntity;
    }

    public WrappedNonLivingAnimatableEntity syncFromOriginal() {
        this.tickCount = originalEntity.tickCount;
        this.setPos(originalEntity.getX(), originalEntity.getY(), originalEntity.getZ());
        this.xo = originalEntity.xo;
        this.yo = originalEntity.yo;
        this.zo = originalEntity.zo;
        this.setXRot(originalEntity.getXRot());
        this.setYRot(originalEntity.getYRot());
        this.xRotO = originalEntity.xRotO;
        this.yRotO = originalEntity.yRotO;
        return this;
    }

    public int getTickCount() {
        return this.getOriginalEntity().tickCount;
    }

    @Override
    public double getTick(Object entity) {
        return originalEntity.tickCount;
    }

    @Override
    public CustomEntityJSBuilder getBuilder() {
        return builder != null ? builder : EntityJSUtils.getEntityBuilder(this.getType());
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animatableCache;
    }
}
