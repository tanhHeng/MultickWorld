package com.multickworld.world.mixin;

import com.multickworld.world.ChildServer;
//? if >=1.21.2 {
import java.util.List;
import net.minecraft.core.Registry;
//?} else {
/*import java.util.concurrent.Executor;
*///?}
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.MinecraftServer;
//? if >=1.21.2 {
import net.minecraft.server.RegistryLayer;
//?}
//? if >=1.18 {
import net.minecraft.server.ReloadableServerResources;
//?} else {
/*import net.minecraft.server.ServerResources;
*///?}
//? if >=1.21.2 {
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagLoader;
//?} else {
/*import net.minecraft.server.players.GameProfileCache;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
    //? if >=1.21.2 {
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
            ((ReloadableServerResourcesAccessor) resources).multickworld$postponedTags().forEach(Registry.PendingTags::apply);
        } else {
            resources.updateStaticRegistryTags();
        }
    }
    //?} else {
    /*@Redirect(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/GameProfileCache;setExecutor(Ljava/util/concurrent/Executor;)V"))
    private void multickworld$setExecutor(GameProfileCache cache, Executor executor) {
        if (!((Object) this instanceof ChildServer)) cache.setExecutor(executor);
    }
    *///?}
    //? if >=1.18 && <1.21.2 {
    /*@Redirect(method = "runServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/GameProfileCache;clearExecutor()V"))
    private void multickworld$clearExecutor(GameProfileCache cache) {
        if (!((Object) this instanceof ChildServer)) cache.clearExecutor();
    }
    *///?}

    //? if >=1.20.5 <1.21.2 {
    /*@Redirect(method = "method_29440", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/ReloadableServerResources;updateRegistryTags()V"))
    private void multickworld$applyTags(ReloadableServerResources resources) {
        if ((Object) this instanceof ChildServer) ChildServer.bindOwnedTags(resources, resources.fullRegistries().get());
        else resources.updateRegistryTags();
    }
    *///?} else if <1.18 {
    /*@Redirect(method = "method_29440", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/ServerResources;updateGlobals()V"))
    private void multickworld$applyTags(ServerResources resources) {
        if (!((Object) this instanceof ChildServer)) resources.updateGlobals();
    }
    *///?} else if <1.20.5 {
    /*@Redirect(method = "method_29440", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/ReloadableServerResources;updateRegistryTags(Lnet/minecraft/core/RegistryAccess;)V"))
    private void multickworld$applyTags(ReloadableServerResources resources, RegistryAccess registries) {
        if ((Object) this instanceof ChildServer) ChildServer.bindOwnedTags(resources, registries);
        else resources.updateRegistryTags(registries);
    }
    *///?}

    @Redirect(method = "method_29437", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;isDedicatedServer()Z"))
    private boolean multickworld$useDedicatedCommands(MinecraftServer server) {
        return server instanceof ChildServer || server.isDedicatedServer();
    }
}
