package com.multickworld.jvm;

//? if <1.18 {
/*import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.world.level.TickNextTickData;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(TickNextTickData.class)
abstract class TickNextTickDataMixin {
    // Equal time and priority leave this JVM-wide id as the tick tree's only tie-breaker.
    @Unique private static final AtomicLong NEXT_TICK_ID = new AtomicLong();
    @Unique private static final String CONSTRUCTOR =
            "<init>(Lnet/minecraft/core/BlockPos;Ljava/lang/Object;JLnet/minecraft/world/level/TickPriority;)V";

    @Redirect(method = CONSTRUCTOR, at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
            target = "Lnet/minecraft/world/level/TickNextTickData;counter:J"))
    private long multickworld$nextTickId() {
        return NEXT_TICK_ID.getAndIncrement();
    }

    // The atomic increment replaces both halves of counter++.
    @WrapWithCondition(method = CONSTRUCTOR, at = @At(value = "FIELD", opcode = Opcodes.PUTSTATIC,
            target = "Lnet/minecraft/world/level/TickNextTickData;counter:J"))
    private boolean multickworld$skipVanillaIncrement(long next) {
        return false;
    }
}
*///?}
