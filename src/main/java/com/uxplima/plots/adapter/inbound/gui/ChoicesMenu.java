package com.uxplima.plots.adapter.inbound.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.EntryWords;
import com.uxplima.plots.application.WhatTheyOwn;
import com.uxplima.plots.application.port.PlotWorlds;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.BiomeChoice;
import com.uxplima.plots.domain.world.BlockPattern;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.domain.world.Surface;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ChoicesMenu {

    public static final String MENU = "choices";

    public static final int ROWS = 6;

    public static final String LIST = "plots:choices";

    private static final String ACTION_OPEN = "plots:choose-window";
    private static final String ACTION_CHOOSE = "plots:choose";
    private static final String CONDITION_EMPTY = "plots:choices-empty";

    private static final String KIND_BIOME = "biome";
    private static final String KIND_TEMPLATE = "template";

    private static final String FALLBACK_ICON = "PAPER";

    public record Choosing(PlotId plot, String kind) {

        public Choosing {
            Objects.requireNonNull(plot, "plot");
            Objects.requireNonNull(kind, "kind");
        }
    }

    public record Choice(String id, boolean open, String icon) {}

    private final Windows windows;
    private final PlotWorlds worlds;
    private final WhatTheyOwn owning;
    private final Supplier<List<String>> templates;
    private final MenuVerbs verbs;
    private final Messages messages;
    private final BiFunction<String, Locale, String> lettering;

    private final Map<Choosing, List<Choice>> lastRead = new ConcurrentHashMap<>();

    public ChoicesMenu(
            MenuBindings bindings,
            Windows windows,
            PlotWorlds worlds,
            WhatTheyOwn owning,
            Supplier<List<String>> templates,
            MenuVerbs verbs,
            BiFunction<String, String, Optional<String>> shopWords,
            Messages messages,
            BiFunction<String, Locale, String> lettering) {
        this.windows = Objects.requireNonNull(windows, "windows");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.owning = Objects.requireNonNull(owning, "owning");
        this.templates = Objects.requireNonNull(templates, "templates");
        this.verbs = Objects.requireNonNull(verbs, "verbs");
        Objects.requireNonNull(bindings, "bindings");
        Objects.requireNonNull(shopWords, "shopWords");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.lettering = Objects.requireNonNull(lettering, "lettering");

        bindings.list(LIST, this::read);
        bindings.action(ACTION_OPEN, this::open);
        bindings.action(ACTION_CHOOSE, this::choose);
        bindings.condition(
                CONDITION_EMPTY,
                (context, arguments) -> choosingOf(context)
                        .map(choosing ->
                                lastRead.getOrDefault(choosing, List.of()).isEmpty())
                        .orElse(true));
        bindings.placeholder(
                "choice_id", context -> choiceOf(context).map(Choice::id).orElse(""));
        bindings.placeholder(
                "choice_name",
                context -> choiceOf(context)
                        .map(choice -> choosingOf(context)
                                .flatMap(choosing -> shopWords.apply(shopKind(choosing.kind()), choice.id()))
                                .map(word -> EntryWords.of(word, messages, context.viewer()))
                                .orElseGet(() -> unsold(choice.id(), context.viewer())))
                        .orElse(""));
        bindings.placeholder(
                "choice_kind",
                context -> choosingOf(context).map(Choosing::kind).orElse(""));
        bindings.placeholder(
                "choice_state",
                context -> choiceOf(context)
                        .map(choice -> choice.open() ? "open" : "locked")
                        .orElse(""));
        bindings.placeholder(
                "choice_icon",
                context -> choiceOf(context)
                        .map(choice -> choice.icon().isBlank()
                                ? context.localPlaceholders()
                                        .getOrDefault(
                                                "icon-"
                                                        + choosingOf(context)
                                                                .map(Choosing::kind)
                                                                .orElse(""),
                                                FALLBACK_ICON)
                                : choice.icon())
                        .orElse(FALLBACK_ICON));
    }

    private void open(MenuActionContext context) {
        String kind = context.arg().strip().toLowerCase(Locale.ROOT);
        Player viewer = context.viewer();
        MenuVerbs.plotOf(context.context()).ifPresent(plot -> windows.open(viewer, MENU, new Choosing(plot, kind)));
    }

    private List<Choice> read(MenuContext context) {
        Optional<Choosing> choosing = choosingOf(context);
        if (choosing.isEmpty()) {
            return List.of();
        }
        List<Choice> found = choicesFor(context.viewer(), choosing.get());
        lastRead.put(choosing.get(), found);
        return found;
    }

    private static String shopKind(String kind) {
        if (kind.equals(KIND_BIOME)) {
            return BiomeChoice.KIND;
        }
        return Surface.parse(kind).map(Surface::kind).orElse(kind);
    }

    private String unsold(String id, Player viewer) {
        String fallback = lettering.apply(readable(id).replace("<", ""), messages.localeOf(viewer));
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                .serialize(messages.render(
                        viewer, com.uxplima.uxmlib.text.message.MessageKey.of("menu.choices.names." + id, fallback)));
    }

    private static String readable(String id) {
        String spaced = id.replace('-', ' ').replace('_', ' ').strip();
        return spaced.isEmpty() ? id : Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    private List<Choice> choicesFor(Player viewer, Choosing choosing) {
        if (choosing.kind().equals(KIND_TEMPLATE)) {
            return templates.get().stream()
                    .map(name -> new Choice(name, true, ""))
                    .toList();
        }
        Optional<PlotWorldSpec> world = worlds.find(choosing.plot().world());
        if (world.isEmpty()) {
            return List.of();
        }
        List<Choice> found = new ArrayList<>();
        if (choosing.kind().equals(KIND_BIOME)) {
            for (BiomeChoice biome : world.get().biomes()) {
                found.add(new Choice(
                        biome.id(),
                        owning.mayUse(
                                viewer.getUniqueId(),
                                new WhatTheyOwn.OnOffer(BiomeChoice.KIND, biome.id(), biome.permission(), null)),
                        ""));
            }
            return List.copyOf(found);
        }
        Optional<Surface> surface = Surface.parse(choosing.kind());
        if (surface.isEmpty()) {
            return List.of();
        }
        for (BlockPattern pattern : world.get().patternsFor(surface.get())) {
            found.add(new Choice(
                    pattern.id(),
                    owning.mayUse(
                            viewer.getUniqueId(),
                            new WhatTheyOwn.OnOffer(surface.get().kind(), pattern.id(), pattern.permission(), null)),
                    iconOf(pattern)));
        }
        return List.copyOf(found);
    }

    private void choose(MenuActionContext context) {
        Optional<Choosing> choosing = choosingOf(context.context());
        Optional<Choice> choice = choiceOf(context.context());
        if (choosing.isEmpty() || choice.isEmpty()) {
            context.refuse();
            return;
        }
        Player viewer = context.viewer();
        viewer.closeInventory();
        if (!verbs.run(
                viewer, context.context(), choosing.get().kind(), choice.get().id())) {
            context.refuse();
        }
    }

    private static String iconOf(BlockPattern pattern) {
        String first = pattern.parts().getFirst().material();
        Material material = Material.matchMaterial(first);
        return material != null && material.isItem() ? material.name() : "";
    }

    private static Optional<Choosing> choosingOf(MenuContext context) {
        return context.subjectRaw().filter(Choosing.class::isInstance).map(Choosing.class::cast);
    }

    private static Optional<Choice> choiceOf(MenuContext context) {
        return context.entry().filter(Choice.class::isInstance).map(Choice.class::cast);
    }
}
