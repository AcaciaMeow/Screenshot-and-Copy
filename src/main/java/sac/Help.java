// SPDX-License-Identifier: MPL-2.0

package sac;

import static sac.Lang.tr;

import java.util.*;
import java.util.stream.Collectors;

/** Keep the grammar independent of resource packs. Only display text is translated. */
final class Help {
    static final class Topic {
        final String name, args;

        Topic(String name, String args) {
            this.name = name;
            this.args = args;
        }

        String name() {
            return name;
        }

        boolean hasArgs() {
            return !"".equals(args);
        }

        String usage() {
            String syntax = args == null ? tr("help." + name + ".args") : args;
            String lines = helpText("help." + name);
            return "/sac "
                    + name
                    + (hasArgs() ? " " + syntax : "")
                    + "\n  "
                    + lines.replace("\n", "\n  ");
        }

        boolean hasLink() {
            return name.equals("resolution") || name.equals("window");
        }
    }

    static final Map<String, Topic> topics = new LinkedHashMap<>();
    static final Set<String> sections =
            new HashSet<>(Arrays.asList("enable", "resolution", "window", "format", "reset"));

    static void add(String name, String args) {
        topics.put(name, new Topic(name, args));
    }

    static {
        add("enable", "");
        add("disable", "");
        add("copy", "on | off");
        add("notification", "on | off");
        add("resolution", null);
        add("factor", String.join(" | ", Settings.FACTORS));
        add("delay", "<1–60>");
        add("window", null);
        add("format", "default | png | jpg");
        add("quality", null);
        add("reset", "");
        add("help", null);
    }

    // Legacy .lang entries are single lines and encode newlines literally.
    static String helpText(String key) {
        return tr(key).replace("\\n", "\n");
    }

    static String all() {
        StringBuilder out = new StringBuilder(helpText("help.title"));
        for (Topic topic : topics.values()) {
            if (sections.contains(topic.name))
                out.append("\n\n").append(tr("section." + topic.name));
            out.append('\n').append(topic.usage());
        }
        return out.toString();
    }

    // Suggest a single typing error, but never run a corrected command.
    private static boolean near(String a, String b) {
        if (Math.abs(a.length() - b.length()) > 1) return false;
        if (a.length() > b.length()) return near(b, a);
        int i = 0;
        while (i < a.length() && a.charAt(i) == b.charAt(i)) i++;
        if (i == a.length()) return true;
        if (a.length() < b.length()) return a.substring(i).equals(b.substring(i + 1));
        if (a.substring(i + 1).equals(b.substring(i + 1))) return true;
        return i + 1 < a.length()
                && a.charAt(i) == b.charAt(i + 1)
                && a.charAt(i + 1) == b.charAt(i)
                && a.substring(i + 2).equals(b.substring(i + 2));
    }

    static String unknown(String text) {
        String word = text.trim().split("\\s+", 2)[0].toLowerCase(Locale.ROOT);
        List<Topic> matches =
                topics.values().stream()
                        .filter(t -> t.name().startsWith(word) || word.startsWith(t.name()))
                        .collect(Collectors.toList());
        if (matches.isEmpty())
            matches =
                    topics.values().stream()
                            .filter(t -> near(word, t.name()))
                            .collect(Collectors.toList());
        if (matches.size() == 1) return tr("help.typo") + "\n" + matches.get(0).usage();
        String names =
                matches.isEmpty()
                        ? String.join(" · ", topics.keySet())
                        : matches.stream().map(Topic::name).collect(Collectors.joining(" · "));
        return tr("help.unknown") + "\n" + tr("help.choices", names);
    }
}
