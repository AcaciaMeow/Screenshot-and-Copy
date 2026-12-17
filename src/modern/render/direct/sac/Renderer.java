// SPDX-License-Identifier: MPL-2.0

package sac;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;

import net.minecraft.client.Minecraft;

import sac.Settings.Size;

final class Renderer {
    static int limit() {
        return RenderSystem.getDevice().getMaxTextureSize();
    }

    static RenderTarget main(Minecraft mc) {
        return mc.getMainRenderTarget();
    }

    static void refresh(Minecraft mc, Size s) {
        main(mc).resize(s.width(), s.height());
        mc.gameRenderer.resize(s.width(), s.height());
    }
}
