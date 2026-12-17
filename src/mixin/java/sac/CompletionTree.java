// SPDX-License-Identifier: MPL-2.0

package sac;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

/** Client-side parse tree for the game's suggestion widget (1.14+).
 * As with the server's mirrored commands, executable nodes only mark valid input.
 * Chat submission stays local in Client.key.
 */
public final class CompletionTree {
    public static <S> void register(CommandDispatcher<S> dispatcher) {
        if (dispatcher == null) return;
        for (String root : Client.ROOTS) {
            // Connections can replace their dispatcher when command permissions change.
            // Never merge our children into another mod's or a server's command.
            if (dispatcher.getRoot().getChild(root) != null) continue;
            LiteralArgumentBuilder<S> tree =
                    LiteralArgumentBuilder.<S>literal(root).executes(c -> 1);
            for (Help.Topic topic : Help.topics.values()) {
                String cmd = topic.name();
                LiteralArgumentBuilder<S> sub =
                        LiteralArgumentBuilder.<S>literal(cmd).executes(c -> 1);
                if (topic.hasArgs()) {
                    sub.then(
                            RequiredArgumentBuilder.<S, String>argument(
                                            "value", StringArgumentType.greedyString())
                                    .suggests(
                                            (c, b) -> {
                                                for (String option :
                                                        Client.matches(
                                                                Client.options(cmd),
                                                                b.getRemaining()))
                                                    b.suggest(option);
                                                return b.buildFuture();
                                            })
                                    .executes(c -> 1));
                }
                tree.then(sub);
            }
            dispatcher.register(tree);
        }
    }
}
