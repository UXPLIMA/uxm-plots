package com.uxplima.plots.adapter.outbound;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.bukkit.entity.Player;

import com.uxplima.uxmlib.condition.ItemStore;
import com.uxplima.uxmlib.condition.action.ActionContext;
import com.uxplima.uxmlib.condition.action.ActionList;
import com.uxplima.uxmlib.content.Operands;
import org.slf4j.Logger;

/**
 * Runs a list of effects an operator wrote, for one player.
 *
 * <p>The family rule is that every interaction a player can have fires any number of messages, titles,
 * action bars, boss bars, sounds, particles and commands, in the order the operator wrote them, and never
 * one line this plugin decided. This is the one place that runs such a list, so every interaction that
 * grows one runs it the same way and an operator learns one grammar.
 *
 * <p>A list that is empty is not a mistake. It means the operator wants what this plugin says by default,
 * which is one line out of the message catalogue and therefore one line in the player's own language. A
 * line written here is written once, in one language, and that is the trade an operator makes when they
 * take the wording over.
 *
 * <p>A line that cannot be read costs that one interaction its effect and puts the reason in the console.
 * The alternative is a mistyped sound name taking down the thing the effect was decorating, which is always
 * the worse failure: a player would rather be refused quietly than not refused at all.
 */
public final class Effects {

    private final Logger logger;

    public Effects(Logger logger) {
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /**
     * Run every line for this player, in the order they were written.
     *
     * @return whether anything ran, so a caller can fall back to its own line when nothing did
     */
    public boolean run(Player player, List<String> lines) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(lines, "lines");
        if (lines.isEmpty()) {
            return false;
        }
        try {
            ActionList.parse(lines).run(context(player));
            return true;
        } catch (RuntimeException unreadable) {
            logger.warn("An effect list could not be run for {}", player.getName(), unreadable);
            return false;
        }
    }

    /**
     * The same, with words the operator may drop into any line.
     *
     * <p>A notice that cannot name the builder it is about is a notice nobody can write. The words are
     * written the way a MiniMessage tag is written, {@code <builder>}, because that is the grammar an
     * operator is already in the middle of using on the same line, and an unknown tag is what MiniMessage
     * would have left alone anyway.
     *
     * <p>Substituted before the list is parsed rather than after, so a word lands inside a title, a sound
     * argument or a command exactly as it lands inside a message.
     */
    public boolean run(Player player, List<String> lines, Map<String, String> words) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(lines, "lines");
        Objects.requireNonNull(words, "words");
        if (words.isEmpty()) {
            return run(player, lines);
        }
        List<String> filled = lines.stream().map(line -> fill(line, words)).toList();
        return run(player, filled);
    }

    private static String fill(String line, Map<String, String> words) {
        String filled = line;
        for (Map.Entry<String, String> word : words.entrySet()) {
            filled = filled.replace("<" + word.getKey() + ">", word.getValue());
        }
        return filled;
    }

    private static ActionContext context(Player player) {
        return ActionContext.builder(Operands.standard())
                .player(player)
                .target(player)
                .itemStore(ItemStore.inventory())
                .build();
    }
}
