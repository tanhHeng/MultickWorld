package com.multickworld.world.mixin;

import com.multickworld.world.ChildServer;
//? if >=1.21.2 {
import java.util.List;
import net.minecraft.core.Registry;
//?} else {
/*import java.util.concurrent.Executor;
*///?}
//? if >=1.21 <1.21.2 {
/*import java.util.function.BooleanSupplier;
import net.minecraft.Util;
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
//? if >=1.21 <1.21.2 {
/*import net.minecraft.util.TimeUtil;
*///?}
import org.spongepowered.asm.mixin.Mixin;
//? if >=1.21 <1.21.2 {
/*import org.spongepowered.asm.mixin.Shadow;
*///?}
import org.spongepowered.asm.mixin.injection.At;
//? if >=1.21 <1.21.2 {
/*import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
*///?}
import org.spongepowered.asm.mixin.injection.Redirect;
//? if >=1.21 <1.21.2 {
/*import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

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

    //? if >=1.21 <1.21.2 {
    /*@Shadow private long nextTickTimeNanos;

    // Vanilla's rounds are unlimited, and the unload of a chunk still being generated re-queues itself at once, so a round
    // could last forever. Generation only continues between rounds: limit each round, then give generation a fresh window.
    @ModifyArg(method = "stopServer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerChunkCache;tick(Ljava/util/function/BooleanSupplier;Z)V"))
    private BooleanSupplier multickworld$limitUnloading(BooleanSupplier unlimited) {
        return (Object) this instanceof ChildServer ? () -> Util.getNanos() < nextTickTimeNanos : unlimited;
    }

    @Inject(method = "stopServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;waitUntilNextTick()V"))
    private void multickworld$renewWindow(CallbackInfo ci) {
        if ((Object) this instanceof ChildServer) nextTickTimeNanos = Util.getNanos() + TimeUtil.NANOSECONDS_PER_MILLISECOND;
    }
    *///?}

    @Redirect(method = "method_29437", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;isDedicatedServer()Z"))
    private boolean multickworld$useDedicatedCommands(MinecraftServer server) {
        return server instanceof ChildServer || server.isDedicatedServer();
    }
}
