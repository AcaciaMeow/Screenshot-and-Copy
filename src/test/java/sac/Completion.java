// SPDX-License-Identifier: MPL-2.0

package sac;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.Suggestion;

import java.nio.file.*;
import java.util.*;

public class Completion {
    static List<String> apply(CommandDispatcher<Object> dispatcher, String marked)
            throws Exception {
        int cursor = marked.indexOf('|');
        String input = marked.replace("|", "");
        StringReader reader = new StringReader(input);
        reader.skip(); // The chat screen skips the leading slash.
        List<String> results = new ArrayList<>();
        for (Suggestion s :
                dispatcher
                        .getCompletionSuggestions(dispatcher.parse(reader, new Object()), cursor)
                        .get()
                        .getList()) results.add(s.apply(input));
        return results;
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("sac-suggestions");
        Client.file = dir.resolve("settings.json");
        try {
            CommandDispatcher<Object> d = new CommandDispatcher<>();
            d.register(LiteralArgumentBuilder.literal("say"));
            CompletionTree.register(d);
            Object first = d.getRoot().getChild("sac");
            CompletionTree.register(d);
            assert first != null && first == d.getRoot().getChild("sac");
            assert apply(d, "/s|").equals(Arrays.asList("/sac", "/say", "/screenshot-and-copy"));
            assert apply(d, "/say |").isEmpty();
            for (String root : Arrays.asList("/sac ", "/screenshot-and-copy ")) {
                List<String> subs = apply(d, root + "|");
                assert subs.size() == Help.topics.size();
                for (String name : Help.topics.keySet()) assert subs.contains(root + name);
                assert apply(d, root + "res| 4K")
                        .equals(Arrays.asList(root + "reset 4K", root + "resolution 4K"));
                assert apply(d, root + "copy |")
                        .equals(Arrays.asList(root + "copy off", root + "copy on"));
                assert apply(d, root + "factor 1/|").size() == 3;
                assert apply(d, root + "quality |")
                        .equals(
                                Arrays.asList(
                                        root + "quality high",
                                        root + "quality lossless",
                                        root + "quality low",
                                        root + "quality standard"));
                assert apply(d, root + "quality 0.9|").isEmpty();
                assert apply(d, root + "help co|")
                        .equals(Collections.singletonList(root + "help copy"));
                assert apply(d, root + "enable |").isEmpty();
                assert apply(d, root + "resolution 1920 |").isEmpty();
            }
            Client.config.notification = false;
            Settings s = Settings.read(Client.file);
            s.presets.put("超宽", new Settings.Size(3440, 1440));
            s.write(Client.file);
            assert apply(d, "/sac resolution 超|")
                    .equals(Collections.singletonList("/sac resolution 超宽"));
            assert apply(d, "/sac window 超|").equals(Collections.singletonList("/sac window 超宽"));
            assert apply(d, "/sac window ma|").contains("/sac window maximize");
            assert !Client.key(null, 258) && Client.pending.isEmpty();

            CommandDispatcher<Object> next = new CommandDispatcher<>();
            next.register(
                    LiteralArgumentBuilder.literal("sac")
                            .then(LiteralArgumentBuilder.literal("existing")));
            CompletionTree.register(next);
            assert apply(next, "/sac |").equals(Collections.singletonList("/sac existing"));
            assert apply(next, "/screenshot-and-copy |").size() == Help.topics.size();
            System.out.println("Brigadier OK");
        } finally {
            Files.deleteIfExists(Client.file);
            Files.delete(dir);
        }
    }
}
