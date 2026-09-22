package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.uxplima.plots.domain.safety.ItemRule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every item that takes a server down is checked for, switched on its own, and named when it is taken.
 *
 * <p>Requirement twenty is a list of seven: a crash book, a broken firework, an illegal stack, an
 * unbreakable item, a suspicious potion, an overpowered attribute and a custom skull texture. A list is
 * the easiest kind of requirement to half build, because six of seven looks exactly like seven until the
 * day somebody hands out the one nobody wrote.
 *
 * <p>So the seven are read off {@code ItemRule} rather than written here, and each one has to be three
 * things. A branch in {@code ItemCheck} that asks about it. A line in the shipped file, so an operator can
 * find it. And its own question in that branch, because requirement twenty one is that each switches off
 * alone: a check that asked whether any rule was on would turn the whole list on with one of them.
 *
 * <p><b>And the item is named before it is taken.</b> Emptying a stack empties it: a stack read after its
 * amount is set to nothing answers that it is air, so the console line that is the only record of an item
 * disappearing out of somebody's inventory said a rule had been broken by nothing at all. That line is
 * how an operator tells a rule doing its job from a rule that is too tight, and it is the same mistake in
 * a different room as a picture taken after the reset it was meant to photograph.
 */
final class EveryCrashItemIsItsOwnSwitchTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path CHECK = MAIN.resolve(Path.of("domain", "safety", "ItemCheck.java"));

    private static final Path LISTENER =
            MAIN.resolve(Path.of("adapter", "inbound", "listener", "CrashItemListener.java"));

    private static final Path CONFIG = Path.of("src", "main", "resources", "config.conf");

    /** A rule written in the shipped file: {@code crash-book = false} under the rules block. */
    private static final Pattern WRITTEN = Pattern.compile("(?m)^\\s{4}([a-z-]+)\\s*=\\s*(?:true|false)\\s*$");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    @Test
    @DisplayName("every rule there is has a branch that asks about it")
    void everyruleIsChecked() throws IOException {
        String code = codeOf(CHECK).replaceAll("\\s+", "");
        List<String> unchecked = new ArrayList<>();

        for (ItemRule rule : ItemRule.values()) {
            if (!code.contains("Optional.of(ItemRule." + rule.name() + ")")) {
                unchecked.add(rule.name());
            }
        }

        assertThat(unchecked)
                .describedAs("a rule nothing answers with is a rule an operator can turn on and watch do"
                        + " nothing, and the item it was about goes on being handed round")
                .isEmpty();
    }

    @Test
    @DisplayName("every rule is asked its own question, so turning one off leaves the rest")
    void everyruleSwitchesAlone() throws IOException {
        String code = codeOf(CHECK).replaceAll("\\s+", "");
        List<String> shared = new ArrayList<>();

        for (ItemRule rule : ItemRule.values()) {
            // Requirement twenty one, read on this list. A check that asked whether any rule was on would
            // be seven switches wired to one, and the server whose one client mod makes huge books would
            // have to turn all of it off.
            if (!code.contains("asked(limits,ItemRule." + rule.name() + ")")) {
                shared.add(rule.name());
            }
        }

        assertThat(shared)
                .describedAs("each one switches off on its own, or an operator keeping six of them has to"
                        + " give up the seventh as well")
                .isEmpty();
    }

    @Test
    @DisplayName("every rule is in the shipped file, and the shipped file holds nothing else")
    void everyruleIsShipped() throws IOException {
        Set<String> written = rulesInTheFile();
        List<String> missing = new ArrayList<>();
        List<String> dead = new ArrayList<>();

        for (ItemRule rule : ItemRule.values()) {
            if (!written.contains(rule.id())) {
                missing.add(rule.id());
            }
        }
        for (String name : written) {
            if (ItemRule.parse(name).isEmpty()) {
                dead.add(name);
            }
        }

        assertThat(missing)
                .describedAs(
                        "a rule with no line is a rule nobody can turn on, and nothing anywhere says" + " it is there")
                .isEmpty();
        assertThat(dead)
                .describedAs("and a line with no rule is a switch that does nothing, which teaches an"
                        + " operator that the whole file is ignored")
                .isEmpty();
    }

    @Test
    @DisplayName("the item is named before it is taken, or the console says a rule was broken by air")
    void theitemIsNamedBeforeItIsTaken() throws IOException {
        String taking = codeOf(LISTENER).replaceAll("\\s+", "");

        int read = taking.indexOf("Materialwas=stack.getType();");
        int taken = taking.indexOf("stack.setAmount(0);");

        assertThat(read)
                .describedAs("the type has to be kept before the stack is emptied, because an emptied"
                        + " stack answers that it is air")
                .isNotNegative()
                .isLessThan(taken);
        assertThat(taking)
                .describedAs("and the kept one is what the line carries. Reading the stack again after"
                        + " taking it is the same mistake with an extra step.")
                .contains("holder.getName(),broken.get().id(),was);");
    }

    @Test
    @DisplayName("the item is taken rather than the event refused on its own")
    void theitemIsTaken() throws IOException {
        String taking = codeOf(LISTENER).replaceAll("\\s+", "");

        // Cancelling alone leaves the book in the hotbar and the next click is the same event again,
        // which on a busy server is the same check a hundred times a second for ever.
        assertThat(taking)
                .describedAs("refusing the click without taking the item is a check that never ends")
                .contains("stack.setAmount(0);");
    }

    @Test
    @DisplayName("there are seven of them, so a list that quietly shrank is a red build")
    void thereAreSevenOfThem() {
        assertThat(ItemRule.values())
                .describedAs("requirement twenty names seven and this is the count, so a rule deleted"
                        + " rather than switched off is a decision somebody has to make on purpose")
                .hasSize(7);
    }

    /** Every rule the shipped file names, read out of the rules block alone. */
    private static Set<String> rulesInTheFile() throws IOException {
        String file = Files.readString(CONFIG, StandardCharsets.UTF_8);
        int from = file.indexOf("crash-items {");
        assertThat(from)
                .describedAs("the shipped file has a crash items block, so a read that finds none is broken")
                .isPositive();
        int rules = file.indexOf("rules {", from);
        int to = file.indexOf("\n  }", rules);

        Set<String> found = new LinkedHashSet<>();
        Matcher written = WRITTEN.matcher(file.substring(rules, to < 0 ? file.length() : to));
        while (written.find()) {
            found.add(written.group(1));
        }
        return found;
    }
}
