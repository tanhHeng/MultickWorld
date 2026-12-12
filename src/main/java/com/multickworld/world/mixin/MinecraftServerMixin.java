package com.multickworld.world.mixin;

import com.multickworld.world.ChildServer;
import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
    @Redirect(method = "method_29437", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/tags/TagLoader;loadTagsForExistingRegistries(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/core/RegistryAccess;)Ljava/util/List;"))
    private List<Registry.PendingTags<?>> multickworld$prepareChildOwnedTags(ResourceManager resources, RegistryAccess registries) {
        if ((Object) this instanceof ChildServer child) {
            return TagLoader.loadTagsForExistingRegistries(resources, child.registries().getAccessFrom(RegistryLayer.WORLDGEN));
        }
        return TagLoader.loadTagsForExistingRegistries(resources, registries);
    }

    @Redirect(method = "method_29440", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/ReloadableServerResources;updateStaticRegistryTags()V"))
    private void multickworld$applyTags(ReloadableServerResources resources) {
        if ((Object) this instanceof ChildServer) {
            // The child's postponed tags exclude RegistryLayer.STATIC.
            resources.postponedTags.forEach(Registry.PendingTags::apply);
        } else {
            resources.updateStaticRegistryTags();
        }
    }

    @Redirect(method = "method_29437", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;isDedicatedServer()Z"))
    private boolean multickworld$useDedicatedCommands(MinecraftServer server) {
        return server instanceof ChildServer || server.isDedicatedServer();
    }
}
