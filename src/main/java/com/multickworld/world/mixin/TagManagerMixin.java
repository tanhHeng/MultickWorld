package com.multickworld.world.mixin;

//? if <1.18 {
/*import com.multickworld.world.ChildServer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.tags.SerializationTags;
import net.minecraft.tags.TagContainer;
import net.minecraft.tags.TagManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(TagManager.class)
abstract class TagManagerMixin {
    @Shadow @Final private RegistryAccess registryAccess;

    @Redirect(method = "method_33182", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/tags/SerializationTags;bind(Lnet/minecraft/tags/TagContainer;)V"))
    private void multickworld$bindTags(TagContainer tags) {
        if (ChildServer.ownsRegistries(registryAccess)) ChildServer.rememberTags(registryAccess, tags);
        else SerializationTags.bind(tags);
    }
}
*///?}
