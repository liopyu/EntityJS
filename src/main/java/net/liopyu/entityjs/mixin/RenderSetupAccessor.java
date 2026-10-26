package net.liopyu.entityjs.mixin;

import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.Map;

@Mixin(RenderSetup.class)
public interface RenderSetupAccessor {
    @Accessor("textures")
    Map<String, ?> entityjs$getTextures();
    @Accessor("textureTransform")
    TextureTransform entityjs$getTextureTransform();
    @Accessor("outputTarget")
    OutputTarget entityjs$getOutputTarget();
    @Accessor("outlineProperty")
    RenderSetup.OutlineProperty entityjs$getOutlineProperty();
    @Accessor("useLightmap")
    boolean entityjs$usesLightmap();
    @Accessor("useOverlay")
    boolean entityjs$usesOverlay();
    @Accessor("affectsCrumbling")
    boolean entityjs$affectsCrumbling();
    @Accessor("sortOnUpload")
    boolean entityjs$sortsOnUpload();
    @Accessor("bufferSize")
    int entityjs$getBufferSize();
    @Accessor("layeringTransform")
    LayeringTransform entityjs$getLayeringTransform();
}