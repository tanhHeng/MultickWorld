package com.multickworld.jvm;

import com.multickworld.world.WorldManager;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.IpBanListEntry;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.players.ServerOpList;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.server.players.StoredUserEntry;
import net.minecraft.server.players.StoredUserList;
import net.minecraft.server.players.UserBanListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StoredUserList.class)
abstract class StoredUserListMixin {
    @Inject(method = "add", at = @At("RETURN"))
    private void multickworld$added(StoredUserEntry<?> entry, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) return;
        WorldManager worlds = WorldManager.get();
        if (worlds == null || !worlds.main().isSameThread()) return;
        PlayerList admin = worlds.main().getPlayerList();
        if ((Object) this == admin.getOps() && entry instanceof ServerOpListEntry op) {
            multickworld$otherRosters(worlds, list -> multickworld$refresh(list, op.getUser().id()));
        } else if ((Object) this == admin.getBans() && entry instanceof UserBanListEntry ban) {
            UUID target = ban.getUser().id();
            Component reason = Component.translatable("multiplayer.disconnect.banned");
            multickworld$otherRosters(worlds, list -> {
                ServerPlayer player = list.getPlayer(target);
                if (player != null) player.connection.disconnect(reason);
            });
        } else if ((Object) this == admin.getIpBans() && entry instanceof IpBanListEntry ban) {
            String address = ban.getUser();
            Component reason = Component.translatable("multiplayer.disconnect.ip_banned");
            multickworld$otherRosters(worlds, list -> {
                for (ServerPlayer player : list.getPlayersWithAddress(address)) player.connection.disconnect(reason);
            });
        }
    }

    @Inject(method = "remove(Ljava/lang/Object;)Z", at = @At("RETURN"))
    private void multickworld$removed(Object user, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() || !((Object) this instanceof ServerOpList)) return;
        WorldManager worlds = WorldManager.get();
        if (worlds == null || !worlds.main().isSameThread() || (Object) this != worlds.main().getPlayerList().getOps()) return;
        UUID target = ((NameAndId) user).id();
        multickworld$otherRosters(worlds, list -> multickworld$refresh(list, target));
    }

    @Unique
    private static void multickworld$refresh(PlayerList list, UUID target) {
        ServerPlayer player = list.getPlayer(target);
        if (player != null) list.sendPlayerPermissionLevel(player);
    }

    @Unique
    private static void multickworld$otherRosters(WorldManager worlds, Consumer<PlayerList> effect) {
        for (var world : worlds.running()) {
            if (world == worlds.main()) continue;
            world.execute(() -> {
                if (world.isSameThread()) effect.accept(world.getPlayerList());
            });
        }
    }
}
