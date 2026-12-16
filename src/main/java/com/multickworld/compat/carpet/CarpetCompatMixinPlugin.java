package com.multickworld.compat.carpet;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;

public final class CarpetCompatMixinPlugin implements IMixinConfigPlugin {
    @Override
    public List<String> getMixins() {
        if (!FabricLoader.getInstance().isModLoaded("carpet")) return List.of();
        var mixins = new ArrayList<String>();
        mixins.add("ServerGamePacketListenerMixin");
        //? if >=1.20 && <1.20.2 {
        /*mixins.addAll(List.of("TickSpeedMixin", "TickSyncedBorderMixin", "ServerTickRateManagerMixin",
                "ServerNetworkHandlerMixin", "TickDataMixin"));
        *///?}
        if (FabricLoader.getInstance().isModLoaded("carpet-tis-addition")) {
            mixins.add("TISChildTickMixin");
            // The anonymous logger has a string target rather than a class literal.
            mixins.add("MobcapsLocalOptionsMixin");
        }
        return mixins;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return FabricLoader.getInstance().isModLoaded("carpet")
                && (!targetClassName.startsWith("carpettisaddition.")
                    || FabricLoader.getInstance().isModLoaded("carpet-tis-addition"));
    }
}
