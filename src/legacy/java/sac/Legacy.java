// SPDX-License-Identifier: MPL-2.0

package sac;

import static sac.Client.*;

import java.io.File;
import java.lang.reflect.Method;
import java.util.*;

public final class Legacy {
    static void resize(int width, int height) throws Exception {
        Method m = mc.getClass().getDeclaredMethod(id("resize"), int.class, int.class);
        m.setAccessible(true);
        m.invoke(mc, width, height);
    }

    public static boolean key(Object screen, int code) {
        return (code == 28 || code == 156) && Client.key(screen, 257);
    }

    // Vanilla clears this list just before requesting suggestions. Supplying it
    // synchronously leaves insertion, cycling and cursor placement to the game.
    public static boolean suggest(Object owner, String beforeCursor, List<String> candidates) {
        if (!beforeCursor.startsWith("/s")) return false;
        int space = beforeCursor.indexOf(' ');
        if (space < 0 || !isRoot(beforeCursor.substring(0, space))) return false;
        // 1.12 shares TabCompleter with command blocks and other input fields.
        if (names.containsKey("chatCompleter")
                && !owner.getClass().getName().equals(id("chatCompleter"))) return false;
        candidates.addAll(complete(beforeCursor));
        return true;
    }

    // At the root, merge with the normal response so /s and /sa still offer
    // other mods' and the server's commands.
    public static String[] roots(Object screen, String[] response) {
        try {
            Object input = get(screen, "input");
            String line = (String) call(input, "value");
            String prefix = line.substring(0, (Integer) call(input, "cursor"));
            if (!prefix.startsWith("/") || prefix.indexOf(' ') >= 0) return response;
            List<String> merged = null;
            for (String root : ROOTS) {
                String command = "/" + root;
                if (!command.startsWith(prefix) || Arrays.asList(response).contains(command))
                    continue;
                if (merged == null) merged = new ArrayList<>(Arrays.asList(response));
                merged.add(command);
            }
            return merged == null ? response : merged.toArray(new String[0]);
        } catch (Exception ignored) {
            return response;
        }
    }

    public static void grab(Object chat, File dir, int width, int height, Object buffer) {
        Settings s = config;
        if (mc == null) return;
        if (Capture.busy()) return;
        Runnable save =
                () -> {
                    try {
                        Object msg =
                                call(
                                        type("shot"),
                                        "grab",
                                        dir,
                                        get(mc, "width"),
                                        get(mc, "height"),
                                        buffer);
                        if (msg != null && (!s.enabled || s.notification)) call(chat, "print", msg);
                        if (s.enabled) Capture.saved(dir, msg, s);
                    } catch (Exception e) {
                        System.err.println("[SAC] " + e);
                        say(Lang.tr("capture.failed", e.getMessage()));
                    }
                };
        try {
            if (!s.enabled) save.run();
            else Capture.schedule(save);
        } catch (Exception e) {
            Capture.cancel();
            say(Lang.tr("capture.canceled", e.getMessage()));
        }
    }
}
