package com.multickworld.world.mixin;

//? if <1.18 {
/*import com.multickworld.world.ChildServer;
import net.fabricmc.fabric.impl.tag.extension.TagFactoryImpl;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.SerializationTags;
import net.minecraft.tags.StaticTagHelper;
import net.minecraft.tags.TagContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(TagFactoryImpl.class)
abstract class TagFactoryImplMixin {
    // Fabric adds dynamic groups after vanilla's tag load, both at registry decode and on reload.
    @Redirect(method = "loadDynamicRegistryTags", remap = false, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/tags/SerializationTags;getInstance()Lnet/minecraft/tags/TagContainer;"))
    private static TagContainer multickworld$localTags(RegistryAccess registries, ResourceManager resources) {
        return ChildServer.ownsRegistries(registries) ? ChildServer.childTags(registries) : SerializationTags.getInstance();
    }

    @Redirect(method = "loadDynamicRegistryTags", remap = false, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/tags/StaticTagHelper;reset(Lnet/minecraft/tags/TagContainer;)V"))
    private static void multickworld$resetMainTags(StaticTagHelper<?> helper, TagContainer tags,
            RegistryAccess registries, ResourceManager resources) {
        if (!ChildServer.ownsRegistries(registries)) helper.reset(tags);
    }
}
*///?}
