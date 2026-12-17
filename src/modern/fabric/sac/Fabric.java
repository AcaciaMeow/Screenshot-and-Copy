// SPDX-License-Identifier: MPL-2.0

package sac;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;

public class Fabric implements ClientModInitializer {
    public void onInitializeClient() {
        var loader = FabricLoader.getInstance();
        Client.init(
                loader.getConfigDir(),
                loader.getModContainer("sac").orElseThrow().getOrigin().getPaths().getFirst());
        KeyMappingHelper.registerKeyMapping(Client.binding());
        ClientCommandRegistrationCallback.EVENT.register(
                (dispatcher, context) -> Client.register(dispatcher));
        Compat.init();
    }
}
