package com.multickworld.jvm;

//? if <1.20.2 {
/*import java.text.SimpleDateFormat;
import net.minecraft.advancements.CriterionProgress;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(CriterionProgress.class)
abstract class CriterionProgressMixin {
    @Shadow @Final private static SimpleDateFormat DATE_FORMAT;

    // Parsing and formatting mutate internal state. Clone vanilla's untouched formatter to retain its locale and time zone.
    @Unique
    private static final ThreadLocal<SimpleDateFormat> DATE_FORMATS =
            ThreadLocal.withInitial(() -> (SimpleDateFormat) DATE_FORMAT.clone());

    @Redirect(method = "serializeToJson", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
            target = "Lnet/minecraft/advancements/CriterionProgress;DATE_FORMAT:Ljava/text/SimpleDateFormat;"))
    private SimpleDateFormat multickworld$writeDateFormat() {
        return DATE_FORMATS.get();
    }

    @Redirect(method = "fromJson", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
            target = "Lnet/minecraft/advancements/CriterionProgress;DATE_FORMAT:Ljava/text/SimpleDateFormat;"))
    private static SimpleDateFormat multickworld$readDateFormat() {
        return DATE_FORMATS.get();
    }
}
*///?}
