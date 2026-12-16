package sac;

import static sac.Client.*;
import static sac.Lang.tr;

import java.util.*;

final class Commands {
    static int usage(Help.Topic topic, String reason) {
        say(reason + "\n" + topic.usage(), topic.hasLink());
        return 0;
    }

    static String onOff(boolean value) {
        return tr(value ? "on" : "off");
    }

    static String copyFeedback(Settings s) {
        return tr(s.copy ? "command.copy.on." + s.format : "command.copy.off");
    }

    static int run(String cmd, String arg) {
        String a = arg.toLowerCase(Locale.ROOT);
        Help.Topic topic = Help.topics.get(cmd);
        if (cmd.equals("help")) {
            if (a.isEmpty()) {
                say(Help.all(), true);
                return 1;
            }
            Help.Topic asked = Help.topics.get(a);
            if (asked == null) {
                say(Help.unknown(a) + "\n" + topic.usage());
                return 0;
            }
            say(asked.usage(), asked.hasLink());
            return 1;
        }
        if (topic != null) {
            if (!topic.hasArgs() && !a.isEmpty()) return usage(topic, tr("error.no_args"));
            if (topic.hasArgs() && a.isEmpty()) return usage(topic, tr("error.missing_args"));
        }
        boolean link = topic != null && topic.hasLink();
        try {
            Settings s = Settings.read(file);
            if (cmd.isEmpty()) {
                config = s;
                String format = tr("status." + s.format, s.qualityLabel());
                say(
                        tr(
                                        "status.switches",
                                        onOff(s.enabled),
                                        onOff(s.copy),
                                        onOff(s.notification))
                                + "\n"
                                + tr(
                                        "status.size",
                                        s.resolution == null ? tr("status.screen") : s.resolution,
                                        s.factor,
                                        s.delay)
                                + "\n"
                                + tr("status.format", format));
                return 1;
            }
            if (cmd.equals("quality")) {
                if (!Settings.validQuality(a)) return usage(topic, tr("error.quality"));
            } else if (!link
                    && !cmd.equals("delay")
                    && topic.hasArgs()
                    && !s.options(cmd).contains(a)) return usage(topic, tr("error.option"));
            Settings.Size size = null;
            if (cmd.equals("resolution")
                    || (cmd.equals("window") && !Settings.WINDOW.contains(a))) {
                try {
                    size = s.parse(arg);
                } catch (NumberFormatException e) {
                    return usage(topic, tr("error.integers"));
                } catch (IllegalArgumentException e) {
                    return usage(topic, e.getMessage());
                }
            }
            String msg;
            switch (cmd) {
                case "enable":
                    {
                        s.enabled = true;
                        msg = tr("command.enable");
                        break;
                    }
                case "disable":
                    {
                        Capture.cancel();
                        s.enabled = false;
                        msg = tr("command.disable");
                        break;
                    }
                case "notification":
                    {
                        s.notification = a.equals("on");
                        msg = tr("command.notification");
                        break;
                    }
                case "copy":
                    {
                        s.copy = a.equals("on");
                        msg = copyFeedback(s);
                        break;
                    }
                case "delay":
                    {
                        int d;
                        try {
                            d = Integer.parseInt(a);
                        } catch (NumberFormatException e) {
                            return usage(topic, tr("error.frames"));
                        }
                        if (d < 1 || d > 60) return usage(topic, tr("error.delay"));
                        s.delay = d;
                        msg = tr("command.delay", d);
                        break;
                    }
                case "factor":
                    {
                        s.factor = a;
                        msg = a.equals("1") ? tr("command.factor.off") : tr("command.factor", a);
                        break;
                    }
                case "resolution":
                    {
                        s.resolution = size;
                        msg =
                                size == null
                                        ? tr("command.resolution.default")
                                        : tr("command.resolution", size);
                        break;
                    }
                case "format":
                    {
                        s.format = a;
                        msg = tr("command.format." + a, s.qualityLabel()) + " " + copyFeedback(s);
                        break;
                    }
                case "quality":
                    {
                        if (a.equals("lossless")) {
                            s.format = "png";
                            msg = tr("command.quality.lossless", s.qualityLabel());
                        } else {
                            s.quality = a;
                            // An explicit PNG choice stays lossless. Keep the quality shortcut in
                            // default mode.
                            if (s.format.equals("default")) s.format = "jpg";
                            msg = tr("command.quality." + s.format, s.qualityLabel());
                        }
                        msg += " " + copyFeedback(s);
                        break;
                    }
                case "reset":
                    {
                        Capture.cancel();
                        s = s.reset();
                        msg = tr("command.reset");
                        break;
                    }
                case "window":
                    {
                        config = s;
                        if (Capture.busy()) throw new IllegalArgumentException(tr("capture.busy"));
                        say(Windows.command(a, s), true);
                        return 1;
                    }
                default:
                    throw new IllegalArgumentException(tr("error.unknown"));
            }
            if ((cmd.equals("resolution") || cmd.equals("factor"))
                    && s.resolution != null
                    && !s.factor.equals("1")) {
                List<String> warning = new ArrayList<>();
                try {
                    Settings.Size scaled = s.resolution.scale(s.factor, warning::add);
                    msg +=
                            " "
                                    + tr(
                                            warning.isEmpty()
                                                    ? "command.scaled"
                                                    : "command.rounded",
                                            scaled);
                } catch (IllegalArgumentException ex) {
                    msg += " " + tr("command.too_large");
                }
            }
            if (!s.enabled && !cmd.equals("disable")) msg += " " + tr("command.inactive");
            s.write(file);
            config = s;
            say(msg, link);
            return 1;
        } catch (Exception e) {
            say(tr("error.operation", e.getMessage()), link);
            return 0;
        }
    }
}
