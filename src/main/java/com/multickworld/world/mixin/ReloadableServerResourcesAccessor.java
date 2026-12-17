package com.multickworld.world.mixin;

//? if >=1.18 {
//? if >=1.21.2 {
import java.util.List;
import net.minecraft.core.Registry;
//?} else {
/*import net.minecraft.core.RegistryAccess;
import net.minecraft.tags.TagManager;
import org.spongepowered.asm.mixin.gen.Invoker;
*///?}
import net.minecraft.server.ReloadableServerResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ReloadableServerResources.class)
public interface ReloadableServerResourcesAccessor {
    //? if >=1.21.2 {
    @Accessor("postponedTags")
    List<Registry.PendingTags<?>> multickworld$postponedTags();
    //?} else {
    /*@Accessor("tagManager")
    TagManager multickworld$tagManager();

    @Invoker("updateRegistryTags")
    static <T> void multickworld$bindTags(RegistryAccess registries, TagManager.LoadResult<T> result) {
        throw new AssertionError();
    }
    *///?}
}
//?}
