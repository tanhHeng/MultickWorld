package com.multickworld.compat.carpet;

import carpettisaddition.CarpetTISAdditionSettings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = CarpetTISAdditionSettings.class, remap = false)
public interface HUDIntervalAccessor {
    @Accessor("HUDLoggerUpdateInterval")
    static int multickworld$interval() {
        throw new AssertionError();
    }
}
