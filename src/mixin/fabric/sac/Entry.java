// SPDX-License-Identifier: MPL-2.0

package sac;

import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Proxy;
import java.nio.file.Path;

public class Entry implements net.fabricmc.api.ClientModInitializer {
    // Fabric Loader by itself does not expose mod resources to the game's pack manager.
    // Fill only missing keys, leaving resource pack translations in control.
    public static void translations(
            java.util.Map<String, String> entries, java.util.List<?> languages) {
        if (languages.isEmpty()
                || FabricLoader.getInstance().isModLoaded("fabric-resource-loader-v0")) return;
        Object selected = languages.get(languages.size() - 1);
        try {
            String code =
                    selected instanceof String
                            ? (String) selected
                            : (String) Client.call(selected, "getCode");
            Lang.read("zh_cn".equalsIgnoreCase(code) ? "zh_cn" : "en_us")
                    .forEach(entries::putIfAbsent);
        } catch (Exception | LinkageError e) {
            System.err.println("[SAC] Language resources: " + e);
        }
    }

    public void onInitializeClient() {
        if (!FabricLoader.getInstance().isModLoaded("fabrishot")) return;
        try {
            Class<?> callback = Class.forName("me.ramidzkh.fabrishot.event.ScreenshotSaveCallback");
            Object event = callback.getField("EVENT").get(null);
            Class<?> api = Class.forName("net.fabricmc.fabric.api.event.Event");
            Object listener =
                    Proxy.newProxyInstance(
                            callback.getClassLoader(),
                            new Class<?>[] {callback},
                            (p, m, args) -> {
                                switch (m.getName()) {
                                    case "hashCode":
                                        return System.identityHashCode(p);
                                    case "equals":
                                        return p == args[0];
                                    case "toString":
                                        return "SAC";
                                    case "onSaved":
                                        if (args[0] instanceof Path)
                                            Images.submit((Path) args[0], Client.config);
                                }
                                return null;
                            });
            api.getMethod("register", Object.class).invoke(event, listener);
        } catch (Exception | LinkageError e) {
            System.err.println("[SAC] Fabrishot " + e);
        }
    }
}
