// SPDX-License-Identifier: MPL-2.0

package sac;

import com.mojang.blaze3d.pipeline.RenderTarget;

import net.minecraft.client.*;
import net.minecraft.network.chat.*;
import net.minecraft.network.chat.contents.TranslatableContents;

import sac.Settings.Size;

import java.io.File;
import java.util.function.Consumer;

public final class Capture {
    private record Job(Size before, Size target, Runnable take, long deadline) {}

    private static Job pending;
    private static int remaining;

    static boolean busy() {
        return pending != null;
    }

    static Size current() {
        var w = Minecraft.getInstance().getWindow();
        return new Size(w.getWidth(), w.getHeight());
    }

    static void resize(Size size) {
        var mc = Minecraft.getInstance();
        var w = mc.getWindow();
        w.setWidth(size.width());
        w.setHeight(size.height());
        Renderer.refresh(mc, size);
        mc.resizeGui();
    }

    static void cancel() {
        Job job = pending;
        pending = null;
        if (job != null) {
            var w = Minecraft.getInstance().getWindow();
            if (w.getWidth() == job.target.width() && w.getHeight() == job.target.height())
                try {
                    resize(job.before);
                } catch (RuntimeException e) {
                    System.err.println("[SAC] " + e);
                }
        }
    }

    public static boolean start(File dir, RenderTarget target, Consumer<Component> done) {
        Settings s = Client.config;
        var mc = Minecraft.getInstance();
        if (!s.enabled || Client.key == null || !mc.isSameThread() || target != Renderer.main(mc))
            return false;
        if (busy() || Windows.busy()) {
            Client.say(Lang.tr("capture.resizing"));
            return true;
        }
        Runnable take =
                () ->
                        Screenshot.grab(
                                dir,
                                null,
                                target,
                                1,
                                message -> {
                                    if (!Client.muted()) done.accept(message);
                                    if (message.getContents() instanceof TranslatableContents t
                                            && t.getKey().equals("screenshot.success"))
                                        for (Object arg : t.getArgs())
                                            if (arg instanceof Component c
                                                    && c.getStyle().getClickEvent()
                                                            instanceof ClickEvent.OpenFile f) {
                                                Images.submit(f.file().toPath(), s);
                                                break;
                                            }
                                });
        try {
            Size before = current();
            Size size = s.resolution == null ? before : s.resolution;
            if (Client.key.isDown()) size = size.scale(s.factor, Client::say);
            if (size.equals(before)) {
                take.run();
                return true;
            }
            if (size.width() < 16
                    || size.height() < 16
                    || Math.max(size.width(), size.height()) > Renderer.limit())
                throw new IllegalArgumentException(Lang.tr("capture.limit"));
            Runtime r = Runtime.getRuntime();
            if (12L * size.width() * size.height()
                    > r.maxMemory() - r.totalMemory() + r.freeMemory())
                throw new IllegalArgumentException(Lang.tr("capture.memory"));
            remaining = s.delay;
            pending = new Job(before, size, take, System.nanoTime() + 10_000_000_000L);
            resize(size);
        } catch (RuntimeException e) {
            cancel();
            Client.say(Lang.tr("capture.skipped", e.getMessage()));
        }
        return true;
    }

    public static void frame() {
        try {
            Windows.frame();
        } catch (RuntimeException e) {
            Client.say(Lang.tr("window.failed", e.getMessage()));
        }
        Job job = pending;
        if (job == null) return;
        boolean waiting = false;
        try {
            if (System.nanoTime() > job.deadline || !job.target.equals(current()))
                throw new IllegalStateException(Lang.tr("capture.timeout"));
            if (remaining > 0) {
                remaining--;
                waiting = true;
                return;
            }
            var target = Renderer.main(Minecraft.getInstance());
            if (target.width != job.target.width() || target.height != job.target.height())
                throw new IllegalStateException(Lang.tr("capture.not_ready"));

            job.take.run();
        } catch (RuntimeException e) {
            Client.say(Lang.tr("capture.canceled", e.getMessage()));
        } finally {
            if (!waiting && job == pending) cancel();
        }
    }
}
