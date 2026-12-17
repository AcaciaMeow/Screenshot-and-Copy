// SPDX-License-Identifier: MPL-2.0

package sac;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Proxy;
import java.nio.file.Path;

class Compat {
    @SuppressWarnings("unchecked")
    static void init() {
        if (!FabricLoader.getInstance().isModLoaded("fabrishot")) return;
        try {
            Class<?> t = Class.forName("me.ramidzkh.fabrishot.event.ScreenshotSaveCallback");
            Event<Object> event = (Event<Object>) t.getField("EVENT").get(null);
            event.register(
                    Proxy.newProxyInstance(
                            t.getClassLoader(),
                            new Class[] {t},
                            (p, m, a) -> {
                                switch (m.getName()) {
                                    case "hashCode":
                                        return System.identityHashCode(p);
                                    case "equals":
                                        return p == a[0];
                                    case "toString":
                                        return "SAC";
                                    case "onSaved":
                                        if (a[0] instanceof Path file)
                                            Images.submit(file, Client.config);
                                }
                                return null;
                            }));
        } catch (Exception | LinkageError ex) {
            System.err.println("[SAC] Fabrishot " + ex);
        }
    }
}
