package com.multickworld.world.mixin;

//? if >=1.18 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.datafixers.util.Pair;
import com.multickworld.world.ChildServer;
//? if >=1.21.2 {
import java.util.List;
//?}
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
//? if >=1.21.2 {
import net.minecraft.core.Registry;
//?}
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.ReloadableServerResources;
//? if >=1.19 {
import net.minecraft.server.WorldLoader;
//?} else {
/*import net.minecraft.server.WorldStem;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
*///?}
import net.minecraft.server.packs.resources.CloseableResourceManager;
//? if >=1.21.2 {
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagLoader;
//?}
//? if >=1.19 {
import net.minecraft.world.level.WorldDataConfiguration;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

//? if >=1.19 {
@Mixin(WorldLoader.class)
//?} else {
/*@Mixin(WorldStem.class)
*///?}
abstract class WorldLoaderMixin {
    //? if >=1.21.2 {
    // A second tag preparation creates new unbound sets instead of reusing main's published sets.
    @Redirect(method = "load", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/tags/TagLoader;loadTagsForExistingRegistries(Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/core/RegistryAccess;)Ljava/util/List;"))
    private static List<Registry.PendingTags<?>> multickworld$reuseMainTags(ResourceManager resources, RegistryAccess registries,
            @Local(argsOnly = true) WorldLoader.ResultFactory<?, ?> factory) {
        return ChildServer.class.isNestmateOf(factory.getClass()) ? List.of() : TagLoader.loadTagsForExistingRegistries(resources, registries);
    }
    //?}

    //? if >=1.19 {
    // The final load stage captures the result factory supplied by ChildServer.start.
    @Redirect(method = "method_42097", at = @At(value = "INVOKE",
            //? if >=1.21.2 {
            target = "Lnet/minecraft/server/ReloadableServerResources;updateStaticRegistryTags()V"))
            //?} else if >=1.20.5 {
            /*target = "Lnet/minecraft/server/ReloadableServerResources;updateRegistryTags()V"))
            *///?} else {
            /*target = "Lnet/minecraft/server/ReloadableServerResources;updateRegistryTags(Lnet/minecraft/core/RegistryAccess;)V"))
            *///?}
    private static void multickworld$applyMainTags(ReloadableServerResources resources,
            //? if <1.20.5 {
            /*RegistryAccess registries,
            *///?}
            @Local(argsOnly = true) WorldLoader.ResultFactory<?, ?> factory) {
        //? if >=1.21.2 {
        if (!ChildServer.class.isNestmateOf(factory.getClass())) resources.updateStaticRegistryTags();
        //?} else if >=1.20.5 {
        /*if (ChildServer.class.isNestmateOf(factory.getClass())) ChildServer.bindOwnedTags(resources, resources.fullRegistries().get());
        else resources.updateRegistryTags();
        *///?} else {
        /*if (ChildServer.class.isNestmateOf(factory.getClass())) ChildServer.bindOwnedTags(resources, registries);
        else resources.updateRegistryTags(registries);
        *///?}
    }

    @ModifyExpressionValue(method = "load", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/WorldLoader$PackConfig;createResourceManager()Lcom/mojang/datafixers/util/Pair;"))
    private static Pair<WorldDataConfiguration, CloseableResourceManager> multickworld$captureResources(
            Pair<WorldDataConfiguration, CloseableResourceManager> pair, @Share("resources") LocalRef<CloseableResourceManager> resources) {
        resources.set(pair.getSecond());
        return pair;
    }
    //?} else {
    /*@ModifyExpressionValue(method = "load", at = @At(value = "NEW", target = "net/minecraft/server/packs/resources/MultiPackResourceManager"))
    private static MultiPackResourceManager multickworld$captureResources(MultiPackResourceManager opened,
            @Share("resources") LocalRef<CloseableResourceManager> resources) {
        resources.set(opened);
        return opened;
    }
    *///?}

    // Vanilla closes on asynchronous reload failure but not when initial registry loading throws.
    @Redirect(method = "load", at = @At(value = "INVOKE",
            target = "Ljava/util/concurrent/CompletableFuture;failedFuture(Ljava/lang/Throwable;)Ljava/util/concurrent/CompletableFuture;"))
    //? if >=1.19 {
    private static CompletableFuture<?> multickworld$closeFailedChildLoad(Throwable failure, WorldLoader.InitConfig init,
            WorldLoader.WorldDataSupplier<?> supplier, WorldLoader.ResultFactory<?, ?> factory, Executor background, Executor foreground,
    //?} else {
    /*private static CompletableFuture<?> multickworld$closeFailedChildLoad(Throwable failure, WorldStem.InitConfig init,
            WorldStem.DataPackConfigSupplier factory, WorldStem.WorldDataSupplier supplier, Executor background, Executor foreground,
    *///?}
            @Share("resources") LocalRef<CloseableResourceManager> resources) {
        CloseableResourceManager opened = resources.get();
        if (opened != null && ChildServer.class.isNestmateOf(factory.getClass())) {
            try (opened) { throw failure; }
            catch (Throwable original) { return CompletableFuture.failedFuture(original); }
        }
        return CompletableFuture.failedFuture(failure);
    }
}
//?}
