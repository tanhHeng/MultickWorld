package com.multickworld.jvm;

import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CommandSourceStack.class)
public interface CommandSourceStackMixin {
    @Accessor("source")
    CommandSource multickworld$source();
    //? if <1.21.2 {
    /*@Accessor("permissionLevel")
    int multickworld$permissionLevel();
    *///?}
}
