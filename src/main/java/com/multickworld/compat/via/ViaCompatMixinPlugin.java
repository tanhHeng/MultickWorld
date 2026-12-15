package com.multickworld.compat.via;

import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;

public final class ViaCompatMixinPlugin implements IMixinConfigPlugin {
    @Override
    public List<String> getMixins() {
        return FabricLoader.getInstance().isModLoaded("viaversion") ? List.of("ViaManagerImplMixin") : List.of();
    }
}
