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

@NullMarked
public final class ContestEditor {

    public static final String EDITOR = "contest";

    private static final String INPUT_KEY = "plots.contest-editor";

    private static final List<Integer> SLOTS = List.of(10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25, 28, 29);

    private static final int BACK_SLOT = 40;
    private static final int DELETE_SLOT = 44;
    private static final int ROWS = 5;

    private static final String STEPS_CAPACITY = "capacity";

    private static final String STEPS_BUILDING = "building-hours";
    private static final String STEPS_LOCKED = "locked-hours";
    private static final String STEPS_JUDGING = "judging-hours";
    private static final String STEPS_PUBLIC_SHARE = "public-share";
    private static final String STEPS_STOOD_FOR = "must-have-stood-for-seconds";

    private static final EditorLayouts.Steps CAPACITY = new EditorLayouts.Steps(1L, 10L, 0L, 10_000L);

    private static final EditorLayouts.Steps HOURS = new EditorLayouts.Steps(1L, 24L, 1L, 8_760L);

    private static final EditorLayouts.Steps LOCKED_HOURS = new EditorLayouts.Steps(1L, 24L, 0L, 8_760L);

    private static final EditorLayouts.Steps PERCENT = new EditorLayouts.Steps(5L, 5L, 0L, 100L);

    private static final EditorLayouts.Steps STOOD_FOR = new EditorLayouts.Steps(10L, 6L, 0L, 86_400L);

    private static final double HUNDRED = 100.0d;

    private static final Pattern NODE = Pattern.compile("[A-Za-z0-9._*-]+");

    private static final Pattern SPACES = Pattern.compile("\\s+");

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

    public void open(Player operator, String id) {
        Objects.requireNonNull(operator, "operator");
        Objects.requireNonNull(id, "id");
        if (contests.find(id).isEmpty()) {
            messages.send(operator, Keys.CONTEST_NO_SUCH, Text.placeholder("input", id));
            return;
        }
        view.open(operator, id);
    }

    public EntityEditorView<String> view() {
        return view;
    }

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

    private EditableProperty entryMode(String id, ContestSpec contest) {
        if (contest.ground().isEmpty()) {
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

    private EditableProperty juryPermission(String id) {
        return values.shown(new TextProperty(
                INPUT_KEY,
                Keys.CONTEST_EDITOR_JURY_PERMISSION.path(),
                Keys.CONTEST_EDITOR_JURY_PERMISSION_PROMPT.path(),
                Material.LECTERN,
                () -> read(id, spec -> spec.judging().juryPermission()).orElse(""),
                typed -> acceptNode(typed, read(id, ContestSpec::judging)),
                typed -> write(id, List.of("judging", "jury-permission"), typed),
                prompt,
                scheduler));
    }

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

    private void close(Player operator) {
        scheduler.entity(operator, operator::closeInventory);
    }

    private void write(String id, List<String> path, Object value) {
        write(id, Map.of(path, value));
    }

    private void write(String id, Map<List<String>, Object> lines) {
        scheduler.async(() -> {
            if (sheet.write(id, lines)) {
                contests.reload();
            }
        });
    }

    private <T> Optional<T> read(String id, Function<ContestSpec, T> reading) {
        return contests.find(id).map(reading);
    }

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

    private static Keys wordFor(Repeat repeat) {
        return switch (repeat) {
            case ONCE -> Keys.CONTEST_EDITOR_REPEATS_ONCE;
            case WEEKLY -> Keys.CONTEST_EDITOR_REPEATS_WEEKLY;
            case MONTHLY -> Keys.CONTEST_EDITOR_REPEATS_MONTHLY;
        };
    }

    private static Keys wordFor(Afterwards afterwards) {
        return switch (afterwards) {
            case RETURN_TO_THE_POOL -> Keys.CONTEST_EDITOR_AFTERWARDS_POOL;
            case LEAVE_WITH_THE_ENTRANT -> Keys.CONTEST_EDITOR_AFTERWARDS_KEPT;
        };
    }

    private String word(Player viewer, Keys key, Map<String, String> placeholders) {
        return values.word(viewer, key.path(), placeholders);
    }

    private static String shownFee(Money fee) {
        return fee.amount().stripTrailingZeros().toPlainString() + " "
                + fee.currency().id();
    }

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

    static Map<List<String>, Object> feeLines(String accepted) {
        List<String> words = List.of(SPACES.split(accepted));
        double amount = Double.parseDouble(words.get(0));
        if (words.size() == 1) {
            return Map.of(List.of("entry-fee", "amount"), amount);
        }
        return Map.of(List.of("entry-fee", "amount"), amount, List.of("entry-fee", "currency"), words.get(1));
    }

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
