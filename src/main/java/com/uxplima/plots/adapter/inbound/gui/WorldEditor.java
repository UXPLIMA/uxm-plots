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

/**
 * Setting up a plot world in game, laid out by {@code editors/world.conf}.
 *
 * <p><b>Nothing here touches what the generator wrote into the ground.</b> The grid, the layers, the
 * walls, the road material and the biome are not on this window, and that is the whole shape of it: a
 * change to any of them moves no block, it moves where the plugin thinks the plots are, so every boundary
 * comes off the walls that mark it and every claim names ground that is no longer the ground it named. A
 * generated world keeps its shape whoever edits the file, and this window does not invite anybody to try.
 * A different plot size needs a new world.
 *
 * <p><b>There is no delete button.</b> Deleting a world's file would not delete the world: it would make
 * the plugin forget a world still sitting on the disk with everybody's builds in it, while every claim in
 * the database went on naming it. That is not a thing to put one click away. The layout file can take the
 * delete button off every other editor too, and here there is nothing to take off.
 *
 * <p><b>The editor is opened on a name and never on a world.</b> A spec read when the window opened is one
 * click out of date, and every button after the first would write the value it was drawn with rather than
 * the value on screen. A name does not go stale; everything else is read fresh on every draw, through the
 * same reader the rest of the plugin uses.
 *
 * <p>The writing happens on the async lane. A property's setter runs where the engine calls it, which is
 * the region ticking the viewer, and a file write there is the server waiting on a disk.
 */
@NullMarked
public final class WorldEditor {

    /** The editor this is, which is the name of its file under {@code editors/}. */
    public static final String EDITOR = "world";

    /** The input point the operator's anvil, chat or sign choice is read under. */
    private static final String INPUT_KEY = "plots.world-editor";

    /** Where the twelve buttons sit with no file of the operator's own. */
    private static final List<Integer> SLOTS = List.of(10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23);

    private static final int BACK_SLOT = 31;
    private static final int ROWS = 4;

    /** The names the number buttons look their steps up under in {@code editors/world.conf}. */
    private static final String STEPS_PLOTS = "max-plots-per-player";

    private static final String STEPS_REFUND = "refund-share";
    private static final String STEPS_ENTITY_DEFAULT = "entity-default";
    private static final String STEPS_ENTITY_TOTAL = "entity-total";

    /** What those buttons step by when the operator has written nothing of their own. */
    private static final EditorLayouts.Steps PLOTS = new EditorLayouts.Steps(1L, 10L, 0L, 10_000L);

    /** A share, clicked in whole percent, because a button that stepped by hundredths is a button nobody uses. */
    private static final EditorLayouts.Steps REFUND = new EditorLayouts.Steps(1L, 10L, 0L, 100L);

    private static final EditorLayouts.Steps ENTITIES = new EditorLayouts.Steps(1L, 10L, 0L, 100_000L);

    /** What a share is written as in the file: a number from zero to one. */
    private static final BigDecimal PER_CENT = BigDecimal.valueOf(100L);

    /** The longest a template or a currency name may be, so no button can write an unreadable file. */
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
                // Handed over as written. The engine lays an editor's title out the way the theme's menu-titles
                // says, on every open, and a Bedrock form reads the same title as plain words: padding put in
                // here would keep a title centred that the operator asked to sit left, and show up as spaces
                // at the start of the form.
                .title((viewer, world) -> drawn(viewer, Keys.WORLD_EDITOR_TITLE, Map.of("world", world)))
                .valueLore(Keys.WORLD_EDITOR_VALUE.path())
                .backName(Keys.WORLD_EDITOR_BACK.path())
                .properties(this::buttonsOf)
                .onBack(this::close)
                .build();
    }

    /** Open the editor on a world, or say there is no such plot world. */
    public void open(Player operator, String world) {
        Objects.requireNonNull(operator, "operator");
        Objects.requireNonNull(world, "world");
        if (worlds.find(world).isEmpty()) {
            messages.send(operator, Keys.WORLD_EDITOR_NO_SUCH, Text.placeholder("world", world));
            return;
        }
        view.open(operator, world);
    }

    /** The view, so a test can resolve a slot to the button drawn there without firing a click. */
    public EntityEditorView<String> view() {
        return view;
    }

    /** What the window looks like with no file: four rows, nine buttons, and one way out. */
    private static EntityEditorLayout shipped() {
        return new EntityEditorLayout(
                ROWS,
                SLOTS,
                BACK_SLOT,
                // No delete slot, and no way for a layout file to add one: the view is built without a
                // delete handler, so a slot named here would draw a button that does nothing.
                OptionalInt.empty(),
                Material.FEATHER,
                Material.TNT,
                Material.GRAY_STAINED_GLASS_PANE);
    }

    /**
     * The twelve buttons, read off the world as its file has it right now.
     *
     * <p>A world whose file went under the open window has no buttons rather than empty ones. The
     * operator is looking at something that is no longer a plot world, and drawing values for it would
     * invite them to write one back into a file nothing reads.
     */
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

    /** A line of words the operator types. */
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

    /**
     * An amount of money the operator types.
     *
     * <p>Typed rather than clicked, and written as a number rather than as words. A price is a thing an
     * operator has a figure for, and stepping to five thousand one click at a time is not editing. The
     * file speaks in numbers, so this writes one: a price the reader had to coerce out of a string would
     * be a price that reads as nothing on the day somebody types a currency symbol into it.
     */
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
                // A whole number reads as one: "0.0" for a price of nothing read as a sum with a fraction.
                () -> read(world, reading)
                        .map(amount -> amount.stripTrailingZeros().toPlainString())
                        .orElse("0"),
                WorldEditor::acceptAmount,
                typed -> write(world, path, Double.parseDouble(typed.trim())),
                prompt,
                scheduler));
    }

    /** A number the operator clicks up and down, between the bounds their own file names. */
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

    /** How the price climbs with each plot somebody already holds. */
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

    /**
     * How much of what they paid comes back when they give a plot up.
     *
     * <p>Clicked in whole percent and written as the share the file speaks in. A button that stepped by
     * hundredths would take fifty clicks to reach a half, and an operator reading {@code 0.5} in the file
     * and {@code 50} on the button is reading the same thing in the unit each of them is written in.
     */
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

    /**
     * What this world does to the game mode of whoever walks into it.
     *
     * <p>The mode only. The two effect lists that go with it stay in the file, because a list of lines an
     * operator writes is a thing they write, and a chest is a worse place to write one than a file is.
     */
    private EditableProperty mode(String world) {
        return values.shown(new ToggleProperty<>(
                Keys.WORLD_EDITOR_GAME_MODE.path(),
                // Not a tool: a pickaxe drew its attack damage and speed under the tile.
                Material.CRAFTING_TABLE,
                List.of(ForcedGameMode.Mode.values()),
                () -> read(world, spec -> spec.gameMode().mode()).orElse(ForcedGameMode.Mode.NONE),
                (viewer, mode) -> word(viewer, wordFor(mode), Map.of()),
                mode -> write(world, List.of("game-mode", "mode"), mode.id()),
                scheduler));
    }

    /**
     * The gate a new plot here starts behind.
     *
     * <p>Only what a plot starts with. An owner who already chose keeps their choice: a click here is a
     * default for the next claim, never a change to somebody's plot behind their back.
     */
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

    /** Whether a world editor's edits are held inside the plot the player may build on. */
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

    /** Whether whoever may build on a plot may also break and build on its wall. */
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

    /** Leaving the editor. There is nothing behind it: the operator opened it off a command. */
    private void close(Player operator) {
        scheduler.entity(operator, operator::closeInventory);
    }

    /**
     * Write one line of the file, off the region thread, and read the folder again.
     *
     * <p>The reread is what makes the next draw show the new value, and it is also what makes the ground
     * have the last word: the reader settles every world against what it was generated with on the way
     * through, so a value on screen is a value this world is actually running on.
     *
     * <p>A write that could not happen is said in the console by the sheet, and the button keeps drawing
     * the value the file still holds. The operator sees their click did nothing, rather than a new number
     * over a file that never took it.
     */
    private void write(String world, List<String> path, Object value) {
        scheduler.async(() -> {
            if (sheet.write(world, path, value)) {
                worlds.reload();
            }
        });
    }

    /** One thing off the world as its file has it now, or nothing when the file is gone. */
    private <T> Optional<T> read(String world, Function<PlotWorldSpec, T> reading) {
        return worlds.find(world).map(reading);
    }

    /**
     * A name of something else: a template, or a currency.
     *
     * <p>Blank is allowed and means none, which is how an operator takes a starter layout off a world.
     */
    private static Optional<String> acceptName(String typed) {
        String trimmed = typed.trim();
        return trimmed.length() > LONGEST ? Optional.empty() : Optional.of(trimmed);
    }

    /** A currency the file could read back, or none at all. */
    private static Optional<String> acceptCurrency(String typed) {
        String trimmed = typed.trim();
        if (trimmed.isEmpty()) {
            return Optional.of("");
        }
        return CurrencyId.parse(trimmed).map(CurrencyId::id);
    }

    /**
     * An amount of money.
     *
     * <p>Refused rather than rounded when it is not a number. A price that read as zero because somebody
     * typed a comma is a world that gives its plots away, and nothing would say so.
     */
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

    /** How a price climbs, in the reader's words rather than the id the world file holds. */
    private static Keys wordFor(PlotPrice.Curve curve) {
        return switch (curve) {
            case FLAT -> Keys.WORLD_EDITOR_CURVES_FLAT;
            case LINEAR -> Keys.WORLD_EDITOR_CURVES_LINEAR;
            case GEOMETRIC -> Keys.WORLD_EDITOR_CURVES_GEOMETRIC;
        };
    }

    /** What a world does to somebody's game mode, in the reader's words. */
    private static Keys wordFor(ForcedGameMode.Mode mode) {
        return switch (mode) {
            case NONE -> Keys.WORLD_EDITOR_GAME_MODES_NONE;
            case SURVIVAL -> Keys.WORLD_EDITOR_GAME_MODES_SURVIVAL;
            case CREATIVE -> Keys.WORLD_EDITOR_GAME_MODES_CREATIVE;
            case ADVENTURE -> Keys.WORLD_EDITOR_GAME_MODES_ADVENTURE;
            case SPECTATOR -> Keys.WORLD_EDITOR_GAME_MODES_SPECTATOR;
        };
    }

    /** Who may visit, in the same words the plot's own setting uses. */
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
