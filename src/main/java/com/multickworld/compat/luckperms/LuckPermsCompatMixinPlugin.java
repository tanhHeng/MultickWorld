package com.multickworld.compat.luckperms;

import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;

public final class LuckPermsCompatMixinPlugin implements IMixinConfigPlugin {
    @Override
    public List<String> getMixins() {
        return FabricLoader.getInstance().isModLoaded("luckperms") ? List.of("LPFabricBootstrapMixin") : List.of();
    }
}
