// SPDX-License-Identifier: MPL-2.0

package sac.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import sac.Client;

@Mixin(ChatComponent.class)
abstract class Chat {
    @Inject(method = "addClientSystemMessage", at = @At("HEAD"), cancellable = true)
    private void sac$mute(Component message, CallbackInfo ci) {
        if (Client.muted()
                && message.getContents() instanceof TranslatableContents t
                && (t.getKey().equals("screenshot.success")
                        || t.getKey().equals("screenshot.failure"))) ci.cancel();
    }
}
