// SPDX-License-Identifier: MPL-2.0

package sac.mixin;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sac.Capture;

@Mixin(Minecraft.class)
abstract class Frame {
    @Inject(method = "renderFrame", at = @At("RETURN"))
    private void sac$frame(boolean tick, CallbackInfo ci) {
        Capture.frame();
    }
}
