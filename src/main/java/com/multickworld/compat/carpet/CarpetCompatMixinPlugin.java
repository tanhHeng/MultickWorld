package com.multickworld.compat.carpet;

import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;

public final class CarpetCompatMixinPlugin implements IMixinConfigPlugin {
    @Override
    public List<String> getMixins() {
        if (!FabricLoader.getInstance().isModLoaded("carpet")) return List.of();
        //? if >=1.20.2 {
        return List.of("ServerGamePacketListenerMixin");
        //?} else {
        /*return List.of("ServerGamePacketListenerMixin", "TickSpeedMixin", "TickSyncedBorderMixin", "ServerTickRateManagerMixin",
                "ServerNetworkHandlerMixin", "TickDataMixin");
        *///?}
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return FabricLoader.getInstance().isModLoaded("carpet")
                && ((!targetClassName.startsWith("carpettisaddition.") && !mixinClassName.endsWith(".TISChildTickMixin"))
                    || FabricLoader.getInstance().isModLoaded("carpet-tis-addition"));
    }
}
