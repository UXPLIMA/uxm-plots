package com.uxplima.plots.adapter.inbound.gui;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;

import com.uxplima.plots.adapter.outbound.EditorLayouts;
import com.uxplima.plots.adapter.outbound.EntryModeWords;
import com.uxplima.plots.adapter.outbound.contest.ContestFiles;
import com.uxplima.plots.adapter.outbound.contest.ContestSheet;
import com.uxplima.plots.application.message.Keys;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.contest.Afterwards;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.EntryMode;
import com.uxplima.plots.domain.contest.Judging;
import com.uxplima.plots.domain.contest.Repeat;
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
 * Building a contest in game, laid out by {@code editor/contest.conf}.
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

    /** The editor this is, which is the name of its file under {@code editor/}. */
    public static final String EDITOR = "contest";

    /** The input point the operator's anvil, chat or sign choice is read under. */
    private static final String INPUT_KEY = "plots.contest-editor";

    /**
     * Where the buttons sit with no file of the operator's own: one slot for every button the editor can
     * draw, which is sixteen when the contest hands out its own ground and fifteen when it does not.
     */
    private static final List<Integer> SLOTS = List.of(10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29);

    private static final int BACK_SLOT = 40;
    private static final int DELETE_SLOT = 44;
    private static final int ROWS = 5;

    /** The names the four number buttons look their steps up under in {@code editor/contest.conf}. */
    private static final String STEPS_CAPACITY = "capacity";

    private static final String STEPS_BUILDING = "building-hours";
    private static final String STEPS_LOCKED = "locked-hours";
    private static final String STEPS_JUDGING = "judging-hours";
    private static final String STEPS_PUBLIC_SHARE = "public-share";
    private static final String STEPS_STOOD_FOR = "must-have-stood-for-seconds";

    /** What those buttons step by when the operator has written nothing of their own. */
    private static final EditorLayouts.Steps CAPACITY = new EditorLayouts.Steps(1L, 10L, 0L, 10_000L);

    /** A phase that must last at least an hour, and a year at most. */
    private static final EditorLayouts.Steps HOURS = new EditorLayouts.Steps(1L, 24L, 1L, 8_760L);

    /** The locked phase alone may be nothing at all: a contest can go straight from building to judging. */
    private static final EditorLayouts.Steps LOCKED_HOURS = new EditorLayouts.Steps(1L, 24L, 0L, 8_760L);

    /** A share of the score, in whole percent. */
    private static final EditorLayouts.Steps PERCENT = new EditorLayouts.Steps(5L, 5L, 0L, 100L);

    /** How long a voter stands in an entry before they may judge it: nothing at all, up to a day. */
    private static final EditorLayouts.Steps STOOD_FOR = new EditorLayouts.Steps(10L, 6L, 0L, 86_400L);

    /** A whole percent, which is how an operator thinks about a share and how the button draws one. */
    private static final double HUNDRED = 100.0d;

    /** A permission node is one word: letters, digits, dots, dashes and underscores. */
    private static final Pattern NODE = Pattern.compile("[A-Za-z0-9._*-]+");

    /** What stands between an amount and its currency when an operator types a fee. */
    private static final Pattern SPACES = Pattern.compile("\\s+");

    /** The longest a name, a theme or a description may be, so no button can write an unreadable tile. */
    private static final int LONGEST = 200;

    private final ContestFiles contests;
    private final ContestSheet sheet;
    private final EditorValues values;
    private final Messages messages;
    private final Scheduler scheduler;
    private final CatalogTextPrompt prompt;
    private final EditorLayouts.Editor editor;
    private final EntityEditorView<String> view;

    public ContestEditor(
            Menus menus,
            GuiText guiText,
            java.util.function.Supplier<com.uxplima.uxmlib.text.style.Theme> theme,
            ContestFiles contests,
            ContestSheet sheet,
            EditorLayouts layouts,
            CatalogTextPrompt prompt,
            Messages messages,
            Scheduler scheduler) {
        Objects.requireNonNull(menus, "menus");
        this.values = new EditorValues(Objects.requireNonNull(guiText, "guiText"), theme, "contest.editor");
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
                // Handed over as written. The engine lays an editor's title out the way the theme's menu-titles
                // says, on every open, and a Bedrock form reads the same title as plain words: padding put in
                // here would keep a title centred that the operator asked to sit left, and show up as spaces
                // at the start of the form.
                // The contest's name, which is what the operator calls it; the id is its file name.
                .title((viewer, id) -> drawn(
                        viewer,
                        Keys.CONTEST_EDITOR_TITLE,
                        Map.of(
                                "contest",
                                contests.find(id).map(ContestSpec::name).orElse(id))))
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

    /** What the window looks like with no file: five rows, three rows of buttons, back and delete on the last. */
    private static EntityEditorLayout shipped() {
        return new EntityEditorLayout(
                ROWS,
                SLOTS,
                BACK_SLOT,
                OptionalInt.of(DELETE_SLOT),
                Material.FEATHER,
                Material.TNT,
                Material.GRAY_STAINED_GLASS_PANE);
    }

    /**
     * The buttons, read off the contest as the file has it right now.
     *
     * <p>Every setting a contest holds as one value has one. What a contest holds as a list, the reward
     * ladder, the effect lists, the named jury and the categories, stays in the file: a chest window is no
     * place to write a ladder, and {@link ContestSheet} writes back the very tree it read, so those lists are
     * still there after every click here.
     *
     * <p>A contest whose file went under the open window has no buttons rather than empty ones. The
     * operator is looking at something that no longer exists, and drawing values for it would invite them
     * to write one back into a file nothing would read.
     */
    List<EditableProperty> buttonsOf(String id) {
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
        buttons.add(fee(id));
        buttons.add(publicShare(id, contest.judging()));
        buttons.add(number(
                id,
                Keys.CONTEST_EDITOR_STOOD_FOR,
                Material.SPYGLASS,
                STEPS_STOOD_FOR,
                STOOD_FOR,
                spec -> spec.judging().mustHaveStoodFor().toSeconds(),
                List.of("judging", "must-have-stood-for-seconds")));
        buttons.add(juryPermission(id));
        contest.ground().ifPresent(ground -> buttons.add(afterwards(id)));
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
        return values.shown(new TextProperty(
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
        return values.shown(ToggleProperty.ofBoolean(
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
        return values.shown(new NumberProperty(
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
        if (contest.ground().isEmpty()) {
            // One mode is not a toggle. A toggle of one state threw, and took the whole editor with it, so the
            // shipped example contest, which names no pool, could not be opened in game at all. The button
            // shows the mode and says, when clicked, what a second one needs.
            return values.shown(new com.uxplima.uxmlib.menu.property.ActionProperty(
                    Keys.CONTEST_EDITOR_ENTRY_MODE.path(),
                    Material.OAK_DOOR,
                    viewer -> word(
                            viewer,
                            Keys.CONTEST_EDITOR_ENTRY_MODE_VALUE,
                            Map.of("mode", EntryModeWords.of(EntryMode.OWN_PLOT, messages, viewer))),
                    (viewer, reopen) -> messages.send(viewer, Keys.CONTEST_EDITOR_ENTRY_MODE_ONE)));
        }
        List<EntryMode> offered = List.of(EntryMode.values());
        return values.shown(new ToggleProperty<>(
                Keys.CONTEST_EDITOR_ENTRY_MODE.path(),
                Material.OAK_DOOR,
                offered,
                () -> read(id, ContestSpec::mode).orElse(EntryMode.OWN_PLOT),
                (viewer, mode) -> word(
                        viewer,
                        Keys.CONTEST_EDITOR_ENTRY_MODE_VALUE,
                        Map.of("mode", EntryModeWords.of(mode, messages, viewer))),
                mode -> write(id, List.of("entry-mode"), mode.id()),
                scheduler));
    }

    /** How often it comes round again. */
    private EditableProperty repeat(String id) {
        return values.shown(new ToggleProperty<>(
                Keys.CONTEST_EDITOR_REPEAT.path(),
                Material.CLOCK,
                List.of(Repeat.values()),
                () -> read(id, spec -> spec.schedule().repeat()).orElse(Repeat.ONCE),
                (viewer, repeat) -> word(viewer, wordFor(repeat), Map.of()),
                repeat -> write(id, List.of("schedule", "repeat"), repeat.id()),
                scheduler));
    }

    /**
     * What it costs to enter, typed as an amount and a currency.
     *
     * <p>One button for two lines of the file, because a fee is only a fee when it has both. A contest that
     * is free holds no currency the reader keeps, so two buttons would draw a blank currency beside a zero
     * and the operator could not see what they had written into either.
     */
    private EditableProperty fee(String id) {
        return values.shown(new TextProperty(
                INPUT_KEY,
                Keys.CONTEST_EDITOR_FEE.path(),
                Keys.CONTEST_EDITOR_FEE_PROMPT.path(),
                Material.GOLD_INGOT,
                () -> read(id, spec -> spec.fee().map(ContestEditor::shownFee).orElse("0"))
                        .orElse("0"),
                ContestEditor::acceptFee,
                accepted -> write(id, feeLines(accepted)),
                prompt,
                scheduler));
    }

    /**
     * How much of the score the public decides, in whole percent. The jury has the rest.
     *
     * <p>Both shares are written in one save, because the reader refuses a file whose shares do not add up
     * to one. A contest that names no jury is held at the whole score: a jury share with nobody to cast it
     * is a contest the reader refuses, and every entry in it would score short of what it earned.
     */
    private EditableProperty publicShare(String id, Judging judging) {
        EditorLayouts.Steps steps = editor.stepsFor(STEPS_PUBLIC_SHARE, PERCENT);
        long lowest = judging.namesAJury() ? steps.min() : (long) HUNDRED;
        return values.shown(new NumberProperty(
                Keys.CONTEST_EDITOR_PUBLIC_SHARE.path(),
                Material.BELL,
                () -> read(id, spec -> Math.round(spec.judging().publicShare() * HUNDRED))
                        .orElse((long) HUNDRED),
                steps.step(),
                steps.shift(),
                Math.min(lowest, (long) HUNDRED),
                Math.min(steps.max(), (long) HUNDRED),
                percent -> write(
                        id,
                        Map.of(
                                List.of("judging", "public-share"), percent / HUNDRED,
                                List.of("judging", "jury-share"), (HUNDRED - percent) / HUNDRED)),
                scheduler));
    }

    /**
     * The node that makes somebody a judge.
     *
     * <p>It may be emptied only while the jury has no share, or while the file names judges one by one. A
     * jury worth part of the score with nobody on it is a contest the reader refuses.
     */
    private EditableProperty juryPermission(String id) {
        return values.shown(new TextProperty(
                INPUT_KEY,
                Keys.CONTEST_EDITOR_JURY_PERMISSION.path(),
                Keys.CONTEST_EDITOR_JURY_PERMISSION_PROMPT.path(),
                // Not a helmet: armour drew its armour points under the tile.
                Material.LECTERN,
                () -> read(id, spec -> spec.judging().juryPermission()).orElse(""),
                typed -> acceptNode(typed, read(id, ContestSpec::judging)),
                typed -> write(id, List.of("judging", "jury-permission"), typed),
                prompt,
                scheduler));
    }

    /** What becomes of the ground a contest handed out, once judging closes. */
    private EditableProperty afterwards(String id) {
        return values.shown(new ToggleProperty<>(
                Keys.CONTEST_EDITOR_AFTERWARDS.path(),
                Material.GRASS_BLOCK,
                List.of(Afterwards.values()),
                () -> read(
                                id,
                                spec -> spec.ground()
                                        .map(ground -> ground.afterwards())
                                        .orElse(Afterwards.DEFAULT))
                        .orElse(Afterwards.DEFAULT),
                (viewer, after) -> word(viewer, wordFor(after), Map.of()),
                after -> write(id, List.of("fresh-plots", "afterwards"), after.id()),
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
        write(id, Map.of(path, value));
    }

    /** Several lines in one save, for the settings the reader only accepts together. */
    private void write(String id, Map<List<String>, Object> lines) {
        scheduler.async(() -> {
            if (sheet.write(id, lines)) {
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
        return values.drawn(viewer, key.path(), placeholders);
    }

    /** How often a contest comes round, in the reader's words rather than the id its file holds. */
    private static Keys wordFor(Repeat repeat) {
        return switch (repeat) {
            case ONCE -> Keys.CONTEST_EDITOR_REPEATS_ONCE;
            case WEEKLY -> Keys.CONTEST_EDITOR_REPEATS_WEEKLY;
            case MONTHLY -> Keys.CONTEST_EDITOR_REPEATS_MONTHLY;
        };
    }

    /** What becomes of the plots, in the reader's words. */
    private static Keys wordFor(Afterwards afterwards) {
        return switch (afterwards) {
            case RETURN_TO_THE_POOL -> Keys.CONTEST_EDITOR_AFTERWARDS_POOL;
            case LEAVE_WITH_THE_ENTRANT -> Keys.CONTEST_EDITOR_AFTERWARDS_KEPT;
        };
    }

    private String word(Player viewer, Keys key, Map<String, String> placeholders) {
        return values.word(viewer, key.path(), placeholders);
    }

    /** A fee as the button draws it: the amount and the currency, the way the operator types one. */
    private static String shownFee(Money fee) {
        return fee.amount().stripTrailingZeros().toPlainString() + " "
                + fee.currency().id();
    }

    /**
     * A fee the file could read back: nothing or zero for free, or an amount and a currency.
     *
     * <p>Refused rather than guessed when it is anything else. A fee that read as free because somebody
     * typed a comma is a contest that takes nothing from the people it pays, and nothing would say so.
     */
    static Optional<String> acceptFee(String typed) {
        List<String> words = List.of(SPACES.split(typed.trim()));
        if (words.size() == 1 && (words.get(0).isEmpty() || isZero(words.get(0)))) {
            return Optional.of("0");
        }
        if (words.size() != 2) {
            return Optional.empty();
        }
        try {
            BigDecimal amount = new BigDecimal(words.get(0));
            if (amount.signum() < 0) {
                return Optional.empty();
            }
            if (amount.signum() == 0) {
                return Optional.of("0");
            }
            return CurrencyId.parse(words.get(1)).map(currency -> amount.toPlainString() + " " + currency.id());
        } catch (NumberFormatException notANumber) {
            return Optional.empty();
        }
    }

    /** The lines an accepted fee writes: the amount always, the currency when there is one. */
    static Map<List<String>, Object> feeLines(String accepted) {
        List<String> words = List.of(SPACES.split(accepted));
        double amount = Double.parseDouble(words.get(0));
        if (words.size() == 1) {
            return Map.of(List.of("entry-fee", "amount"), amount);
        }
        return Map.of(List.of("entry-fee", "amount"), amount, List.of("entry-fee", "currency"), words.get(1));
    }

    /**
     * A jury node the file could read back and the reader would still accept.
     *
     * <p>Blank is allowed only where the jury is worth nothing or is named one by one, because a jury with a
     * share and nobody on it is a contest the reader refuses.
     */
    static Optional<String> acceptNode(String typed, Optional<Judging> judging) {
        String trimmed = typed.trim();
        if (trimmed.isEmpty()) {
            boolean stillNamed = judging.map(
                            now -> !now.juryVotes() || !now.jury().isEmpty())
                    .orElse(Boolean.FALSE);
            return stillNamed ? Optional.of("") : Optional.empty();
        }
        return trimmed.length() <= LONGEST && NODE.matcher(trimmed).matches() ? Optional.of(trimmed) : Optional.empty();
    }

    private static boolean isZero(String written) {
        try {
            return new BigDecimal(written).signum() == 0;
        } catch (NumberFormatException notANumber) {
            return false;
        }
    }
}
