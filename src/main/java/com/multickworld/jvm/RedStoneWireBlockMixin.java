package com.multickworld.jvm;

import net.minecraft.world.level.block.RedStoneWireBlock;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * {@code shouldSignal} lives on the one JVM-wide wire block; servers ticking in parallel would see each
 * other's temporary {@code false}. The flag is kept per thread instead.
 */
@Mixin(RedStoneWireBlock.class)
abstract class RedStoneWireBlockMixin {
    @Unique
    private static final ThreadLocal<Boolean> SHOULD_SIGNAL = ThreadLocal.withInitial(() -> true);

    //? if >=1.21.2 {
    @Redirect(method = "getBlockSignal", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
    //?} else {
    /*@Redirect(method = "calculateTargetStrength", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
    *///?}
            target = "Lnet/minecraft/world/level/block/RedStoneWireBlock;shouldSignal:Z"))
    private void multickworld$setShouldSignal(RedStoneWireBlock self, boolean value) {
        SHOULD_SIGNAL.set(value);
    }

    @Redirect(method = {"getDirectSignal", "getSignal", "isSignalSource"}, at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/world/level/block/RedStoneWireBlock;shouldSignal:Z"))
    private boolean multickworld$getShouldSignal(RedStoneWireBlock self) {
        return SHOULD_SIGNAL.get();
    }
}
