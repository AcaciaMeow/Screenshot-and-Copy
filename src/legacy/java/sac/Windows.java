// SPDX-License-Identifier: MPL-2.0

package sac;

import static sac.Client.*;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.*;

class Windows {
    static Object window() {
        return mc;
    }

    static void resize(Object w, Settings.Size size) throws Exception {
        Legacy.resize(size.width, size.height);
    }

    static int limit() {
        return GL11.glGetInteger(3379);
    }

    static boolean modifier() throws Exception {
        int key =
                Capture.binding == null
                        ? Keyboard.KEY_LCONTROL
                        : (Integer) call(Capture.binding, "code");
        return key > 0 && key < Keyboard.KEYBOARD_SIZE && Keyboard.isKeyDown(key);
    }

    static DisplayMode last;
    static int x, y;

    static String command(String arg, Settings s) throws Exception {
        if (arg.equals("current")) return Lang.tr("window.current", Capture.current());
        if (Display.isFullscreen()) return Lang.tr("window.windowed");
        if (arg.equals("restore") || arg.equals("default")) {
            if (last == null) return Lang.tr("window.no_state");
            Display.setDisplayMode(last);
            Display.setLocation(x, y);
            last = null;
        } else {
            DisplayMode desktop = Display.getDesktopDisplayMode();
            int w = desktop.getWidth(), h = desktop.getHeight();
            Settings.Size size =
                    arg.equals("maximize")
                            ? new Settings.Size(w - 16, h - 80)
                            : arg.equals("center") ? Capture.current() : s.parse(arg);
            if (size.width < 320 || size.height < 200 || size.width > w || size.height > h)
                return Lang.tr("window.range");
            last = new DisplayMode(Display.getWidth(), Display.getHeight());
            x = Display.getX();
            y = Display.getY();
            Display.setDisplayMode(new DisplayMode(size.width, size.height));
            Display.setLocation((w - size.width) / 2, (h - size.height) / 2);
        }
        Legacy.resize(Display.getWidth(), Display.getHeight());
        return Lang.tr("window.current", Capture.current());
    }
}
