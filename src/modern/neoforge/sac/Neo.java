// SPDX-License-Identifier: MPL-2.0

package sac;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "sac", dist = Dist.CLIENT)
public class Neo {
    public Neo(IEventBus bus, ModContainer mod) {
        Client.init(
                FMLPaths.CONFIGDIR.get(), mod.getModInfo().getOwningFile().getFile().getFilePath());
        bus.addListener((RegisterKeyMappingsEvent event) -> event.register(Client.binding()));
        // Avoid transforming Minecraft just to observe the end of a rendered frame.
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post event) -> Capture.frame());
        NeoForge.EVENT_BUS.addListener(
                (RegisterClientCommandsEvent event) -> Client.register(event.getDispatcher()));
    }
}
