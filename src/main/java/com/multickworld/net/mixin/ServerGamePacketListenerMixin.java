package com.multickworld.net.mixin;

import com.multickworld.net.Handoff;
import com.multickworld.social.Presence;
import java.util.concurrent.CompletableFuture;
import net.minecraft.network.Connection;
//? if >=1.20.5 {
import net.minecraft.network.DisconnectionDetails;
//?}
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.game.ServerboundConfigurationAcknowledgedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
//? if >=1.21.2 {
import net.minecraft.util.Util;
//?} else {
/*import net.minecraft.Util;
import net.minecraft.server.TickTask;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerMixin extends ServerCommonPacketListenerImpl implements Handoff.PlayListener {
    @Shadow public ServerPlayer player;
    @Shadow public abstract void switchToConfig();
    @Unique private volatile MinecraftServer multickworld$destination;
    @Unique private CompletableFuture<Void> multickworld$moved;
    @Unique private long multickworld$deadline;

    private ServerGamePacketListenerMixin(MinecraftServer server, Connection connection, CommonListenerCookie cookie) {
        super(server, connection, cookie);
    }

    @Override
    public CompletableFuture<Void> multickworld$moveTo(MinecraftServer destination) {
        multickworld$destination = destination;
        multickworld$moved = new CompletableFuture<>();
        multickworld$deadline = Util.getMillis() + 15_000;
        switchToConfig();
        return multickworld$moved;
    }

    @Inject(method = "handleConfigurationAcknowledged", at = @At("HEAD"), cancellable = true)
    private void multickworld$handoff(ServerboundConfigurationAcknowledgedPacket packet, CallbackInfo ci) {
        MinecraftServer destination = multickworld$destination;
        if (destination == null) return;
        //? if <1.20.5 {
        /*connection.suspendInboundAfterProtocolChange();
        *///?}
        //? if >=1.21.2 {
        PacketUtils.ensureRunningOnSameThread(packet, (ServerGamePacketListenerImpl) (Object) this, server.packetProcessor());
        //?} else {
        /*PacketUtils.ensureRunningOnSameThread(packet, (ServerGamePacketListenerImpl) (Object) this, server);
        *///?}
        ci.cancel();
        if (Util.getMillis() >= multickworld$deadline) {
            multickworld$timeout();
            return;
        }
        var cookie = createCookie(player.clientInformation());
        server.getConnection().getConnections().remove(connection);
        try {
            Handoff.claimAfterMove(destination, connection, cookie);
        } finally {
            multickworld$moved.complete(null);
        }
    }

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void multickworld$stopPlayTicks(CallbackInfo ci) {
        if (multickworld$destination == null) return;
        ci.cancel();
        if (Util.getMillis() >= multickworld$deadline) {
            // Close after Connection.tick, so the list removes the socket before dispatching onDisconnect.
            //? if >=1.21.2 {
            server.schedule(server.wrapRunnable(this::multickworld$timeout));
            //?} else {
            /*server.tell(new TickTask(server.getTickCount(), this::multickworld$timeout));
            *///?}
        }
    }

    @Unique
    private void multickworld$timeout() {
        connection.disconnect(Component.translatable("disconnect.timeout"));
    }

    @Redirect(method = "removePlayerFromWorld", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private void multickworld$captureLeave(PlayerList list, Component message, boolean overlay) {
        Presence.rememberLeave(connection, message);
    }

    @Inject(method = "switchToConfig", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/server/network/ServerGamePacketListenerImpl;removePlayerFromWorld()V"))
    private void multickworld$markInTransit(CallbackInfo ci) {
        Presence.moving(connection);
    }

    @Inject(method = "removePlayerFromWorld", at = @At("HEAD"), cancellable = true)
    private void multickworld$removeOnlyOnce(CallbackInfo ci) {
        if (multickworld$destination != null && player.isRemoved()) ci.cancel();
    }

    @Inject(method = "onDisconnect", at = @At("RETURN"))
    //? if >=1.20.5 {
    private void multickworld$finishDisconnectedMove(DisconnectionDetails details, CallbackInfo ci) {
    //?} else {
    /*private void multickworld$finishDisconnectedMove(Component reason, CallbackInfo ci) {
    *///?}
        if (multickworld$moved != null) multickworld$moved.complete(null);
    }

    //? if >=1.20.5 {
    @ModifyArg(method = "tryHandleChat", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;execute(Ljava/lang/Runnable;)V"))
    //?} else {
    /*@ModifyArg(method = {"handleChat", "handleChatCommand"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/MinecraftServer;submit(Ljava/lang/Runnable;)Ljava/util/concurrent/CompletableFuture;"))
    *///?}
    private Runnable multickworld$discardOldChatAndCommands(Runnable task) {
        return () -> {
            if (multickworld$destination == null) task.run();
        };
    }
}
