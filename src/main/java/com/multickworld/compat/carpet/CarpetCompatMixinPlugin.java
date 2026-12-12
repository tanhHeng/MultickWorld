package com.multickworld.compat.carpet;

import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;

public final class CarpetCompatMixinPlugin implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return FabricLoader.getInstance().isModLoaded("carpet")
                && (!targetClassName.equals("carpettisaddition.CarpetTISAdditionServer")
                    || FabricLoader.getInstance().isModLoaded("carpet-tis-addition"));
    }
}
