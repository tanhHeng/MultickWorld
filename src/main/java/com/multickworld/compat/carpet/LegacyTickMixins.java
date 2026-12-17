package com.multickworld.compat.carpet;

//? if <1.20 {
/*import carpet.CarpetServer;
import carpet.commands.TickCommand;
import carpet.helpers.EntityPlayerActionPack;
import carpet.helpers.TickSpeed;
import carpet.logging.HUDController;
import carpet.network.CarpetClient;
import carpet.network.ServerNetworkHandler;
import carpettisaddition.logging.loggers.tickwarp.DefaultTickWarpInfo;
import carpettisaddition.logging.loggers.tickwarp.MemorizedTickWarpInfo;
import carpettisaddition.logging.loggers.tickwarp.TickWarpHUDLogger;
import carpettisaddition.logging.loggers.tickwarp.TickWarpInfo;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.multickworld.compat.CarpetTickState;
import com.multickworld.social.Presence;
import com.multickworld.world.ChildServer;
import io.netty.buffer.Unpooled;
import java.util.function.BiConsumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerFunctionManager;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// CarpetCompatMixinPlugin rewrites the field accesses after Carpet and TIS have woven their methods.
@Mixin({MinecraftServer.class, ServerFunctionManager.class, DistanceManager.class, ServerChunkCache.class,
        ServerLevel.class, Level.class})
abstract class VanillaTickFieldsMixin {}

@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
abstract class BlockEntityTickFieldsMixin {}

*///?}
//? if <1.19 {
/*@Mixin(value = {TickCommand.class, HUDController.class, carpet.script.CarpetEventServer.class}, remap = false)
*///?} else if <1.20 {
/*@Mixin(value = {TickCommand.class, HUDController.class, carpet.script.external.Carpet.class}, remap = false)
*///?}
//? if <1.20 {
/*abstract class CarpetTickFieldsMixin {}

@Mixin(value = EntityPlayerActionPack.class, remap = false)
abstract class ActionPackTickFieldsMixin {}

@Mixin(value = TickSpeed.class, remap = false)
abstract class LegacyTickFieldsMixin {
    @ModifyExpressionValue(method = "finish_time_warp", at = @At(value = "FIELD",
            target = "Lcarpet/CarpetServer;minecraft_server:Lnet/minecraft/server/MinecraftServer;"))
    private static MinecraftServer multickworld$warpOwner(MinecraftServer main) {
        var child = ChildServer.current();
        return child == null ? main : child;
    }

    @ModifyReturnValue(method = "addTickrateListener", at = @At("RETURN"))
    private static BiConsumer<String, Float> multickworld$bindWriter(BiConsumer<String, Float> writer) {
        var child = ChildServer.current();
        return (mod, rate) -> {
            // Extensions can register before main loads and call the writer from another thread.
            MinecraftServer owner = child == null ? CarpetServer.minecraft_server : child;
            if (owner == null || owner.isSameThread()) writer.accept(mod, rate);
            *///?}
            //? if <1.18 {
            /*else com.multickworld.world.WorldManager.executeIfPossible(owner, () -> writer.accept(mod, rate));
            *///?} else if <1.20 {
            /*else owner.executeIfPossible(() -> writer.accept(mod, rate));
            *///?}
            //? if <1.20 {
        /*};
    }
}

@Mixin(PlayerList.class)
abstract class TickSnapshotMixin {
    // HI makes the client reset its tick state on disconnect. Moves already received HI on this socket.
    @Inject(method = "placeNewPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;sendLevelInfo(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/server/level/ServerLevel;)V"))
    private void multickworld$greetDirectLogin(Connection connection, ServerPlayer player, CallbackInfo ci) {
        if (player.server instanceof ChildServer && !(connection instanceof Presence.FakeConnection)
                && !connection.isMemoryConnection() && !Presence.transferring(connection)) {
            ServerNetworkHandler.onPlayerJoin(player);
        }
    }

    // Unlike later Carpet, 1.4.101 sends tick data only on HELLO, not on level entry.
    @Inject(method = "sendLevelInfo", at = @At("RETURN"))
    private void multickworld$snapshot(ServerPlayer player, ServerLevel level, CallbackInfo ci) {
        var state = CarpetTickState.current();
        var frozen = new CompoundTag();
        frozen.putBoolean("is_paused", state.is_paused);
        frozen.putBoolean("deepFreeze", state.deepFreeze);
        var tag = new CompoundTag();
        tag.put("TickingState", frozen);
        tag.putFloat("TickRate", state.tickrate);
        tag.putInt("TickPlayerActiveTimeout", state.player_active_timeout);
        tag.putBoolean("SuperHotState", state.is_superHot);
        var data = new FriendlyByteBuf(Unpooled.buffer()).writeVarInt(CarpetClient.DATA).writeNbt(tag);
        player.connection.send(new ClientboundCustomPayloadPacket(CarpetClient.CARPET_CHANNEL, data));
    }
}

@Mixin(value = TickWarpHUDLogger.class, remap = false)
abstract class TickWarpHistoryMixin {
    // Both the registered HUD callback and the command tree retain the singleton logger.
    @Unique private static final ThreadLocal<TickWarpInfo> multickworld$live =
            ThreadLocal.withInitial(DefaultTickWarpInfo::new);
    @Unique private static final ThreadLocal<MemorizedTickWarpInfo> multickworld$history =
            ThreadLocal.withInitial(() -> new MemorizedTickWarpInfo(multickworld$live.get()));

    @ModifyExpressionValue(method = {"onHudUpdate", "showTickWarpInfo", "recordTickWarpAdvancer"}, require = 8,
            at = @At(value = "FIELD", target = "Lcarpettisaddition/logging/loggers/tickwarp/TickWarpHUDLogger;realtimeInfo:Lcarpettisaddition/logging/loggers/tickwarp/TickWarpInfo;"))
    private TickWarpInfo multickworld$liveWarp(TickWarpInfo main) {
        return ChildServer.current() == null ? main : multickworld$live.get();
    }

    @ModifyExpressionValue(method = {"showTickWarpInfo", "recordTickWarpAdvancer", "recordTickWarpResult"}, require = 5,
            at = @At(value = "FIELD", target = "Lcarpettisaddition/logging/loggers/tickwarp/TickWarpHUDLogger;historyInfo:Lcarpettisaddition/logging/loggers/tickwarp/MemorizedTickWarpInfo;"))
    private MemorizedTickWarpInfo multickworld$warpHistory(MemorizedTickWarpInfo main) {
        return ChildServer.current() == null ? main : multickworld$history.get();
    }
}
*///?}
