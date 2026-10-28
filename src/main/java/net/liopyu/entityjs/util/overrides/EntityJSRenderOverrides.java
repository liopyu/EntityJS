package net.liopyu.entityjs.util.overrides;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.liopyu.entityjs.builders.modification.ModifyEntityBuilder;
import net.liopyu.entityjs.mixin.RenderSetupAccessor;
import net.liopyu.entityjs.mixin.RenderTextureBindingAccessor;
import net.liopyu.entityjs.mixin.RenderTypeAccessor;
import net.liopyu.entityjs.util.ContextUtils;
import net.liopyu.entityjs.util.EntityJSHelperClass;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.Map;
import java.util.WeakHashMap;

public final class EntityJSRenderOverrides {
    private static final Map<EntityRenderState, Entity> ENTITIES = new WeakHashMap<>();
    private static final Cache<TextureKey, RenderType> TEXTURES = CacheBuilder.newBuilder().maximumSize(512).build();

    private EntityJSRenderOverrides() {
    }

    public static void capture(EntityRenderState state, Entity entity) {
        ENTITIES.put(state, entity);
    }

    public static Entity entity(EntityRenderState state) {
        return ENTITIES.get(state);
    }

    public static Identifier texture(RenderType type) {
        if (type == null) return null;
        RenderSetupAccessor setup = (RenderSetupAccessor) (Object) ((RenderTypeAccessor) type).entityjs$getSetup();
        Object binding = setup.entityjs$getTextures().get("Sampler0");
        return binding == null ? null : ((RenderTextureBindingAccessor) binding).entityjs$getLocation();
    }

    public static RenderType withTexture(RenderType type, Identifier texture) {
        if (type == null || texture.equals(texture(type))) return type;
        RenderSetupAccessor source = (RenderSetupAccessor) (Object) ((RenderTypeAccessor) type).entityjs$getSetup();
        if (!source.entityjs$getTextures().containsKey("Sampler0")) return type;
        TextureKey key = new TextureKey(type, texture);
        RenderType cached = TEXTURES.getIfPresent(key);
        if (cached != null) return cached;
        RenderSetupAccessor setup = (RenderSetupAccessor) (Object) ((RenderTypeAccessor) type).entityjs$getSetup();
        RenderSetup.RenderSetupBuilder builder = RenderSetup.builder(type.pipeline())
                .bufferSize(setup.entityjs$getBufferSize())
                .setLayeringTransform(setup.entityjs$getLayeringTransform())
                .setOutputTarget(setup.entityjs$getOutputTarget())
                .setTextureTransform(setup.entityjs$getTextureTransform())
                .setOutline(setup.entityjs$getOutlineProperty());
        if (setup.entityjs$usesLightmap()) builder.useLightmap();
        if (setup.entityjs$usesOverlay()) builder.useOverlay();
        if (setup.entityjs$affectsCrumbling()) builder.affectsCrumbling();
        if (setup.entityjs$sortsOnUpload()) builder.sortOnUpload();
        setup.entityjs$getTextures().forEach((name, value) -> {
            RenderTextureBindingAccessor binding = (RenderTextureBindingAccessor) value;
            builder.withTexture(name, name.equals("Sampler0") ? texture : binding.entityjs$getLocation(), binding.entityjs$getSampler());
        });
        RenderType replacement = RenderType.create("entityjs_texture_override", builder.createRenderSetup());
        TEXTURES.put(key, replacement);
        return replacement;
    }

    public static RenderType apply(Entity entity, EntityRenderer<?, ?> renderer, EntityModel<?> model,
                                   EntityRenderState state, ModifyEntityBuilder builder, Identifier texture, RenderType vanilla) {
        if (builder.setTextureLocation != null && builder.setRenderType != null) {
            EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: You may not set both setRenderType and setTextureLocation for " + entity.getType() + ".");
            return vanilla;
        }
        ContextUtils.RendererModelContext context = new ContextUtils.RendererModelContext(entity, renderer, model, state, texture, vanilla);
        CallbackInfoReturnable<RenderType> cir = new CallbackInfoReturnable<>("getRenderType", true, vanilla);
        try {
            if (builder.setTextureLocation != null) {
                Object value = CallbackUtils.with("setTextureLocation", cir, () -> texture,
                        () -> builder.setTextureLocation.apply(context));
                if (value == null) return vanilla;
                Object converted = EntityJSHelperClass.convertObjectToDesired(value, "resourcelocation");
                if (converted instanceof Identifier replacement) return withTexture(vanilla, replacement);
                EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid setTextureLocation value for " + entity.getType() + ": " + value);
            } else if (builder.setRenderType != null) {
                Object value = CallbackUtils.with("setRenderType", cir, () -> vanilla,
                        () -> builder.setRenderType.apply(context));
                if (value == null) return vanilla;
                RenderType converted = EntityJSHelperClass.convertToRenderType(value, vanilla);
                if (converted != null) return converted;
                EntityJSHelperClass.logErrorMessageOnce("[EntityJS]: Invalid setRenderType value for " + entity.getType() + ": " + value);
            }
        } catch (Throwable failure) {
            EntityJSHelperClass.logErrorMessageOnceCatchable("[EntityJS]: Error applying render override for " + entity.getType() + ".", failure);
        }
        return vanilla;
    }

    private record TextureKey(RenderType type, Identifier texture) {}
}