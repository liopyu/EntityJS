package net.liopyu.entityjs.builders.nonliving.entityjs;

import net.liopyu.entityjs.util.BooleanCallback;

import dev.latvian.mods.kubejs.registry.AdditionalObjectRegistry;
import dev.latvian.mods.kubejs.typings.Info;
import net.liopyu.entityjs.builders.nonliving.BaseEntityBuilder;
import net.liopyu.entityjs.builders.nonliving.BaseNonAnimatableEntityBuilder;
import net.liopyu.entityjs.builders.nonliving.EntityTypeBuilder;
import net.liopyu.entityjs.builders.nonliving.NonAnimatableEntityTypeBuilder;
import net.liopyu.entityjs.entities.nonliving.entityjs.IAnimatableJSNL;
import net.liopyu.entityjs.entities.nonliving.entityjs.IProjectileEntityJS;
import net.liopyu.entityjs.item.ProjectileItemBuilder;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.liopyu.entityjs.util.overrides.CallbackInvoker;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

public abstract class ProjectileEntityBuilder<T extends Entity & IProjectileEntityJS> extends BaseNonAnimatableEntityBuilder<T> {
    public transient Function<T, Object> textureLocation;
    public static final List<ProjectileEntityBuilder<?>> thisList = new ArrayList<>();
    public transient Consumer<ContextUtils.ProjectileEntityHitContext> onHitEntity;
    public transient Consumer<ContextUtils.ProjectileBlockHitContext> onHitBlock;
    public transient BooleanCallback<Entity> canHitEntity;
    public transient Float pX;
    public transient Float pY;
    public transient Float pZ;
    public transient Float vX;
    public transient Float vY;
    public transient Float vZ;
    public transient Consumer<ContextUtils.CollidingProjectileEntityContext> onEntityCollision;
    public boolean canShootFromDispenser = true;
    public transient ProjectileItemBuilder item;
    public transient boolean noItem;

    public ProjectileEntityBuilder(Identifier i) {
        super(i);
        textureLocation = t -> t.getProjectileBuilder().newID("textures/entity/projectiles/", ".png");
        thisList.add(this);
        this.item = (ProjectileItemBuilder) new ProjectileItemBuilder(id, this)
                .canThrow(true)
                .texture(i.getNamespace() + ":item/" + i.getPath());
    }

    @Info(value = "Sets whether or not the projectile can be shot from dispenser blocks, if noItem is set to true this will not register DispenserBehavior.")
    public ProjectileEntityBuilder<T> setCanShootFromDispenser(boolean canShootFromDispenser) {
        this.canShootFromDispenser = canShootFromDispenser;
        return this;
    }

    @Info(value = "Indicates that no projectile item should be created for this entity type")
    public ProjectileEntityBuilder<T> noItem() {
        this.noItem = true;
        return this;
    }

    @Info(value = "Creates the arrow item for this entity type")
    public ProjectileEntityBuilder<T> item(Consumer<ProjectileItemBuilder> item) {
        this.item = new ProjectileItemBuilder(id, this);
        item.accept(this.item);
        return this;
    }

    @Override
    public void createAdditionalObjects(AdditionalObjectRegistry registry) {
        if (!noItem) {
            registry.add(Registries.ITEM, item);
        }
    }

    @Override
    public EntityType<T> createObject() {
        return new NonAnimatableEntityTypeBuilder<>(this).get();
    }

    //Throwable Projectile Overrides
    @Info(value = """
            Sets the scale for rendering the projectile entity.
            
            @param pX The X-axis scale.
            
            @param pY The Y-axis scale.
            
            @param pZ The Z-axis scale.
            
            Example usage:
            ```javascript
            projectileEntityBuilder.renderScale(1.5, 1.5, 1.5);
            ```
            """)
    public ProjectileEntityBuilder<T> renderScale(Float pX, Float pY, Float pZ) {
        this.pX = pX;
        this.pY = pY;
        this.pZ = pZ;
        return this;
    }


    @Info(value = """
            Sets the offset for rendering the projectile entity.
            
            @param vX The X-axis offset.
            
            @param vY The Y-axis offset.
            
            @param vZ The Z-axis offset.
            
            Example usage:
            ```javascript
            projectileEntityBuilder.renderOffset(0.5, 1.0, -0.5);
            ```
            """)
    public ProjectileEntityBuilder<T> renderOffset(Float vX, Float vY, Float vZ) {
        this.vX = vX;
        this.vY = vY;
        this.vZ = vZ;
        return this;
    }

    @Info(value = """
            Sets a function to determine the texture resource for the entity.
            The provided Function accepts a parameter of type T (the entity),
            allowing changing the texture based on information about the entity.
            The default behavior returns <namespace>:textures/entity/projectiles/<path>.png.
            
            Example usage:
            ```javascript
            projectileBuilder.textureResource(entity => {
                // Define logic to determine the texture resource for the entity
                // Use information about the entity provided by the context.
                return // Some Identifier representing the texture resource;
            });
            ```
            """)
    public ProjectileEntityBuilder<T> textureLocation(Function<T, Object> function) {
        var wrappedFunction = CallbackInvoker.wrapFunction(function);
        textureLocation = entity -> {
            Object obj = wrappedFunction.apply(entity);
            if (obj instanceof String) {
                return Identifier.parse((String) obj);
            } else if (obj instanceof Identifier) {
                return (Identifier) obj;
            } else {
                EntityJSHelperClass.logErrorMessageOnce("Invalid texture resource in projectile builder: " + obj + "Defaulting to " + entity.getProjectileBuilder().newID("textures/entity/projectiles/", ".png"));
                return entity.getProjectileBuilder().newID("textures/entity/projectiles/", ".png");
            }
        };
        return this;
    }

    //Projectile Overrides

    @Info(value = """
            Sets a callback function to be executed when the projectile
            collides with an entity.
            
            Example usage:
            ```javascript
            arrowEntityBuilder.onEntityCollision(context => {
                let { entity, target } = context
                console.log(entity)
            });
            ```
            """)
    public ProjectileEntityBuilder<T> onEntityCollision(Consumer<ContextUtils.CollidingProjectileEntityContext> consumer) {
        onEntityCollision = consumer;
        return this;
    }

    @Info(value = """
            Sets a callback function to be executed when the projectile hits an entity.
            The provided Consumer accepts a {@link ContextUtils.ProjectileEntityHitContext} parameter,
            representing the context of the projectile's interaction with a specific entity.
            
            Example usage:
            ```javascript
            projectileBuilder.onHitEntity(context -> {
                // Custom logic to handle the projectile hitting an entity.
                // Access information about the entity and projectile using the provided context.
            });
            ```
            """)
    public ProjectileEntityBuilder<T> onHitEntity(Consumer<ContextUtils.ProjectileEntityHitContext> consumer) {
        onHitEntity = consumer;
        return this;
    }


    @Info(value = """
            Sets a callback function to be executed when the projectile hits a block.
            The provided Consumer accepts a {@link ContextUtils.ProjectileBlockHitContext} parameter,
            representing the context of the projectile's interaction with a specific block.
            
            Example usage:
            ```javascript
            projectileBuilder.onHitBlock(context -> {
                // Custom logic to handle the projectile hitting a block.
                // Access information about the block and projectile using the provided context.
            });
            ```
            """)
    public ProjectileEntityBuilder<T> onHitBlock(Consumer<ContextUtils.ProjectileBlockHitContext> consumer) {
        onHitBlock = consumer;
        return this;
    }

    @Info(value = """
            Sets a function to determine if the projectile entity can hit a specific entity.
            
            @param canHitEntity The predicate to check if the arrow can hit the entity.
            
            Example usage:
            ```javascript
            projectileEntityBuilder.canHitEntity(entity -> {
                // Custom logic to determine if the projectile can hit the specified entity
                // Return true if the arrow can hit, false otherwise.
            });
            ```
            """)
    public ProjectileEntityBuilder<T> canHitEntity(BooleanCallback<Entity> function) {
        canHitEntity = function;
        return this;
    }


}