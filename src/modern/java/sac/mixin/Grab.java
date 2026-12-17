// SPDX-License-Identifier: MPL-2.0

package sac.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;

import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sac.Capture;

import java.io.File;
import java.util.function.Consumer;

@Mixin(Screenshot.class)
abstract class Grab {
    @Inject(
            method =
                    "grab(Ljava/io/File;Lcom/mojang/blaze3d/pipeline/RenderTarget;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"),
            cancellable = true)
    private static void sac$grab(
            File dir, RenderTarget target, Consumer<Component> done, CallbackInfo ci) {
        if (Capture.start(dir, target, done)) ci.cancel();
    }
}
