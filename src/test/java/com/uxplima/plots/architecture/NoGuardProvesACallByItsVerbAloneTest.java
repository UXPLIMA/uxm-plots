package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A guard proves a call by who it is made on, not by what it is called.
 *
 * <p>This is the only test here whose subject is the other tests, and it exists because the same mistake
 * was made twice in two consecutive slices, the second time by the person who had just fixed the first.
 *
 * <p>{@code EveryPortMethodIsCalledTest} asked whether anything in the tree contained {@code .close(}.
 * Something did: a build session is closed in a command, and {@code Estate.close} was added, never called
 * by the root, and read as used. The plugin leaked a Redis connection, a thread pool and a live
 * subscription once per reload for as long as that took to notice.
 *
 * <p>One slice later, {@code EveryStoreKeyedToAPlotLetsGoTest} was written to prove that giving a plot
 * back reaches every store keyed to it. It asked whether the method contained {@code .forget(id)}. Five of
 * those stores spell the verb {@code forget}, so taking the reports line out left four others spelling it
 * and the new guard passed on the exact defect it had been written for.
 *
 * <p><b>Neither was caught by reading. Both were caught by breaking.</b> That is the argument for this
 * file: reading a guard back tells you what it was meant to say, and only the machine can tell you that
 * the word it is looking for is a word nine other things in the tree also say.
 *
 * <p>Which verbs are ambiguous is counted rather than listed. A verb three or more different receivers
 * call is one a guard cannot use on its own, and that list grows with the plugin: a name that is
 * distinctive today is not once somebody writes a third class that answers to it.
 */
final class NoGuardProvesACallByItsVerbAloneTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path GUARDS = Path.of("src", "test", "java", "com", "uxplima", "plots", "architecture");

    /** A call made on something: the receiver, then the verb. */
    private static final Pattern A_CALL = Pattern.compile("\\b([a-z]\\w*)\\.([a-z]\\w*)\\(");

    /**
     * A guard demanding a call, written as the verb and nothing else.
     *
     * <p>Only {@code contains}. The other direction is the safe one: a {@code doesNotContain} on a bare
     * verb is too strict rather than too weak, so it fails loudly on something harmless instead of passing
     * quietly on something that matters, and a guard that fails loudly gets fixed the same morning.
     */
    private static final Pattern PROVES_A_CALL = Pattern.compile("\\.contains\\(\\s*\"(\\.?)([a-z]\\w*)\\(\"");

    /** How many different receivers have to spell a verb before it stops proving anything on its own. */
    private static final int AMBIGUOUS_AT = 3;

    private static List<Path> everyFileUnder(Path root) throws IOException {
        try (Stream<Path> walking = Files.walk(root)) {
            return walking.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList();
        }
    }

    /** Every verb this plugin calls, with the receivers that call it. */
    private static Map<String, Set<String>> whoSpellsWhat() throws IOException {
        Map<String, Set<String>> spelling = new LinkedHashMap<>();
        for (Path file : everyFileUnder(MAIN)) {
            Matcher call = A_CALL.matcher(Files.readString(file, StandardCharsets.UTF_8));
            while (call.find()) {
                spelling.computeIfAbsent(call.group(2), verb -> new LinkedHashSet<>())
                        .add(call.group(1));
            }
        }
        return spelling;
    }

    @Test
    @DisplayName("no guard demands a call by a verb that several things spell")
    void noguardAsksForAVerbAlone() throws IOException {
        Map<String, Set<String>> spelling = whoSpellsWhat();
        List<String> vague = new ArrayList<>();

        for (Path guard : everyFileUnder(GUARDS)) {
            if (guard.getFileName().toString().equals("NoGuardProvesACallByItsVerbAloneTest.java")) {
                // The examples in this file's own comment are the two that were wrong, quoted so the next
                // reader can see the shape. Reading itself would report them as offenders.
                continue;
            }
            Matcher asked = PROVES_A_CALL.matcher(Files.readString(guard, StandardCharsets.UTF_8));
            while (asked.find()) {
                Set<String> receivers = spelling.getOrDefault(asked.group(2), Set.of());
                if (receivers.size() >= AMBIGUOUS_AT) {
                    vague.add(guard.getFileName() + " demands '" + asked.group(1) + asked.group(2) + "(', which "
                            + receivers.size() + " different things in this plugin spell");
                }
            }
        }

        assertThat(vague)
                .describedAs(
                        "a guard that finds the word on somebody else's object is a guard that passes"
                                + " on the defect it was written for, and it has happened twice. Name the thing"
                                + " the call is made on: '%s'",
                        "sales.remove(id)")
                .isEmpty();
    }

    @Test
    @DisplayName("the counting behind that rule reads this plugin rather than an empty tree")
    void thecountingIsReal() throws IOException {
        Map<String, Set<String>> spelling = whoSpellsWhat();

        // Without this the guard above passes by finding every verb unique, which is what a walk that
        // reads nothing looks like from inside.
        assertThat(spelling)
                .describedAs("this plugin is a few hundred files of calls, so a count that finds a handful"
                        + " of verbs has stopped reading")
                .hasSizeGreaterThan(200);
        assertThat(spelling.getOrDefault("forget", Set.of()))
                .describedAs("forget is the verb that proved the point: it is how nine different stores"
                        + " spell letting go of something")
                .hasSizeGreaterThanOrEqualTo(AMBIGUOUS_AT);
        assertThat(spelling.keySet())
                .describedAs("and the common ones the two failures were about are all in it")
                .contains("close", "save", "forget");
    }

    @Test
    @DisplayName("a guard naming what it calls on is not reported")
    void anamedReceiverIsFine() throws IOException {
        Map<String, Set<String>> spelling = whoSpellsWhat();

        // The rule has to let the right shape through or it is a rule nobody can satisfy. These two are
        // the fixes made when this was found, and they must not read as offenders.
        assertThat(PROVES_A_CALL
                        .matcher("assertThat(code).contains(\"ratings.forget(id)\");")
                        .find())
                .describedAs("a call with its receiver written in front of it is exactly what this asks"
                        + " for, and the pattern must not match it")
                .isFalse();
        assertThat(PROVES_A_CALL
                        .matcher("assertThat(code).contains(\"forget(\");")
                        .find())
                .describedAs("and the bare form must match, or the guard above reports nothing for ever")
                .isTrue();
        assertThat(spelling.getOrDefault("close", Set.of()).size())
                .describedAs("close is ambiguous in this plugin, which is the fact the first failure" + " turned on")
                .isGreaterThanOrEqualTo(2);
    }
}
