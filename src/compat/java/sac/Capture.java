// SPDX-License-Identifier: MPL-2.0

package sac;

import static sac.Client.*;

import sac.Settings.Size;

import java.io.*;
import java.util.function.Consumer;
import java.util.regex.*;

public final class Capture {
    static final Pattern PNG =
            Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}_[0-9.]{8}(?:_[0-9]+)?\\.png");
    static Size before, target;
    static int left;
    static long until;
    static Runnable task;
    static boolean reenter;
    public static Object binding;

    static boolean busy() {
        return task != null;
    }

    static Size current() throws Exception {
        Object w = Windows.window();
        return new Size((Integer) get(w, "width"), (Integer) get(w, "height"));
    }

    static void resize(Size size) throws Exception {
        Object w = Windows.window();
        Windows.resize(w, size);
    }

    static void cancel() {
        if (!busy()) return;
        task = null;
        try {
            if (current().equals(target)) resize(before);
        } catch (Exception e) {
            say(Lang.tr("capture.restore_failed", e.getMessage()));
        }
    }

    static void schedule(Runnable take) throws Exception {
        before = current();
        target = config.resolution == null ? before : config.resolution;
        if (Windows.modifier()) target = target.scale(config.factor, Client::say);
        if (target.equals(before)) {
            take.run();
            return;
        }
        Runtime r = Runtime.getRuntime();
        if (Math.min(target.width, target.height) < 16
                || Math.max(target.width, target.height) > Windows.limit()
                || 12L * target.width * target.height
                        > r.maxMemory() - r.totalMemory() + r.freeMemory())
            throw new IllegalArgumentException(Lang.tr("capture.limit"));
        task = take;
        left = config.delay;
        until = System.nanoTime() + 10_000_000_000L;
        resize(target);
    }

    static void frame() {
        if (!busy()) return;
        try {
            if (System.nanoTime() > until || !target.equals(current()))
                throw new IllegalStateException(Lang.tr("capture.timeout"));
            if (left-- > 0) return;
            try {
                task.run();
            } finally {
                cancel();
            }
        } catch (Exception e) {
            cancel();
            say(Lang.tr("capture.canceled", e.getMessage()));
        }
    }

    public static void saved(File dir, Object msg, Settings settings) {
        Matcher m = PNG.matcher(String.valueOf(msg));
        if (m.find()) {
            File file = new File(new File(dir, "screenshots"), m.group());
            if (file.isFile()) Images.submit(file.toPath(), settings);
        }
    }

    public static boolean grab(File dir, Object buffer, Consumer<Object> callback) {
        if (reenter || mc == null || !config.enabled) return false;
        if (busy()) {
            say(Lang.tr("capture.busy"));
            return true;
        }
        final Settings settings = config;
        Consumer<Object> result =
                message -> {
                    if (!config.enabled || config.notification) callback.accept(message);
                    saved(dir, message, settings);
                };
        try {
            schedule(
                    () -> {
                        reenter = true;
                        try {
                            if (id("old").equals("true"))
                                call(
                                        type("shot"),
                                        "grab",
                                        dir,
                                        target.width,
                                        target.height,
                                        buffer,
                                        result);
                            else call(type("shot"), "grab", dir, buffer, result);
                        } catch (Exception e) {
                            say(Lang.tr("capture.failed", e.getMessage()));
                        } finally {
                            reenter = false;
                        }
                    });
        } catch (Exception e) {
            cancel();
            say(Lang.tr("capture.canceled", e.getMessage()));
        }
        return true;
    }
}
