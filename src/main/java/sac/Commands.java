// SPDX-License-Identifier: MPL-2.0

package sac;

import static sac.Client.config;
import static sac.Client.file;
import static sac.Client.say;
import static sac.Lang.tr;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Shared command handling for Brigadier and legacy clients. */
final class Commands {
    private Commands() {}

    static int run(String cmd, String arg) {
        String value = arg.toLowerCase(Locale.ROOT);
        Help.Topic topic = Help.topics.get(cmd);
        if (cmd.equals("help")) return showHelp(topic, value);
        if (topic == null && !cmd.isEmpty()) {
            say(Help.unknown(cmd));
            return 0;
        }
        if (topic != null) {
            if (!topic.hasArgs() && !value.isEmpty()) return usage(topic, tr("error.no_args"));
            if (topic.hasArgs() && value.isEmpty()) return usage(topic, tr("error.missing_args"));
        }

        boolean link = topic != null && topic.hasLink();
        try {
            // Read the current file so that a manual edit survives the next command.
            Settings next = Settings.read(file);
            if (cmd.isEmpty()) {
                config = next;
                say(status(next));
                return 1;
            }
            if (cmd.equals("quality")) {
                if (!Settings.validQuality(value)) return usage(topic, tr("error.quality"));
            } else if (!link
                    && !cmd.equals("delay")
                    && topic.hasArgs()
                    && !next.options(cmd).contains(value)) {
                return usage(topic, tr("error.option"));
            }

            if (cmd.equals("resolution")
                    || (cmd.equals("window") && !Settings.WINDOW.contains(value))) {
                try {
                    Settings.Size size = next.parse(arg);
                    if (cmd.equals("resolution")) next.resolution = size;
                } catch (NumberFormatException e) {
                    return usage(topic, tr("error.integers"));
                } catch (IllegalArgumentException e) {
                    return usage(topic, e.getMessage());
                }
            }
            if (cmd.equals("window")) {
                config = next;
                if (Capture.busy()) throw new IllegalArgumentException(tr("capture.busy"));
                say(Windows.command(value, next), true);
                return 1;
            }
            if (cmd.equals("delay")) {
                try {
                    next.delay = Integer.parseInt(value);
                } catch (NumberFormatException e) {
                    return usage(topic, tr("error.frames"));
                }
                if (next.delay < 1 || next.delay > 60) return usage(topic, tr("error.delay"));
            }
            if (cmd.equals("reset")) next = next.reset();
            String message = apply(next, cmd, value);
            if (cmd.equals("resolution") || cmd.equals("factor")) message += scaleHint(next);
            if (!next.enabled && !cmd.equals("disable")) message += " " + tr("command.inactive");
            next.write(file);
            config = next;
            say(message, link);
            return 1;
        } catch (Exception e) {
            say(tr("error.operation", e.getMessage()), link);
            return 0;
        }
    }

    /** Only settings commands reach this point. Window and help do not write the config. */
    private static String apply(Settings s, String cmd, String value) {
        switch (cmd) {
            case "enable":
                s.enabled = true;
                return tr("command.enable");
            case "disable":
                Capture.cancel();
                s.enabled = false;
                return tr("command.disable");
            case "notification":
                s.notification = value.equals("on");
                return tr("command.notification");
            case "copy":
                s.copy = value.equals("on");
                return copyFeedback(s);
            case "delay":
                return tr("command.delay", s.delay);
            case "factor":
                s.factor = value;
                return value.equals("1") ? tr("command.factor.off") : tr("command.factor", value);
            case "resolution":
                return s.resolution == null
                        ? tr("command.resolution.default")
                        : tr("command.resolution", s.resolution);
            case "format":
                s.format = value;
                return tr("command.format." + value, s.qualityLabel()) + " " + copyFeedback(s);
            case "quality":
                return setQuality(s, value) + " " + copyFeedback(s);
            case "reset":
                Capture.cancel();
                return tr("command.reset");
            default:
                throw new IllegalArgumentException(tr("error.unknown"));
        }
    }

    private static String setQuality(Settings s, String quality) {
        if (quality.equals("lossless")) {
            s.format = "png";
            return tr("command.quality.lossless", s.qualityLabel());
        }
        s.quality = quality;
        // Changing the JPG quality leaves an explicit PNG choice intact.
        if (s.format.equals("default")) s.format = "jpg";
        return tr("command.quality." + s.format, s.qualityLabel());
    }

    private static String scaleHint(Settings s) {
        if (s.resolution == null || s.factor.equals("1")) return "";
        List<String> warnings = new ArrayList<>();
        try {
            Settings.Size scaled = s.resolution.scale(s.factor, warnings::add);
            return " " + tr(warnings.isEmpty() ? "command.scaled" : "command.rounded", scaled);
        } catch (IllegalArgumentException tooLarge) {
            return " " + tr("command.too_large");
        }
    }

    private static String status(Settings s) {
        String switches =
                tr("status.switches", onOff(s.enabled), onOff(s.copy), onOff(s.notification));
        String size =
                tr(
                        "status.size",
                        s.resolution == null ? tr("status.screen") : s.resolution,
                        s.factor,
                        s.delay);
        String format = tr("status." + s.format, s.qualityLabel());
        return switches + "\n" + size + "\n" + tr("status.format", format);
    }

    private static int showHelp(Help.Topic help, String value) {
        if (value.isEmpty()) {
            say(Help.all(), true);
            return 1;
        }
        Help.Topic asked = Help.topics.get(value);
        if (asked == null) return usage(help, Help.unknown(value));
        say(asked.usage(), asked.hasLink());
        return 1;
    }

    private static int usage(Help.Topic topic, String reason) {
        say(reason + "\n" + topic.usage(), topic.hasLink());
        return 0;
    }

    private static String onOff(boolean value) {
        return tr(value ? "on" : "off");
    }

    private static String copyFeedback(Settings s) {
        return tr(s.copy ? "command.copy.on." + s.format : "command.copy.off");
    }
}
