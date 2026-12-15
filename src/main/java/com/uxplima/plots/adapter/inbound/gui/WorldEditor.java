package com.uxplima.plots.adapter.inbound.gui;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;

import com.uxplima.plots.adapter.outbound.EditorLayouts;
import com.uxplima.plots.adapter.outbound.world.PlotWorldFiles;
import com.uxplima.plots.adapter.outbound.world.WorldSheet;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.VisitPolicy;
import com.uxplima.plots.domain.world.ForcedGameMode;
import com.uxplima.plots.domain.world.PlotPrice;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.uxmlib.gui.GuiText;
import com.uxplima.uxmlib.menu.EntityEditorLayout;
import com.uxplima.uxmlib.menu.EntityEditorView;
import com.uxplima.uxmlib.menu.Menus;
import com.uxplima.uxmlib.menu.property.CatalogTextPrompt;
import com.uxplima.uxmlib.menu.property.EditableProperty;
import com.uxplima.uxmlib.menu.property.NumberProperty;
import com.uxplima.uxmlib.menu.property.TextProperty;
import com.uxplima.uxmlib.menu.property.ToggleProperty;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class WorldEditor {

    public static final String EDITOR = "world";

    private static final String INPUT_KEY = "plots.world-editor";

    private static final List<Integer> SLOTS = List.of(10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23);

    private static final int BACK_SLOT = 31;
    private static final int ROWS = 4;

    private static final String STEPS_PLOTS = "max-plots-per-player";

    private static final String STEPS_REFUND = "refund-share";
    private static final String STEPS_ENTITY_DEFAULT = "entity-default";
    private static final String STEPS_ENTITY_TOTAL = "entity-total";

    private static final EditorLayouts.Steps PLOTS = new EditorLayouts.Steps(1L, 10L, 0L, 10_000L);

    private static final EditorLayouts.Steps REFUND = new EditorLayouts.Steps(1L, 10L, 0L, 100L);

    private static final EditorLayouts.Steps ENTITIES = new EditorLayouts.Steps(1L, 10L, 0L, 100_000L);

    private static final BigDecimal PER_CENT = BigDecimal.valueOf(100L);

    private static final int LONGEST = 64;

    private final PlotWorldFiles worlds;
    private final WorldSheet sheet;
    private final EditorValues values;
    private final Messages messages;
    private final Scheduler scheduler;
    private final CatalogTextPrompt prompt;
    private final EditorLayouts.Editor editor;
    private final EntityEditorView<String> view;

    public WorldEditor(
            Menus menus,
            GuiText guiText,
            java.util.function.Supplier<com.uxplima.uxmlib.text.style.Theme> theme,
            PlotWorldFiles worlds,
            WorldSheet sheet,
            EditorLayouts layouts,
            CatalogTextPrompt prompt,
            Messages messages,
            Scheduler scheduler) {
        Objects.requireNonNull(menus, "menus");
        this.values = new EditorValues(Objects.requireNonNull(guiText, "guiText"), theme, "world.editor");
        this.worlds = Objects.requireNonNull(worlds, "worlds");
        this.sheet = Objects.requireNonNull(sheet, "sheet");
        this.prompt = Objects.requireNonNull(prompt, "prompt");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.editor = Objects.requireNonNull(layouts, "layouts").read(EDITOR, shipped());
        this.view = EntityEditorView.<String>builder()
                .menus(menus)
                .guiText(guiText)
                .layout(editor.layout())
                .title((viewer, world) -> drawn(viewer, Keys.WORLD_EDITOR_TITLE, Map.of("world", world)))
                .valueLore(Keys.WORLD_EDITOR_VALUE.path())
                .backName(Keys.WORLD_EDITOR_BACK.path())
                .properties(this::buttonsOf)
                .onBack(this::close)
                .build();
    }

    public void open(Player operator, String world) {
        Objects.requireNonNull(operator, "operator");
        Objects.requireNonNull(world, "world");
        if (worlds.find(world).isEmpty()) {
            messages.send(operator, Keys.WORLD_EDITOR_NO_SUCH, Text.placeholder("world", world));
            return;
        }
        view.open(operator, world);
    }

    public EntityEditorView<String> view() {
        return view;
    }

    private static EntityEditorLayout shipped() {
        return new EntityEditorLayout(
                ROWS,
                SLOTS,
                BACK_SLOT,
                OptionalInt.empty(),
                Material.FEATHER,
                Material.TNT,
                Material.GRAY_STAINED_GLASS_PANE);
    }

    private List<EditableProperty> buttonsOf(String world) {
        if (worlds.find(world).isEmpty()) {
            return List.of();
        }
        List<EditableProperty> buttons = new ArrayList<>();
        buttons.add(number(
                world,
                Keys.WORLD_EDITOR_MAX_PLOTS,
                Material.GRASS_BLOCK,
                STEPS_PLOTS,
                PLOTS,
                PlotWorldSpec::maxPlotsPerPlayer,
                List.of("max-plots-per-player")));
        buttons.add(line(
                world,
                Keys.WORLD_EDITOR_STARTER,
                Keys.WORLD_EDITOR_STARTER_PROMPT,
                Material.STRUCTURE_BLOCK,
                PlotWorldSpec::starterTemplate,
                List.of("starter-template"),
                WorldEditor::acceptName));
        buttons.add(amount(
                world,
                Keys.WORLD_EDITOR_PRICE_FIRST,
                Keys.WORLD_EDITOR_PRICE_FIRST_PROMPT,
                Material.GOLD_INGOT,
                spec -> spec.price().first(),
                List.of("price", "first")));
        buttons.add(amount(
                world,
                Keys.WORLD_EDITOR_PRICE_STEP,
                Keys.WORLD_EDITOR_PRICE_STEP_PROMPT,
                Material.GOLD_NUGGET,
                spec -> spec.price().step(),
                List.of("price", "step")));
        buttons.add(curve(world));
        buttons.add(line(
                world,
                Keys.WORLD_EDITOR_PRICE_CURRENCY,
                Keys.WORLD_EDITOR_PRICE_CURRENCY_PROMPT,
                Material.EMERALD,
                spec -> spec.price().currencyId().map(CurrencyId::id).orElse(""),
                List.of("price", "currency"),
                WorldEditor::acceptCurrency));
        buttons.add(refund(world));
        buttons.add(number(
                world,
                Keys.WORLD_EDITOR_ENTITY_DEFAULT,
                Material.ARMOR_STAND,
                STEPS_ENTITY_DEFAULT,
                ENTITIES,
                spec -> spec.entities().perTypeDefault(),
                List.of("entities", "default")));
        buttons.add(mode(world));
        buttons.add(number(
                world,
                Keys.WORLD_EDITOR_ENTITY_TOTAL,
                Material.CHEST,
                STEPS_ENTITY_TOTAL,
                ENTITIES,
                spec -> spec.entities().total(),
                List.of("entities", "total")));
        buttons.add(visitPolicy(world));
        buttons.add(guardEdits(world));
        buttons.add(wallsEditable(world));
        return List.copyOf(buttons);
    }

    private EditableProperty line(
            String world,
            Keys label,
            Keys asking,
            Material icon,
            Function<PlotWorldSpec, String> reading,
            List<String> path,
            Function<String, Optional<String>> accepting) {
        return values.shown(new TextProperty(
                INPUT_KEY,
                label.path(),
                asking.path(),
                icon,
                () -> read(world, reading).orElse(""),
                accepting,
                typed -> write(world, path, typed.trim()),
                prompt,
                scheduler));
    }

    private EditableProperty amount(
            String world,
            Keys label,
            Keys asking,
            Material icon,
            Function<PlotWorldSpec, BigDecimal> reading,
            List<String> path) {
        return values.shown(new TextProperty(
                INPUT_KEY,
                label.path(),
                asking.path(),
                icon,
                () -> read(world, reading)
                        .map(amount -> amount.stripTrailingZeros().toPlainString())
                        .orElse("0"),
                WorldEditor::acceptAmount,
                typed -> write(world, path, Double.parseDouble(typed.trim())),
                prompt,
                scheduler));
    }

    private EditableProperty number(
            String world,
            Keys label,
            Material icon,
            String named,
            EditorLayouts.Steps shipped,
            Function<PlotWorldSpec, Number> reading,
            List<String> path) {
        EditorLayouts.Steps steps = editor.stepsFor(named, shipped);
        return values.shown(new NumberProperty(
                label.path(),
                icon,
                () -> read(world, reading).map(Number::longValue).orElse(steps.min()),
                steps.step(),
                steps.shift(),
                steps.min(),
                steps.max(),
                value -> write(world, path, value),
                scheduler));
    }

    private EditableProperty curve(String world) {
        return values.shown(new ToggleProperty<>(
                Keys.WORLD_EDITOR_PRICE_CURVE.path(),
                Material.COMPARATOR,
                List.of(PlotPrice.Curve.values()),
                () -> read(world, spec -> spec.price().curve()).orElse(PlotPrice.Curve.FLAT),
                (viewer, curve) -> word(viewer, wordFor(curve), Map.of()),
                curve -> write(world, List.of("price", "curve"), curve.name().toLowerCase(Locale.ROOT)),
                scheduler));
    }

    private EditableProperty refund(String world) {
        EditorLayouts.Steps steps = editor.stepsFor(STEPS_REFUND, REFUND);
        return values.shown(new NumberProperty(
                Keys.WORLD_EDITOR_REFUND.path(),
                Material.HOPPER,
                () -> read(world, spec -> spec.price().refundShare())
                        .map(share -> share.multiply(PER_CENT).longValue())
                        .orElse(0L),
                steps.step(),
                steps.shift(),
                steps.min(),
                steps.max(),
                percent -> write(
                        world,
                        List.of("price", "refund-share"),
                        BigDecimal.valueOf(percent).divide(PER_CENT).doubleValue()),
                scheduler));
    }

    private EditableProperty mode(String world) {
        return values.shown(new ToggleProperty<>(
                Keys.WORLD_EDITOR_GAME_MODE.path(),
                Material.CRAFTING_TABLE,
                List.of(ForcedGameMode.Mode.values()),
                () -> read(world, spec -> spec.gameMode().mode()).orElse(ForcedGameMode.Mode.NONE),
                (viewer, mode) -> word(viewer, wordFor(mode), Map.of()),
                mode -> write(world, List.of("game-mode", "mode"), mode.id()),
                scheduler));
    }

    private EditableProperty visitPolicy(String world) {
        return values.shown(new ToggleProperty<>(
                Keys.WORLD_EDITOR_VISIT_POLICY.path(),
                Material.OAK_FENCE_GATE,
                List.of(VisitPolicy.values()),
                () -> read(world, PlotWorldSpec::visitPolicy).orElse(VisitPolicy.OPEN),
                (viewer, policy) -> word(viewer, wordFor(policy), Map.of()),
                policy -> write(world, List.of("visit-policy"), policy.id()),
                scheduler));
    }

    private EditableProperty guardEdits(String world) {
        return values.shown(ToggleProperty.ofBoolean(
                Keys.WORLD_EDITOR_GUARD_EDITS.path(),
                Material.SHIELD,
                () -> read(world, PlotWorldSpec::guardEdits).orElse(Boolean.TRUE),
                (viewer, on) ->
                        word(viewer, Boolean.TRUE.equals(on) ? Keys.WORLD_EDITOR_YES : Keys.WORLD_EDITOR_NO, Map.of()),
                on -> write(world, List.of("guard-edits"), on),
                scheduler));
    }

    private EditableProperty wallsEditable(String world) {
        return values.shown(ToggleProperty.ofBoolean(
                Keys.WORLD_EDITOR_WALLS_EDITABLE.path(),
                Material.STONE_BRICK_WALL,
                () -> read(world, PlotWorldSpec::wallsEditable).orElse(Boolean.FALSE),
                (viewer, on) ->
                        word(viewer, Boolean.TRUE.equals(on) ? Keys.WORLD_EDITOR_YES : Keys.WORLD_EDITOR_NO, Map.of()),
                on -> write(world, List.of("walls-editable"), on),
                scheduler));
    }

    private void close(Player operator) {
        scheduler.entity(operator, operator::closeInventory);
    }

    private void write(String world, List<String> path, Object value) {
        scheduler.async(() -> {
            if (sheet.write(world, path, value)) {
                worlds.reload();
            }
        });
    }

    private <T> Optional<T> read(String world, Function<PlotWorldSpec, T> reading) {
        return worlds.find(world).map(reading);
    }

    private static Optional<String> acceptName(String typed) {
        String trimmed = typed.trim();
        return trimmed.length() > LONGEST ? Optional.empty() : Optional.of(trimmed);
    }

    private static Optional<String> acceptCurrency(String typed) {
        String trimmed = typed.trim();
        if (trimmed.isEmpty()) {
            return Optional.of("");
        }
        return CurrencyId.parse(trimmed).map(CurrencyId::id);
    }

    private static Optional<String> acceptAmount(String typed) {
        String trimmed = typed.trim();
        try {
            BigDecimal amount = new BigDecimal(trimmed);
            return amount.signum() < 0 ? Optional.empty() : Optional.of(amount.toPlainString());
        } catch (NumberFormatException notANumber) {
            return Optional.empty();
        }
    }

    private Component drawn(Player viewer, Keys key, Map<String, String> placeholders) {
        return values.drawn(viewer, key.path(), placeholders);
    }

    private static Keys wordFor(PlotPrice.Curve curve) {
        return switch (curve) {
            case FLAT -> Keys.WORLD_EDITOR_CURVES_FLAT;
            case LINEAR -> Keys.WORLD_EDITOR_CURVES_LINEAR;
            case GEOMETRIC -> Keys.WORLD_EDITOR_CURVES_GEOMETRIC;
        };
    }

    private static Keys wordFor(ForcedGameMode.Mode mode) {
        return switch (mode) {
            case NONE -> Keys.WORLD_EDITOR_GAME_MODES_NONE;
            case SURVIVAL -> Keys.WORLD_EDITOR_GAME_MODES_SURVIVAL;
            case CREATIVE -> Keys.WORLD_EDITOR_GAME_MODES_CREATIVE;
            case ADVENTURE -> Keys.WORLD_EDITOR_GAME_MODES_ADVENTURE;
            case SPECTATOR -> Keys.WORLD_EDITOR_GAME_MODES_SPECTATOR;
        };
    }

    private static Keys wordFor(com.uxplima.plots.domain.VisitPolicy policy) {
        return switch (policy) {
            case OPEN -> Keys.PLOT_POLICY_OPEN;
            case TRUSTED -> Keys.PLOT_POLICY_TRUSTED;
            case CLOSED -> Keys.PLOT_POLICY_CLOSED;
        };
    }

    private String word(Player viewer, Keys key, Map<String, String> placeholders) {
        return values.word(viewer, key.path(), placeholders);
    }
}
