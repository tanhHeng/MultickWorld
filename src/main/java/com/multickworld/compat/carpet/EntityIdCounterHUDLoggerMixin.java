package com.multickworld.compat.carpet;

import carpettisaddition.logging.loggers.entityIdCounter.EntityIdCounterHUDLogger;
import carpettisaddition.logging.loggers.entityIdCounter.EntityIdCounterSampler;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.multickworld.world.ChildServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EntityIdCounterHUDLogger.class, remap = false)
abstract class EntityIdCounterHUDLoggerMixin {
    @Unique private static final ThreadLocal<EntityIdCounterSampler> multickworld$sampler =
            ThreadLocal.withInitial(EntityIdCounterSampler::new);

    @ModifyExpressionValue(method = {"tick", "onHudUpdate"}, require = 2, at = @At(value = "FIELD",
            target = "Lcarpettisaddition/logging/loggers/entityIdCounter/EntityIdCounterHUDLogger;entityIdCounterSampler:Lcarpettisaddition/logging/loggers/entityIdCounter/EntityIdCounterSampler;"))
    private EntityIdCounterSampler multickworld$currentSampler(EntityIdCounterSampler main) {
        return ChildServer.current() == null ? main : multickworld$sampler.get();
    }

    @ModifyExpressionValue(method = "onEntityIdCounterAdded", at = @At(value = "FIELD",
            target = "Lcarpettisaddition/CarpetTISAdditionServer;minecraft_server:Lnet/minecraft/server/MinecraftServer;"))
    private MinecraftServer multickworld$origin(MinecraftServer main, Entity entity) {
        // Entities can be constructed on a worker before the log is scheduled.
        //? if <1.18 {
        /*if (entity.level instanceof ServerLevel level) return level.getServer();
        *///?} else if <1.20 {
        /*if (entity.getLevel() instanceof ServerLevel level) return level.getServer();
        *///?} else {
        if (entity.level() instanceof ServerLevel level) return level.getServer();
        //?}
        var child = ChildServer.current();
        return child == null ? main : child;
    }

    @ModifyExpressionValue(method = "lambda$onEntityIdCounterAdded$0", at = @At(value = "INVOKE",
            target = "Lcarpettisaddition/utils/GameUtils;isOnServerThread()Z"))
    private boolean multickworld$serverThread(boolean main) {
        return main || ChildServer.current() != null;
    }
}
