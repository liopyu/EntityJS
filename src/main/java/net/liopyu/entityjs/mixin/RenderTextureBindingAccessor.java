package net.liopyu.entityjs.mixin;

import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.function.Supplier;

@Mixin(targets = "net.minecraft.client.renderer.rendertype.RenderSetup$TextureBinding")
public interface RenderTextureBindingAccessor {
    @Accessor("location")
    Identifier entityjs$getLocation();
    @Accessor("sampler")
    Supplier<GpuSampler> entityjs$getSampler();
}