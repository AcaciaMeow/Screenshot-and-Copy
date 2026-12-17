// SPDX-License-Identifier: MPL-2.0

package sac;

import static sac.Commands.run;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.StringArgumentType;

import net.minecraft.client.*;
import net.minecraft.network.chat.*;
import net.minecraft.resources.Identifier;

import java.nio.file.*;
import java.util.*;

public class Client {
    static Path file, jar;
    static volatile Settings config = new Settings();
    static KeyMapping key;

    static void init(Path dir, Path source) {
        file = dir.resolve("screenshot-and-copy.json").toAbsolutePath();
        jar = source;
        Lang.translator = net.minecraft.client.resources.language.I18n::get;
        try {
            config = Settings.read(file);
        } catch (Exception e) {
            System.err.println("[SAC] " + e);
        }
    }

    static KeyMapping binding() {
        return key =
                new KeyMapping(
                        "key.sac.scale",
                        InputConstants.KEY_LCONTROL,
                        KeyMapping.Category.register(
                                Identifier.fromNamespaceAndPath("sac", "capture")));
    }

    static <S> void register(com.mojang.brigadier.CommandDispatcher<S> dispatcher) {
        for (String root : List.of("sac", "screenshot-and-copy")) {
            var tree =
                    com.mojang.brigadier.builder.LiteralArgumentBuilder.<S>literal(root)
                            .executes(c -> run("", ""));
            for (String cmd : Help.topics.keySet()) {
                var sub =
                        com.mojang.brigadier.builder.LiteralArgumentBuilder.<S>literal(cmd)
                                .executes(c -> run(cmd, ""));
                // Catch surplus arguments even for switches, without running their action.
                sub.then(
                        com.mojang.brigadier.builder.RequiredArgumentBuilder.<S, String>argument(
                                        "value", StringArgumentType.greedyString())
                                .suggests(
                                        (c, b) -> {
                                            Settings live = config;
                                            if (Help.topics.get(cmd).hasLink())
                                                try {
                                                    live = Settings.read(file);
                                                } catch (Exception ignored) {
                                                }
                                            for (String choice : live.options(cmd))
                                                if (choice.toLowerCase(Locale.ROOT)
                                                        .startsWith(b.getRemainingLowerCase()))
                                                    b.suggest(choice);
                                            return b.buildFuture();
                                        })
                                .executes(
                                        c ->
                                                run(
                                                        cmd,
                                                        StringArgumentType.getString(c, "value")
                                                                .trim())));
                tree.then(sub);
            }
            // Brigadier gives an exact literal priority over this spelling fallback.
            tree.then(
                    com.mojang.brigadier.builder.RequiredArgumentBuilder.<S, String>argument(
                                    "unknown", StringArgumentType.greedyString())
                            .suggests((c, b) -> b.buildFuture())
                            .executes(
                                    c -> {
                                        String input =
                                                StringArgumentType.getString(c, "unknown").strip();
                                        String[] parts = input.split("\\s+", 2);
                                        if (input.isEmpty() || Help.topics.containsKey(parts[0]))
                                            return run(parts[0], parts.length == 2 ? parts[1] : "");
                                        say(Help.unknown(input));
                                        return 0;
                                    }));
            dispatcher.register(tree);
        }
    }

    public static boolean muted() {
        return config.enabled && !config.notification;
    }

    static void say(String text) {
        say(text, false);
    }

    static java.util.function.BiConsumer<String, Boolean> output = Client::chat;

    static void say(String text, boolean link) {
        if (config.notification) output.accept(text, link);
    }

    static void chat(String text, boolean link) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(
                () -> {
                    if (mc.player == null || !config.notification) return;
                    MutableComponent line = Component.literal("[SAC] ").withColor(0x66E5D9);
                    boolean first = true;
                    for (String part : text.split("\n")) {
                        if (!first) line.append("\n");
                        int color =
                                part.startsWith("/sac")
                                        ? 0x82D9FF
                                        : part.matches("0[1-5]  .*") ? 0xFFDB73 : 0xFFFFFF;
                        line.append(Component.literal(part).withColor(color));
                        first = false;
                    }
                    if (link)
                        line.append(
                                Component.literal(" [" + Lang.tr("config.link") + "]")
                                        .withStyle(
                                                s ->
                                                        s.withUnderlined(true)
                                                                .withColor(0x52caff)
                                                                .withClickEvent(
                                                                        new ClickEvent.OpenFile(
                                                                                file))));
                    mc.player.sendSystemMessage(line);
                });
    }
}
