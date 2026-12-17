package com.multickworld.compat.carpet;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
//? if <1.20 {
/*import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
*///?}

public final class CarpetCompatMixinPlugin implements IMixinConfigPlugin {
    @Override
    public List<String> getMixins() {
        if (!FabricLoader.getInstance().isModLoaded("carpet")) return List.of();
        var mixins = new ArrayList<String>();
        mixins.add("ServerGamePacketListenerMixin");
        //? if >=1.18 && <1.20 {
        /*mixins.addAll(List.of("VanillaTickFieldsMixin", "BlockEntityTickFieldsMixin", "CarpetTickFieldsMixin",
                "LegacyTickFieldsMixin",
                *///?}
                //? if >=1.19 && <1.20 {
                /*"TickSyncedBorderMixin",
                *///?}
                //? if >=1.18 && <1.20 {
                /*"ServerNetworkHandlerMixin", "TickDataMixin",
                "TickSnapshotMixin"));
        *///?} else if >=1.20 && <1.20.2 {
        /*mixins.addAll(List.of("TickSpeedMixin", "TickSyncedBorderMixin", "ServerTickRateManagerMixin",
                "ServerNetworkHandlerMixin", "TickDataMixin"));
        *///?}
        if (FabricLoader.getInstance().isModLoaded("carpet-tis-addition")) {
            mixins.add("TISChildTickMixin");
            //? if >=1.18 {
            mixins.add("MobcapsLocalLoggerMixin");
            // The anonymous logger has a string target rather than a class literal.
            mixins.add("MobcapsLocalOptionsMixin");
            //?}
            //? if >=1.18 && <1.20 {
            /*mixins.add("ActionPackTickFieldsMixin");
            mixins.add("TickWarpHistoryMixin");
            *///?}
        }
        return mixins;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return FabricLoader.getInstance().isModLoaded("carpet")
                && (!targetClassName.startsWith("carpettisaddition.")
                    || FabricLoader.getInstance().isModLoaded("carpet-tis-addition"));
    }

    //? if >=1.18 && <1.20 {
    /*private static final String TICK = "carpet/helpers/TickSpeed";
    private static final String STATE = "com/multickworld/compat/CarpetTickState";

    @Override
    public void postApply(String targetName, ClassNode target, String mixin, IMixinInfo info) {
        if (!mixin.endsWith("TickFieldsMixin") && !mixin.endsWith(".TickSyncedBorderMixin")
                && !mixin.endsWith(".TickWarpInfoMixin") && !mixin.endsWith(".TickDataMixin")) return;
        int accesses = 0;
        for (var method : target.methods) {
            if (method.name.equals("<clinit>")) continue;
            var code = method.instructions;
            for (var insn : code) {
                if (!(insn instanceof FieldInsnNode field) || !field.owner.equals(TICK)
                        || field.name.equals("PLAYER_GRACE") || field.name.equals("MIN_TICKRATE")) continue;
                code.insertBefore(field, new MethodInsnNode(Opcodes.INVOKESTATIC, STATE,
                        "current", "()L" + STATE + ";", false));
                if (field.getOpcode() == Opcodes.PUTSTATIC) {
                    // PUTFIELD needs [holder, value]. SWAP accepts only category-1 values.
                    if (field.desc.equals("J") || field.desc.equals("D")) {
                        code.insertBefore(field, new InsnNode(Opcodes.DUP_X2));
                        code.insertBefore(field, new InsnNode(Opcodes.POP));
                    } else {
                        code.insertBefore(field, new InsnNode(Opcodes.SWAP));
                    }
                    field.setOpcode(Opcodes.PUTFIELD);
                } else {
                    field.setOpcode(Opcodes.GETFIELD);
                }
                field.owner = STATE;
                accesses++;
            }
        }
        if (accesses == 0) throw new IllegalStateException("No Carpet tick fields in " + targetName);
    }
    *///?}
}
