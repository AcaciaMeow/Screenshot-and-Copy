// SPDX-License-Identifier: MPL-2.0

package sac;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;

import sac.Settings.Size;

final class Renderer {
    static int limit() {
        return RenderSystem.getDevice().getDeviceInfo().limits().maxTextureSize();
    }

    static RenderTarget main(Minecraft mc) {
        return mc.gameRenderer.mainRenderTarget();
    }

    static void refresh(Minecraft mc, Size s) {} // Frame extraction resizes the target.
}
