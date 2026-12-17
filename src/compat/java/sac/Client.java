// SPDX-License-Identifier: MPL-2.0

package sac;

import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class Client {
    static final String[] ROOTS = {"sac", "screenshot-and-copy"};
    static final Properties names = new Properties();
    static final Queue<String> pending = new ConcurrentLinkedQueue<>();
    static Path file, jar;
    static volatile Settings config = new Settings();
    static Object mc;

    static String id(String key) {
        return names.getProperty(key, key);
    }

    static Class<?> type(String key) throws Exception {
        return Class.forName(id(key));
    }

    static Field field(Object o, String key) throws Exception {
        for (Class<?> t = o.getClass(); t != null; t = t.getSuperclass()) {
            try {
                Field f = t.getDeclaredField(id(key));
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(id(key));
    }

    static Object get(Object o, String key) throws Exception {
        return field(o, key).get(o);
    }

    static Object call(Object o, String key, Object... args) throws Exception {
        Class<?> t = o instanceof Class ? (Class<?>) o : o.getClass();
        for (Method m : t.getMethods())
            if (m.getName().equals(id(key)) && m.getParameterCount() == args.length) {
                try {
                    return m.invoke(o, args);
                } catch (IllegalArgumentException ignored) {
                }
            }
        throw new NoSuchMethodException(t + "." + id(key));
    }

    public static synchronized void init(Object game) {
        if (mc != null) return;
        try (InputStream in = Client.class.getResourceAsStream("/sac.properties")) {
            names.load(in);
            mc = game;
            try {
                Method translate =
                        type("i18n").getMethod(id("translate"), String.class, Object[].class);
                Lang.translator = (key, args) -> (String) translate.invoke(null, key, args);
            } catch (ReflectiveOperationException | LinkageError e) {
                System.err.println("[SAC] " + e);
            }
            File dir = (File) get(mc, "dir");
            file = dir.toPath().resolve("config/screenshot-and-copy.json").toAbsolutePath();
            try {
                jar =
                        Paths.get(
                                Client.class
                                        .getProtectionDomain()
                                        .getCodeSource()
                                        .getLocation()
                                        .toURI());
            } catch (Exception ignored) {
            }
            if (jar == null || !Files.isRegularFile(jar)) {
                try (DirectoryStream<Path> stream =
                        Files.newDirectoryStream(
                                dir.toPath().resolve("mods"), "screenshot-and-copy-*")) {
                    for (Path path : stream)
                        if (path.getFileName().toString().endsWith(id("suffix"))) jar = path;
                }
            }
            config = Settings.read(file);
        } catch (Exception e) {
            System.err.println("[SAC] " + e);
        }
    }

    static void say(String text) {
        say(text, false);
    }

    static void say(String text, boolean link) {
        if (config.notification) pending.add((link ? "1" : "0") + text);
    }

    static void messages() {
        while (!pending.isEmpty()) {
            String msg = pending.poll();
            if (!config.notification) continue;
            try {
                String line = "[SAC] " + msg.substring(1);
                boolean link = msg.startsWith("1");
                if (link) line += " [" + Lang.tr("config.link") + "]";
                Object component =
                        names.containsKey("factory")
                                ? call(type("text"), "factory", line)
                                : type("text").getConstructor(String.class).newInstance(line);
                if (link)
                    try {
                        Object style = call(component, "style");
                        Class<?> click = type("click");
                        Object event;
                        if (names.containsKey("action")) {
                            Class<?> action = type("action");
                            event =
                                    click.getConstructor(action, String.class)
                                            .newInstance(
                                                    action.getField(id("open")).get(null),
                                                    file.toString());
                        } else event = click.getConstructor(File.class).newInstance(file.toFile());
                        call(component, "setStyle", call(style, "withClick", event));
                    } catch (Exception ignored) {
                    }
                call(call(get(mc, "gui"), "chat"), "print", component);
            } catch (Exception e) {
                System.err.println("[SAC] " + e + " " + msg);
            }
        }
    }

    static boolean isRoot(String word) {
        for (String root : ROOTS) if (word.equals("/" + root)) return true;
        return false;
    }

    public static boolean command(String line) {
        String[] a = line.trim().split("\\s+", 3);
        if (!isRoot(a[0])) return false;
        if (a.length > 1 && !Help.topics.containsKey(a[1])) say(Help.unknown(a[1]));
        else Commands.run(a.length > 1 ? a[1] : "", a.length > 2 ? a[2] : "");
        return true;
    }

    static List<String> options(String cmd) {
        Settings live = config;
        Help.Topic topic = Help.topics.get(cmd);
        if (topic != null && topic.hasLink() && file != null)
            try {
                live = Settings.read(file);
            } catch (Exception ignored) {
            }
        return live.options(cmd);
    }

    static List<String> matches(Collection<String> choices, String prefix) {
        String start = prefix.toLowerCase(Locale.ROOT);
        List<String> matches = new ArrayList<>();
        for (String n : choices) if (n.toLowerCase(Locale.ROOT).startsWith(start)) matches.add(n);
        return matches;
    }

    static List<String> complete(String line) {
        String[] a = line.split(" +", 3);
        if (a.length < 2 || !isRoot(a[0])) return Collections.emptyList();
        return a.length == 2 ? matches(Help.topics.keySet(), a[1]) : matches(options(a[1]), a[2]);
    }

    /** These commands never reach the normal send path. Use the native history
     * method for its duplicate suppression, size limit and (when available) persistence. */
    public static boolean submit(String line, boolean remember) {
        if (!command(line)) return false;
        if (remember)
            try {
                call(call(get(mc, "gui"), "chat"), "remember", line.trim());
            } catch (Exception e) {
                System.err.println("[SAC] Chat history: " + e);
            }
        return true;
    }

    public static boolean key(Object screen, int key) {
        // Let the game's own chat widget handle Tab, selection and cursor movement.
        if (key != 257 && key != 335) return false;
        try {
            Object input = get(screen, "input");
            String line = (String) call(input, "value");
            if (!submit(line, true)) return false;
            try {
                if (names.containsKey("guiScreen"))
                    mc.getClass()
                            .getMethod(id("setScreen"), type("guiScreen"))
                            .invoke(mc, (Object) null);
                else call(mc, "setScreen", (Object) null);
            } catch (Exception e) {
                System.err.println("[SAC] " + e);
            }
            return true;
        } catch (Exception e) {
            System.err.println("[SAC] " + e);
            return false;
        }
    }

    public static void frame(Object game) {
        if (mc == null) init(game);
        if (mc != null) {
            Capture.frame();
            messages();
        }
    }
}
