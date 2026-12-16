package com.multickworld.compat.carpet;

import carpet.logging.LoggerRegistry;
import carpet.utils.SpawnReporter;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.HashMap;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = SpawnReporter.class, remap = false)
abstract class SpawnReporterMixin {
    // TIS also records the current mob category in a static field during command output.
    @WrapMethod(method = "printMobcapsForDimension")
    private static List<Component> multickworld$mobcaps(ServerLevel level, boolean multiline, Operation<List<Component>> original) {
        synchronized (LoggerRegistry.class) { return original.call(level, multiline); }
    }

    @Redirect(method = "printMobcapsForDimension", at = @At(value = "INVOKE",
            target = "Ljava/util/HashMap;getOrDefault(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object multickworld$chunkCount(HashMap<?, ?> counts, Object dimension, Object fallback,
            ServerLevel level, boolean multiline) {
        return level.getChunkSource().getLastSpawnState().getSpawnableChunkCount();
    }
}
