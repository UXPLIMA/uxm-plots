package com.uxplima.plots.adapter.inbound.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import com.uxplima.plots.adapter.outbound.EditorLayouts;
import com.uxplima.plots.adapter.outbound.contest.ContestFiles;
import com.uxplima.plots.adapter.outbound.contest.ContestSheet;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.plots.domain.contest.Repeat;
import com.uxplima.uxmlib.gui.GuiText;
import com.uxplima.uxmlib.gui.style.MenuTitles;
import com.uxplima.uxmlib.menu.EntityEditorLayout;
import com.uxplima.uxmlib.menu.EntityEditorView;
import com.uxplima.uxmlib.menu.Menus;
import com.uxplima.uxmlib.menu.property.CatalogTextPrompt;
import com.uxplima.uxmlib.menu.property.EditableProperty;
import com.uxplima.uxmlib.menu.property.NumberProperty;
import com.uxplima.uxmlib.menu.property.PropertyClick;
import com.uxplima.uxmlib.menu.property.TextProperty;
import com.uxplima.uxmlib.menu.property.ToggleProperty;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;
import org.jspecify.annotations.NullMarked;

/**
 * Building a contest in game, laid out by {@code editors/contest.conf}.
 *
 * <p><b>Every button writes one line of the contest's own file.</b> The file is the contest, so an editor
 * that kept its answers anywhere else would give an operator two contests: the one they read in the file
 * and the one that runs. {@link ContestSheet} does the writing and it writes back the very tree it read, so
 * the reward ladder, the jury and the operator's own comments are all still there afterwards.
 *
 * <p><b>The editor is opened on an id and never on a contest.</b> A contest read at the moment the window
 * opened is a contest one click out of date, and every button after the first would write the value it was
 * drawn with rather than the value on screen. An id does not go stale; everything else is read fresh on
 * every draw, through the same reader the rest of the plugin uses.
 *
 * <p><b>A button can only write a file the reader will still accept.</b> Every number is bounded, a name
 * cannot be emptied, and the entry mode offers the fresh plot pool only to a contest that has one. A file
 * this plugin refuses to read is a contest that disappears from the list with a line in the console, and an
 * operator who caused that by clicking a button in our own window would be right to call it a defect.
 *
 * <p>The writing happens on the async lane. A property's setter runs where the engine calls it, which is
 * the region ticking the viewer, and a file write there is the server waiting on a disk.
 */
@NullMarked
public final class ContestEditor {

    /** The editor this is, which is the name of its file under {@code editors/}. */
    public static final String EDITOR = "contest";

    /** The input point the operator's anvil, chat or sign choice is read under. */
    private static final String INPUT_KEY = "plots.contest-editor";

    /** Where the eleven buttons sit with no file of the operator's own. */
    private static final List<Integer> SLOTS = List.of(10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22);

    private static final int BACK_SLOT = 40;
    private static final int DELETE_SLOT = 44;
    private static final int ROWS = 5;

    /** The names the four number buttons look their steps up under in {@code editors/contest.conf}. */
    private static final String STEPS_CAPACITY = "capacity";

    private static final String STEPS_BUILDING = "building-hours";
    private static final String STEPS_LOCKED = "locked-hours";
    private static final String STEPS_JUDGING = "judging-hours";

    /** What those buttons step by when the operator has written nothing of their own. */
    private static final EditorLayouts.Steps CAPACITY = new EditorLayouts.Steps(1L, 10L, 0L, 10_000L);

    /** A phase that must last at least an hour, and a year at most. */
    private static final EditorLayouts.Steps HOURS = new EditorLayouts.Steps(1L, 24L, 1L, 8_760L);

    /** The locked phase alone may be nothing at all: a contest can go straight from building to judging. */
    private static final EditorLayouts.Steps LOCKED_HOURS = new EditorLayouts.Steps(1L, 24L, 0L, 8_760L);

    /** The longest a name, a theme or a description may be, so no button can write an unreadable tile. */
    private static final int LONGEST = 200;

    private final ContestFiles contests;
    private final ContestSheet sheet;
    private final GuiText guiText;
    private final Messages messages;
    private final Scheduler scheduler;
    private final CatalogTextPrompt prompt;
    private final EditorLayouts.Editor editor;
    private final EntityEditorView<String> view;

    public ContestEditor(
            Menus menus,
            GuiText guiText,
            ContestFiles contests,
            ContestSheet sheet,
            EditorLayouts layouts,
            CatalogTextPrompt prompt,
            Messages messages,
            Scheduler scheduler) {
        Objects.requireNonNull(menus, "menus");
        this.guiText = Objects.requireNonNull(guiText, "guiText");
        this.contests = Objects.requireNonNull(contests, "contests");
        this.sheet = Objects.requireNonNull(sheet, "sheet");
        this.prompt = Objects.requireNonNull(prompt, "prompt");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.editor = Objects.requireNonNull(layouts, "layouts").read(EDITOR, shipped());
        this.view = EntityEditorView.<String>builder()
                .menus(menus)
                .guiText(guiText)
                .layout(editor.layout())
                // Centred, like every chest title of ours: the client draws a title from a fixed origin
                // and offers no alignment, so the arithmetic is the only way it reads from the middle.
                .title((viewer, id) ->
                        MenuTitles.centre(drawn(viewer, Keys.CONTEST_EDITOR_TITLE, Map.of("contest", id))))
                .valueLore(Keys.CONTEST_EDITOR_VALUE.path())
                .backName(Keys.CONTEST_EDITOR_BACK.path())
                .properties(this::buttonsOf)
                .onBack(this::close)
                .onDelete(
                        Keys.CONTEST_EDITOR_DELETE.path(),
                        Keys.CONTEST_EDITOR_DELETE_CONFIRM.path(),
                        this::deleteContest)
                .build();
    }

    /** Open the editor on a contest, or say there is no such contest. */
    public void open(Player operator, String id) {
        Objects.requireNonNull(operator, "operator");
        Objects.requireNonNull(id, "id");
        if (contests.find(id).isEmpty()) {
            messages.send(operator, Keys.CONTEST_NO_SUCH, Text.placeholder("input", id));
            return;
        }
        view.open(operator, id);
    }

    /** The view, so a test can resolve a slot to the button drawn there without firing a click. */
    public EntityEditorView<String> view() {
        return view;
    }

    /** What the window looks like with no file: five rows, eleven buttons, back and delete on the last. */
    private static EntityEditorLayout shipped() {
        return new EntityEditorLayout(
                ROWS,
                SLOTS,
                BACK_SLOT,
                OptionalInt.of(DELETE_SLOT),
                Material.ARROW,
                Material.BARRIER,
                Material.BLACK_STAINED_GLASS_PANE);
    }

    /**
     * The eleven buttons, read off the contest as the file has it right now.
     *
     * <p>A contest whose file went under the open window has no buttons rather than eleven empty ones. The
     * operator is looking at something that no longer exists, and drawing values for it would invite them
     * to write one back into a file nothing would read.
     */
    private List<EditableProperty> buttonsOf(String id) {
        ContestSpec contest = contests.find(id).orElse(null);
        if (contest == null) {
            return List.of();
        }
        List<EditableProperty> buttons = new ArrayList<>();
        buttons.add(line(
                id,
                Keys.CONTEST_EDITOR_NAME,
                Keys.CONTEST_EDITOR_NAME_PROMPT,
                Material.NAME_TAG,
                ContestSpec::name,
                List.of("name"),
                true));
        buttons.add(line(
                id,
                Keys.CONTEST_EDITOR_THEME,
                Keys.CONTEST_EDITOR_THEME_PROMPT,
                Material.PAINTING,
                ContestSpec::theme,
                List.of("theme"),
                false));
        buttons.add(line(
                id,
                Keys.CONTEST_EDITOR_DESCRIPTION,
                Keys.CONTEST_EDITOR_DESCRIPTION_PROMPT,
                Material.BOOK,
                ContestSpec::description,
                List.of("description"),
                false));
        buttons.add(switched(
                id,
                Keys.CONTEST_EDITOR_HIDE_THEME,
                Material.ENDER_EYE,
                ContestSpec::hideThemeUntilBuilding,
                List.of("hide-theme-until-building")));
        buttons.add(switched(
                id,
                Keys.CONTEST_EDITOR_HIDE_BUILDER,
                Material.PLAYER_HEAD,
                ContestSpec::hideBuilderUntilResult,
                List.of("hide-builder-until-result")));
        buttons.add(entryMode(id, contest));
        buttons.add(number(
                id,
                Keys.CONTEST_EDITOR_CAPACITY,
                Material.CHEST,
                STEPS_CAPACITY,
                CAPACITY,
                ContestSpec::capacity,
                List.of("capacity")));
        buttons.add(number(
                id,
                Keys.CONTEST_EDITOR_BUILDING,
                Material.BRICKS,
                STEPS_BUILDING,
                HOURS,
                spec -> spec.schedule().building().toHours(),
                List.of("schedule", "building-hours")));
        buttons.add(number(
                id,
                Keys.CONTEST_EDITOR_LOCKED,
                Material.IRON_DOOR,
                STEPS_LOCKED,
                LOCKED_HOURS,
                spec -> spec.schedule().locked().toHours(),
                List.of("schedule", "locked-hours")));
        buttons.add(number(
                id,
                Keys.CONTEST_EDITOR_JUDGING,
                Material.WRITABLE_BOOK,
                STEPS_JUDGING,
                HOURS,
                spec -> spec.schedule().judging().toHours(),
                List.of("schedule", "judging-hours")));
        buttons.add(repeat(id));
        return List.copyOf(buttons);
    }

    /** A line of words the operator types. */
    private EditableProperty line(
            String id,
            Keys label,
            Keys asking,
            Material icon,
            Function<ContestSpec, String> reading,
            List<String> path,
            boolean required) {
        return shown(new TextProperty(
                INPUT_KEY,
                label.path(),
                asking.path(),
                icon,
                () -> read(id, reading).orElse(""),
                typed -> accept(typed, required),
                typed -> write(id, path, typed.trim()),
                prompt,
                scheduler));
    }

    /** A yes or no. */
    private EditableProperty switched(
            String id, Keys label, Material icon, Function<ContestSpec, Boolean> reading, List<String> path) {
        return shown(ToggleProperty.ofBoolean(
                label.path(),
                icon,
                () -> read(id, reading).orElse(Boolean.FALSE),
                (viewer, on) -> word(
                        viewer, Boolean.TRUE.equals(on) ? Keys.CONTEST_EDITOR_YES : Keys.CONTEST_EDITOR_NO, Map.of()),
                on -> write(id, path, on),
                scheduler));
    }

    /** A number the operator clicks up and down, between the bounds their own file names. */
    private EditableProperty number(
            String id,
            Keys label,
            Material icon,
            String named,
            EditorLayouts.Steps shipped,
            Function<ContestSpec, Number> reading,
            List<String> path) {
        EditorLayouts.Steps steps = editor.stepsFor(named, shipped);
        return shown(new NumberProperty(
                label.path(),
                icon,
                () -> read(id, reading).map(Number::longValue).orElse(steps.min()),
                steps.step(),
                steps.shift(),
                steps.min(),
                steps.max(),
                value -> write(id, path, value),
                scheduler));
    }

    /**
     * What an entrant enters with.
     *
     * <p>A contest with no pool of ground is offered only its own mode. Writing {@code fresh-plot} into a
     * file that names no pool makes a contest the reader refuses, and the operator would watch their
     * contest drop out of the list because they clicked a button in our window.
     */
    private EditableProperty entryMode(String id, ContestSpec contest) {
        List<EntryMode> offered =
                contest.ground().isPresent() ? List.of(EntryMode.values()) : List.of(EntryMode.OWN_PLOT);
        return shown(new ToggleProperty<>(
                Keys.CONTEST_EDITOR_ENTRY_MODE.path(),
                Material.OAK_DOOR,
                offered,
                () -> read(id, ContestSpec::mode).orElse(EntryMode.OWN_PLOT),
                (viewer, mode) -> word(viewer, Keys.CONTEST_EDITOR_ENTRY_MODE_VALUE, Map.of("mode", mode.id())),
                mode -> write(id, List.of("entry-mode"), mode.id()),
                scheduler));
    }

    /** How often it comes round again. */
    private EditableProperty repeat(String id) {
        return shown(new ToggleProperty<>(
                Keys.CONTEST_EDITOR_REPEAT.path(),
                Material.CLOCK,
                List.of(Repeat.values()),
                () -> read(id, spec -> spec.schedule().repeat()).orElse(Repeat.ONCE),
                (viewer, repeat) -> word(viewer, Keys.CONTEST_EDITOR_REPEAT_VALUE, Map.of("repeat", repeat.id())),
                repeat -> write(id, List.of("schedule", "repeat"), repeat.id()),
                scheduler));
    }

    /**
     * Take the contest away, which is deleting its file.
     *
     * <p>Nothing that was won goes with it. An archived build and a result are their own records and this
     * touches neither: a contest an operator removes is a contest that stops running, not a season nobody
     * can look back at.
     */
    private void deleteContest(Player operator, String id) {
        scheduler.async(() -> {
            boolean gone = sheet.delete(id);
            contests.reload();
            messages.send(
                    operator,
                    gone ? Keys.CONTEST_EDITOR_DELETED : Keys.CONTEST_EDITOR_NOT_WRITTEN,
                    Text.placeholder("contest", id));
        });
    }

    /** Leaving the editor. There is nothing behind it: the operator opened it off a command. */
    private void close(Player operator) {
        scheduler.entity(operator, operator::closeInventory);
    }

    /**
     * Write one line of the file, off the region thread, and read the folder again.
     *
     * <p>The reread is what makes the next draw show the new value: the editor reads a contest through the
     * same reader everything else does, so a value on screen is a value in the file and there is no third
     * copy anywhere that could disagree with either.
     *
     * <p>A write that could not happen is said in the console by the sheet, and the button keeps drawing
     * the value the file still holds. That is the honest answer: the operator sees their click did nothing,
     * rather than a new number over a file that never took it.
     */
    private void write(String id, List<String> path, Object value) {
        scheduler.async(() -> {
            if (sheet.write(id, path, value)) {
                contests.reload();
            }
        });
    }

    /** One thing off the contest as the file has it now, or nothing when the file is gone. */
    private <T> Optional<T> read(String id, Function<ContestSpec, T> reading) {
        return contests.find(id).map(reading);
    }

    /**
     * Whether a typed line may be written.
     *
     * <p>A name is what a player reads and the reader refuses a contest with none, so a blank one is
     * refused here rather than written and then lost. A theme and a description may be blank: that is how
     * an operator says there is none.
     */
    private static Optional<String> accept(String typed, boolean required) {
        String trimmed = typed.trim();
        if (required && trimmed.isEmpty()) {
            return Optional.empty();
        }
        return trimmed.length() > LONGEST ? Optional.empty() : Optional.of(trimmed);
    }

    private Component drawn(Player viewer, Keys key, Map<String, String> placeholders) {
        return guiText.text(viewer, key.path(), placeholders);
    }

    /** A catalogue line with nothing left of its markup, which is what a plain valued button wants. */
    private String word(Player viewer, Keys key, Map<String, String> placeholders) {
        return PlainTextComponentSerializer.plainText().serialize(drawn(viewer, key, placeholders));
    }

    /**
     * A button whose current value is drawn by one line of ours.
     *
     * <p>The engine draws a value it is not handed already painted by putting it through the editor's value
     * line under the name {@code value}, and {@code value} is a colour role of {@code theme.conf}. The
     * style pass eats a role when the catalogue loads, long before any value exists, so that name can
     * never reach the line and the number would simply not be there. {@link Messages} says so in the log,
     * which is how this was found rather than shipped.
     *
     * <p>So the line is drawn here instead, under a name no role owns, and every button of this editor goes
     * through it: one line, one shape, and no button that reads differently from the ten beside it.
     */
    private EditableProperty shown(EditableProperty button) {
        return new Shown(button);
    }

    /** {@link #shown}, as a class, because an anonymous one cannot carry the reason. */
    private final class Shown implements EditableProperty {

        private final EditableProperty button;

        private Shown(EditableProperty button) {
            this.button = Objects.requireNonNull(button, "button");
        }

        @Override
        public String label() {
            return button.label();
        }

        @Override
        public String valueLore(Player viewer) {
            return button.valueLore(viewer);
        }

        @Override
        public Optional<Component> drawnValue(Player viewer) {
            return Optional.of(
                    guiText.text(viewer, Keys.CONTEST_EDITOR_VALUE.path(), Map.of("shown", button.valueLore(viewer))));
        }

        @Override
        public String action() {
            return button.action();
        }

        @Override
        public Material icon() {
            return button.icon();
        }

        @Override
        public void onClick(PropertyClick click) {
            button.onClick(click);
        }
    }
}
