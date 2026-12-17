// SPDX-License-Identifier: MPL-2.0

package sac;

import java.util.*;

public class LegacyCompletion {
    public static final class Screen {
        public Screen input = this;
        String line;
        int pos;

        public String value() {
            return line;
        }

        public int cursor() {
            return pos;
        }
    }

    public static void main(String[] args) {
        Screen screen = new Screen();
        List<String> choices = new ArrayList<>();
        assert !Legacy.key(screen, 15);
        for (String unrelated :
                Arrays.asList("hello", "/s", "/sa", "/say hi", "/sack ", "/scoreboard ")) {
            assert !Legacy.suggest(screen, unrelated, choices);
            assert choices.isEmpty();
        }
        String[] replies = {"/say", "/scoreboard"};
        screen.line = "/s other text";
        screen.pos = 2;
        assert Arrays.equals(
                Legacy.roots(screen, replies),
                new String[] {"/say", "/scoreboard", "/sac", "/screenshot-and-copy"});
        screen.pos = screen.line.length();
        assert Legacy.roots(screen, replies) == replies;
        screen.line = "/sa";
        screen.pos = 3;
        assert Arrays.equals(
                Legacy.roots(screen, new String[] {"/say", "/sac"}), new String[] {"/say", "/sac"});
        Client.names.setProperty("chatCompleter", Screen.class.getName());
        assert !Legacy.suggest(new Object(), "/sac ", choices);
        assert Legacy.suggest(screen, "/sac ", choices);
        assert choices.equals(new ArrayList<>(Help.topics.keySet()));
        choices.clear();
        assert Legacy.suggest(screen, "/sac copy ", choices);
        assert choices.equals(Arrays.asList("on", "off"));
        choices.clear();
        assert Legacy.suggest(screen, "/sac quality ", choices);
        assert choices.equals(Arrays.asList("lossless", "high", "standard", "low"));
        choices.clear();
        Client.config.notification = false;
        assert Legacy.suggest(screen, "/screenshot-and-copy factor 1/", choices);
        assert choices.equals(Arrays.asList("1/4", "1/3", "1/2"));
        choices.clear();
        assert Legacy.suggest(screen, "/sac resolution 1920 ", choices);
        assert choices.isEmpty();
        assert Legacy.suggest(screen, "/sac invalid ", choices) && choices.isEmpty();
        assert Client.pending.isEmpty();
        System.out.println("Legacy OK");
    }
}
