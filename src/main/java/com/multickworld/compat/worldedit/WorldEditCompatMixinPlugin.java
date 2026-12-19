package com.multickworld.compat.worldedit;

import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;

public final class WorldEditCompatMixinPlugin implements IMixinConfigPlugin {
    @Override
    public List<String> getMixins() {
        return FabricLoader.getInstance().isModLoaded("worldedit")
                ? List.of("FabricWorldEditMixin", "SimpleLifecycledMixin", "SessionKeyImplMixin") : List.of();
    }
}
