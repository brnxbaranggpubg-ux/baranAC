package com.baranac.mixin;

import com.baranac.checks.GrimFlagBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Supplier;

@Pseudo
@Mixin(targets = "ac.grim.grimac.checks.Check", remap = false)
public abstract class GrimCheckFlagMixin {
    @Inject(method = "<init>", at = @At("TAIL"), remap = false)
    private void baranac$recordGrimCheckConstructed(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        GrimFlagBridge.recordCheckConstructed();
    }

    @Inject(method = "alert(Ljava/util/function/Supplier;)Z", at = @At("HEAD"), remap = false)
    private void baranac$forwardGrimViolation(Supplier<String> verbose,
                                               CallbackInfoReturnable<Boolean> cir) {
        GrimFlagBridge.forward(this, verbose);
    }
}
