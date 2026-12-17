package com.multickworld.compat.carpet;

//? if >=1.19 && <1.20.2 {
/*import carpet.CarpetServer;
import carpet.network.ServerNetworkHandler;
import carpet.patches.TickSyncedBorderExtent;
import com.multickworld.world.ChildServer;
import java.util.Iterator;
import java.util.Set;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}
//? if >=1.20 && <1.20.2 {
/*import carpet.helpers.ServerTickRateManager;
import carpet.helpers.TickSpeed;

@SuppressWarnings("removal")
@Mixin(value = TickSpeed.class, remap = false)
abstract class TickSpeedMixin {
    @Redirect(method = "gTRM", at = @At(value = "FIELD", target = "Lcarpet/CarpetServer;minecraft_server:Lnet/minecraft/server/MinecraftServer;"), require = 2)
    private static MinecraftServer multickworld$current() {
        var child = ChildServer.current();
        return child == null ? CarpetServer.minecraft_server : child;
    }
}

@Mixin(value = ServerTickRateManager.class, remap = false)
abstract class ServerTickRateManagerMixin {
    @Shadow private MinecraftServer server;

    @Redirect(method = "finishTickWarp", at = @At(value = "FIELD", target = "Lcarpet/CarpetServer;minecraft_server:Lnet/minecraft/server/MinecraftServer;"))
    private MinecraftServer multickworld$warpOwner() {
        return server;
    }
}
*///?}

//? if >=1.19 && <1.20.2 {
/*@Mixin(value = TickSyncedBorderExtent.class, remap = false)
abstract class TickSyncedBorderMixin {
    @Redirect(method = "getLerpRemainingTime", at = @At(value = "FIELD", target = "Lcarpet/CarpetServer;minecraft_server:Lnet/minecraft/server/MinecraftServer;"))
    private MinecraftServer multickworld$current() {
        var child = ChildServer.current();
        return child == null ? CarpetServer.minecraft_server : child;
    }
}

@Mixin(value = ServerNetworkHandler.class, remap = false)
abstract class ServerNetworkHandlerMixin {
    @Inject(method = "onHello", at = @At("HEAD"), cancellable = true)
    private static void multickworld$mainOnly(ServerPlayer player, FriendlyByteBuf data, CallbackInfo ci) {
        if (player.server instanceof ChildServer) ci.cancel();
    }

    @Redirect(method = {"updateTickSpeedToConnectedPlayers", "updateFrozenStateToConnectedPlayers",
            "updateSuperHotStateToConnectedPlayers", "updateTickPlayerActiveTimeoutToConnectedPlayers"},
            at = @At(value = "INVOKE", target = "Ljava/util/Set;iterator()Ljava/util/Iterator;"), require = 4)
    *///?}
    //? if >=1.19 && <1.20 {
    /*private static Iterator<ServerPlayer> multickworld$recipients(Set<ServerPlayer> registered) {
        var child = ChildServer.current();
        return child == null ? registered.iterator() : child.getPlayerList().getPlayers().iterator();
    *///?} else if >=1.20 && <1.20.2 {
    /*private static Iterator<ServerPlayer> multickworld$recipients(Set<ServerPlayer> registered, MinecraftServer server) {
        return server instanceof ChildServer ? server.getPlayerList().getPlayers().iterator() : registered.iterator();
    *///?}
//? if >=1.19 && <1.20.2 {
    /*}
}

// Carpet omits superHot from its initial level snapshot.
@Mixin(targets = "carpet.network.ServerNetworkHandler$DataBuilder", remap = false)
abstract class TickDataMixin {
    *///?}
    //? if >=1.20 && <1.20.2 {
    /*@Shadow private MinecraftServer server;
    *///?}
    //? if >=1.19 && <1.20.2 {
    /*@Shadow private net.minecraft.nbt.CompoundTag tag;

    @Inject(method = "build", at = @At("HEAD"))
    private void multickworld$includeSuperHot(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<FriendlyByteBuf> result) {
        if (tag.contains("TickRate") && tag.contains("TickingState")) {
            *///?}
            //? if >=1.19 && <1.20 {
            /*tag.putBoolean("SuperHotState", com.multickworld.compat.CarpetTickState.current().is_superHot);
            *///?} else if >=1.19 && <1.20.2 {
            /*tag.putBoolean("SuperHotState", ((carpet.fakes.MinecraftServerInterface) server).getTickRateManager().isSuperHot());
            *///?}
//? if >=1.19 && <1.20.2 {
        /*}
    }
}
*///?}
