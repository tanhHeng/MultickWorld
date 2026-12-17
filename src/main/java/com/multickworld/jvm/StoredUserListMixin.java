package com.multickworld.jvm;

import com.multickworld.world.WorldManager;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.IpBanListEntry;
//? if >=1.21.2 {
import net.minecraft.server.players.NameAndId;
//?} else {
/*import com.mojang.authlib.GameProfile;
*///?}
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
//? if >=1.21.2 {
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?} else {
/*import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

@Mixin(StoredUserList.class)
abstract class StoredUserListMixin {
    @Inject(method = "add", at = @At("RETURN"))
    //? if >=1.21.2 {
    private void multickworld$added(StoredUserEntry<?> entry, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) return;
    //?} else {
    /*private void multickworld$added(StoredUserEntry<?> entry, CallbackInfo ci) {
    *///?}
        WorldManager worlds = WorldManager.get();
        if (worlds == null || !worlds.main().isSameThread()) return;
        PlayerList admin = worlds.main().getPlayerList();
        if ((Object) this == admin.getOps() && entry instanceof ServerOpListEntry op) {
            //? if >=1.21.2 {
            multickworld$otherRosters(worlds, list -> multickworld$refresh(list, op.getUser().id()));
            //?} else {
            /*multickworld$otherRosters(worlds, list -> multickworld$refresh(list, op.getUser().getId()));
            *///?}
        } else if ((Object) this == admin.getBans() && entry instanceof UserBanListEntry ban) {
            //? if >=1.21.2 {
            UUID target = ban.getUser().id();
            //?} else {
            /*UUID target = ban.getUser().getId();
            *///?}
            //? if >=1.19 {
            Component reason = Component.translatable("multiplayer.disconnect.banned");
            //?} else {
            /*Component reason = new net.minecraft.network.chat.TranslatableComponent("multiplayer.disconnect.banned");
            *///?}
            multickworld$otherRosters(worlds, list -> {
                ServerPlayer player = list.getPlayer(target);
                if (player != null) player.connection.disconnect(reason);
            });
        } else if ((Object) this == admin.getIpBans() && entry instanceof IpBanListEntry ban) {
            String address = ban.getUser();
            //? if >=1.19 {
            Component reason = Component.translatable("multiplayer.disconnect.ip_banned");
            //?} else {
            /*Component reason = new net.minecraft.network.chat.TranslatableComponent("multiplayer.disconnect.ip_banned");
            *///?}
            multickworld$otherRosters(worlds, list -> {
                for (ServerPlayer player : list.getPlayersWithAddress(address)) player.connection.disconnect(reason);
            });
        }
    }

    //? if >=1.21.2 {
    @Inject(method = "remove(Ljava/lang/Object;)Z", at = @At("RETURN"))
    private void multickworld$removed(Object user, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() || !((Object) this instanceof ServerOpList)) return;
    //?} else {
    /*@Inject(method = "remove(Ljava/lang/Object;)V", at = @At("RETURN"))
    private void multickworld$removed(Object user, CallbackInfo ci) {
        if (!((Object) this instanceof ServerOpList)) return;
    *///?}
        WorldManager worlds = WorldManager.get();
        if (worlds == null || !worlds.main().isSameThread() || (Object) this != worlds.main().getPlayerList().getOps()) return;
        //? if >=1.21.2 {
        UUID target = ((NameAndId) user).id();
        //?} else {
        /*UUID target = ((GameProfile) user).getId();
        *///?}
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
