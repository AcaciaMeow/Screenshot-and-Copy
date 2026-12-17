// SPDX-License-Identifier: MPL-2.0

package sac;

import static org.lwjgl.glfw.GLFW.*;

import static sac.Client.*;

import sac.Settings.Size;

class Windows {
    static Object window() throws Exception {
        return get(mc, "window");
    }

    static void resize(Object w, Size size) throws Exception {
        field(w, "width").setInt(w, size.width);
        field(w, "height").setInt(w, size.height);
        call(mc, "resize");
    }

    static long handle() throws Exception {
        return (Long) call(window(), "handle");
    }

    static int limit() {
        return org.lwjgl.opengl.GL11.glGetInteger(3379);
    }

    static boolean modifier() throws Exception {
        if (config.factor.equals("1")) return false;
        if (Capture.binding != null)
            try {
                Object key = get(Capture.binding, "bound");
                int code = (Integer) call(key, "code");
                if (code < 0) return false;
                if (code < 8) return glfwGetMouseButton(handle(), code) == GLFW_PRESS;
                return glfwGetKey(handle(), code) == GLFW_PRESS;
            } catch (Exception ignored) {
            }
        return glfwGetKey(handle(), GLFW_KEY_LEFT_CONTROL) == GLFW_PRESS;
    }

    static int[] previous;

    static String command(String arg, Settings s) throws Exception {
        long h = handle();
        if (arg.equals("current")) return Lang.tr("window.current", Capture.current());
        if (glfwGetWindowMonitor(h) != 0) return Lang.tr("window.windowed");
        int[] w = {0}, a = {0}, x = {0}, y = {0};
        glfwGetWindowSize(h, w, a);
        glfwGetWindowPos(h, x, y);
        int[] old = {x[0], y[0], w[0], a[0], glfwGetWindowAttrib(h, GLFW_MAXIMIZED)};
        if (arg.equals("restore") || arg.equals("default")) {
            if (previous == null) return Lang.tr("window.no_state");
            glfwRestoreWindow(h);
            glfwSetWindowSize(h, previous[2], previous[3]);
            glfwSetWindowPos(h, previous[0], previous[1]);
            if (previous[4] != 0) glfwMaximizeWindow(h);
            previous = null;
            return Lang.tr("window.restored");
        }
        if (arg.equals("maximize")) {
            previous = old;
            glfwMaximizeWindow(h);
            return Lang.tr("window.maximize");
        }
        Size pixels = Capture.current();
        Size size = arg.equals("center") ? pixels : s.parse(arg);
        int width = Math.round((float) size.width * w[0] / pixels.width);
        int height = Math.round((float) size.height * a[0] / pixels.height);
        long monitor = glfwGetPrimaryMonitor();
        org.lwjgl.PointerBuffer monitors = glfwGetMonitors();
        if (monitors != null)
            for (int i = 0; i < monitors.limit(); i++) {
                long m = monitors.get(i);
                glfwGetMonitorPos(m, x, y);
                org.lwjgl.glfw.GLFWVidMode mode = glfwGetVideoMode(m);
                int cx = old[0] + old[2] / 2 - x[0], cy = old[1] + old[3] / 2 - y[0];
                if (mode != null && cx >= 0 && cy >= 0 && cx < mode.width() && cy < mode.height()) {
                    monitor = m;
                    break;
                }
            }
        if (monitor == 0) return Lang.tr("window.monitor");
        glfwGetMonitorPos(monitor, x, y);
        org.lwjgl.glfw.GLFWVidMode mode = glfwGetVideoMode(monitor);
        if (mode == null
                || width < 320
                || height < 200
                || width > mode.width()
                || height > mode.height()) return Lang.tr("window.range");
        previous = old;
        if (old[4] != 0) glfwRestoreWindow(h);
        glfwSetWindowSize(h, width, height);
        glfwSetWindowPos(h, x[0] + (mode.width() - width) / 2, y[0] + (mode.height() - height) / 2);
        return Lang.tr("window.resize_center", size);
    }
}
