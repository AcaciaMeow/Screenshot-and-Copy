// SPDX-License-Identifier: MPL-2.0

package sac;

import com.mojang.blaze3d.platform.Window;

import net.minecraft.client.Minecraft;

import sac.Settings.Size;

class Windows {
    record Bounds(int x, int y, int width, int height) {}

    record State(int x, int y, int width, int height, boolean max, boolean full) {}

    static State previous;
    static Size goal;
    static int wait, tries;

    static boolean busy() {
        return goal != null;
    }

    static Window window() {
        return Minecraft.getInstance().getWindow();
    }

    static void center(Window w) {
        Bounds b = Platform.area(w);
        Platform.move(
                w,
                b.x + (b.width - w.getScreenWidth()) / 2,
                b.y + (b.height - w.getScreenHeight()) / 2);
    }

    static String command(String arg, Settings s) {
        Window w = window();
        if (arg.equals("current")) return Lang.tr("window.current", Capture.current());
        if (busy()) return Lang.tr("window.busy");
        if (arg.equals("restore") || arg.equals("default")) {
            if (previous == null) return Lang.tr("window.no_state");
            State p = previous;
            if (p.full) Platform.fullscreen(w);
            else if (p.max) Platform.maximize(w);
            else {
                Platform.restore(w);
                w.setWindowed(p.width, p.height);
                Platform.move(w, p.x, p.y);
            }
            previous = null;
            return Lang.tr("window.restore");
        }
        State old =
                new State(
                        w.getX(),
                        w.getY(),
                        w.getScreenWidth(),
                        w.getScreenHeight(),
                        Platform.max(w),
                        Platform.full(w));
        if (arg.equals("center")) {
            center(w);
            previous = old;
            return Lang.tr("window.center");
        }
        if (arg.equals("maximize")) {
            Platform.maximize(w);
            previous = old;
            return Lang.tr("window.maximize");
        }
        Size target = s.parse(arg);
        int width = units(target.width(), w.getScreenWidth(), w.getWidth());
        int height = units(target.height(), w.getScreenHeight(), w.getHeight());
        Bounds b = Platform.area(w);
        if (width < 320 || height < 200 || width > b.width || height > b.height)
            return Lang.tr("window.range");
        previous = old;
        if (old.max) Platform.restore(w);
        w.setWindowed(width, height);
        goal = target;
        tries = 0;
        wait = 5;
        return Lang.tr("window.resizing", goal);
    }

    static int units(int pixels, int screen, int framebuffer) {
        return Math.round((float) pixels * screen / Math.max(1, framebuffer));
    }

    static void frame() {
        if (goal == null || --wait > 0) return;
        Window w = window();
        Size target = goal;
        goal = null;
        Size actual = Capture.current();
        if (!target.equals(actual) && tries++ < 2) {
            w.setWindowed(
                    units(target.width(), w.getScreenWidth(), w.getWidth()),
                    units(target.height(), w.getScreenHeight(), w.getHeight()));
            goal = target;
            wait = 5;
            return;
        }
        center(w);
        Client.say(Lang.tr(target.equals(actual) ? "window.actual" : "window.limited", actual));
    }
}
