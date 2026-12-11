package com.uxplima.plots.adapter.inbound.gui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.adapter.inbound.FlagNames;
import com.uxplima.plots.adapter.outbound.LevelFile;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.PlotFlag;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.level.PlotLevel;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * The level ladder of one plot, laid out by {@code menus/level.conf}.
 *
 * <p>A level was three chat lines: a number, its points and how many more the next one needs. What a level is
 * for, the plots, merges, shop entries and flags it gives, was written only in {@code levels.conf}, which a
 * player never reads. Here every rung shows its points and what it gives, and whether this plot has reached it.
 */
@NullMarked
public final class LevelMenu {

    /** The window this is, which is the name of its file under {@code menus/}. */
    public static final String MENU = "level";

    /** The rows the window falls back to when its file names none. */
    public static final int ROWS = 5;

    /** The list a file pages through. */
    public static final String LIST = "plots:levels";

    /** Where a rung stands against the plot: climbed, the one being climbed, or still ahead. */
    enum Standing {
        REACHED("reached", "EXPERIENCE_BOTTLE", "good"),
        NEXT("next", "HONEY_BOTTLE", "accent"),
        AHEAD("ahead", "GLASS_BOTTLE", "muted");

        private final String word;
        private final String icon;
        private final String tone;

        Standing(String word, String icon, String tone) {
            this.word = word;
            this.icon = icon;
            this.tone = tone;
        }
    }

    /** One rung of the ladder, read against one plot. */
    record Rung(int level, long points, Standing standing, PlotLevel plot) {}

    private final Windows windows;
    private final LevelFile levels;
    private final Function<PlotId, PlotLevel> levelOf;
    private final Messages messages;

    public LevelMenu(
            MenuBindings bindings,
            Windows windows,
            LevelFile levels,
            Function<PlotId, PlotLevel> levelOf,
            java.util.function.ToIntFunction<java.util.UUID> earned,
            Messages messages) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.levels = Objects.requireNonNull(levels, "levels");
        this.levelOf = Objects.requireNonNull(levelOf, "levelOf");
        this.messages = Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(bindings, "bindings");
        Objects.requireNonNull(earned, "earned");

        bindings.list(LIST, this::rungs);
        // What the ladder has given the viewer, counted off their best build: the plots are theirs and not this
        // plot's. Blank at none, which leaves the fact off the tile.
        bindings.placeholder("level_earned", context -> {
            int plots = earned.applyAsInt(context.viewer().getUniqueId());
            return plots > 0 ? String.valueOf(plots) : "";
        });
        bindings.placeholder(
                "rung_state",
                context -> rungOf(context).map(rung -> rung.standing().word).orElse(""));
        bindings.placeholder(
                "rung_icon",
                context -> rungOf(context).map(rung -> rung.standing().icon).orElse("STONE"));
        bindings.placeholder(
                "rung_tone",
                context -> rungOf(context).map(rung -> rung.standing().tone).orElse("value"));
        bindings.placeholder(
                "rung_level",
                context -> rungOf(context)
                        .map(rung -> String.valueOf(rung.level()))
                        .orElse(""));
        bindings.placeholder(
                "rung_points",
                context -> rungOf(context)
                        .map(rung -> String.valueOf(rung.points()))
                        .orElse(""));
        // Only on the rung being climbed: how far is left is a question about the next step and no other.
        bindings.placeholder(
                "rung_left",
                context -> rungOf(context)
                        .filter(rung -> rung.standing() == Standing.NEXT)
                        .flatMap(rung -> {
                            java.util.OptionalLong left = rung.plot().toGo();
                            return left.isPresent() ? Optional.of(String.valueOf(left.getAsLong())) : Optional.empty();
                        })
                        .orElse(""));
        bindings.placeholder(
                "rung_gives",
                context -> rungOf(context)
                        .map(rung -> gives(rung.level(), context.viewer()))
                        .orElse(""));
    }

    /** Show a plot's ladder. */
    public void open(org.bukkit.entity.Player player, PlotId plot) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(plot, "plot");
        windows.open(player, MENU, plot);
    }

    private List<Rung> rungs(MenuContext context) {
        Optional<PlotId> plot = MenuVerbs.plotOf(context);
        if (plot.isEmpty()) {
            return List.of();
        }
        PlotLevel level = levelOf.apply(plot.get());
        List<Rung> rungs = new ArrayList<>();
        for (int step = 1; step <= levels.levels(); step++) {
            Standing standing = step <= level.level()
                    ? Standing.REACHED
                    : step == level.level() + 1 ? Standing.NEXT : Standing.AHEAD;
            rungs.add(new Rung(step, levels.curve().totalFor(step), standing, level));
        }
        return rungs;
    }

    /**
     * What this rung adds, in the reader's words: blank when it adds nothing, which leaves the fact off the tile.
     *
     * <p>What it adds and not what it has added up to, which the rungs below already say.
     */
    private String gives(int level, Audience reader) {
        List<String> said = new ArrayList<>();
        int plots = levels.extraPlotsAt(level) - levels.extraPlotsAt(level - 1);
        if (plots > 0) {
            said.add(words(reader, Keys.MENU_LEVEL_GIVES_PLOTS, plots));
        }
        int merges = levels.extraMergesAt(level) - levels.extraMergesAt(level - 1);
        if (merges > 0) {
            said.add(words(reader, Keys.MENU_LEVEL_GIVES_MERGES, merges));
        }
        int entries =
                newAt(levels.catalogueAt(level), levels.catalogueAt(level - 1)).size();
        if (entries > 0) {
            said.add(words(reader, Keys.MENU_LEVEL_GIVES_ENTRIES, entries));
        }
        for (String flag : newAt(levels.flagsAt(level), levels.flagsAt(level - 1))) {
            String name = PlotFlag.parse(flag)
                    .map(known -> FlagNames.of(messages, reader, known))
                    .orElse(flag);
            said.add(plain(reader, Keys.MENU_LEVEL_GIVES_FLAG, "flag", name));
        }
        return String.join(", ", said);
    }

    private String words(Audience reader, Keys key, int count) {
        return plain(reader, key, "count", String.valueOf(count));
    }

    private String plain(Audience reader, Keys key, String name, String value) {
        return PlainTextComponentSerializer.plainText()
                .serialize(messages.render(reader, key, Text.placeholder(name, value)));
    }

    private static Set<String> newAt(Set<String> now, Set<String> before) {
        Set<String> added = new HashSet<>(now);
        added.removeAll(before);
        return added;
    }

    private static Optional<Rung> rungOf(MenuContext context) {
        return context.entry().filter(Rung.class::isInstance).map(Rung.class::cast);
    }
}
