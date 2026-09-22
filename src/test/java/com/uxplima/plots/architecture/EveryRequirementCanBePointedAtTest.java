package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every numbered requirement is one a test says out loud that it proves.
 *
 * <p>The owner asked how much of this plugin is finished. Counting features answered nothing useful: the
 * brief's eighty seven requirements have all been written for months, and the twelve slices before this
 * one found a contest entry fee nobody charged, a sale that made two prices out of nothing, a transport
 * that leaked a connection per reload, reports outliving the plot they were about, and two windows the
 * brief names that did not exist. <b>Written is not the same as proven, and nothing here could tell the
 * two apart.</b>
 *
 * <p>So this counts the only thing that can be counted honestly: a requirement a test names. Not whether
 * the feature exists, not whether some test happens to touch it, but whether somebody can be pointed at
 * the file that proves it. Everything else is an opinion about a tree too big to hold in a head.
 *
 * <p><b>The floor only goes up.</b> It is not a target and hitting it proves nothing on its own; it is a
 * ratchet, so the answer to the owner's question is a number the build prints rather than a guess, and it
 * cannot quietly get worse. A slice that claims a requirement raises it by one and says so.
 *
 * <p><b>A number written in prose is read as a claim, so never write one you are not claiming.</b> A guard
 * that said "requirement eighty seven is not claimed here" put eighty seven into this count, which is the
 * one kind of error that makes the number read better than the truth. Say it without the number: the
 * clause, the sentence, the thing it asks for. The reader loses nothing and the count stays honest.
 *
 * <p>A citation is a sentence, not a tag. The guards that carry one say which requirement and why that
 * guard is the thing that proves it, because a number on its own rots the first time the brief is
 * renumbered and a reader cannot tell a real claim from a stale one.
 *
 * <p><b>And a sentence wraps.</b> A citation whose number fell onto the next line of a javadoc was
 * invisible here, because the word and the number were separated by a newline, a star and a space. That
 * is the safe direction to be wrong in and it is still wrong: the claim was real, the guard proved it,
 * and the count said nobody had. The continuation is folded back into a space before anything is read.
 */
final class EveryRequirementCanBePointedAtTest {

    private static final Path BRIEF = Path.of("..", "..", "uxm-briefs", "uxm-plots.md");

    private static final Path TESTS = Path.of("src", "test", "java");

    /** A numbered requirement of the brief: a number, a full stop, and a bold headline. */
    private static final Pattern REQUIREMENT = Pattern.compile("(?m)^(\\d{1,2})\\. \\*\\*(.+?)\\*\\*");

    /** A test saying which requirement it is about, in words the way everything else here is written. */
    private static final Pattern CITES = Pattern.compile("[Rr]equirements? ((?:[a-z]+[\\s-]){0,3}[a-z]+)");

    /**
     * How many requirements are claimed today.
     *
     * <p>Raise it when a slice claims one. Never lower it: a citation that goes away is either a guard
     * that was deleted or a claim somebody quietly took back, and both are worth a red build.
     */
    private static final int CLAIMED_SO_FAR = 61;

    private static final Map<String, Integer> WORDS = words();

    private static Map<String, Integer> words() {
        Map<String, Integer> said = new LinkedHashMap<>();
        String[] ones = {
            "one",
            "two",
            "three",
            "four",
            "five",
            "six",
            "seven",
            "eight",
            "nine",
            "ten",
            "eleven",
            "twelve",
            "thirteen",
            "fourteen",
            "fifteen",
            "sixteen",
            "seventeen",
            "eighteen",
            "nineteen"
        };
        for (int at = 0; at < ones.length; at++) {
            said.put(ones[at], at + 1);
        }
        // Ninety is here and the brief stops at eighty seven, which is the point: without it a claim
        // about requirement ninety reads as no claim at all, and the test that reports claims the brief
        // does not have could never fire for one.
        String[] tens = {"twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"};
        for (int at = 0; at < tens.length; at++) {
            said.put(tens[at], (at + 2) * 10);
        }
        return Map.copyOf(said);
    }

    /**
     * The number a phrase like "sixty seven" says, or nothing when it says no number.
     *
     * <p><b>It stops at the first word that is not a number.</b> Summing every number word in the phrase
     * was the first version and it read citations as requirements nobody had claimed: "requirement twenty
     * six wants three ways" became twenty nine, and "requirement seventy one names seven" became seventy
     * eight. Both of those were then audited as false citations and nearly withdrawn, when what was wrong
     * was the reader.
     *
     * <p>That is the worst shape an error in a counter can take. It did not only miscount: it invented
     * claims that were never made and hid the two that were.
     */
    private static int numberIn(String phrase) {
        int total = 0;
        boolean any = false;
        for (String word : phrase.toLowerCase(java.util.Locale.ROOT).split("[\\s-]+", -1)) {
            // Punctuation stripped, so "eighty-five," and "eighty five:" read the same as the words. The
            // pattern above stops at a colon anyway, but a reader that depends on that is a reader one
            // comma away from being wrong.
            Integer part = WORDS.get(word.replaceAll("[^a-z]", ""));
            if (part == null) {
                break;
            }
            total += part;
            any = true;
        }
        return any ? total : 0;
    }

    /** Every numbered requirement of the brief, by number. */
    private static Map<Integer, String> everyRequirement() throws IOException {
        Map<Integer, String> found = new LinkedHashMap<>();
        Matcher numbered = REQUIREMENT.matcher(Files.readString(BRIEF, StandardCharsets.UTF_8));
        while (numbered.find()) {
            int at = Integer.parseInt(numbered.group(1));
            if (at >= 1 && at <= 87) {
                found.put(at, numbered.group(2));
            }
        }
        return found;
    }

    /**
     * One file with its javadoc line breaks folded away, so a citation that wraps is still one sentence.
     *
     * <p>"and requirement" at the end of a line and "seventy three" at the start of the next is the
     * ordinary shape of a paragraph that has been written properly, and it read as no citation at all.
     */
    private static String unwrapped(String source) {
        return source.replaceAll("\\n\\s*\\*\\s?", " ");
    }

    /** Every requirement a test names, with the files that name it. */
    private static Map<Integer, Set<String>> everyClaim() throws IOException {
        Map<Integer, Set<String>> claimed = new LinkedHashMap<>();
        try (Stream<Path> walking = Files.walk(TESTS)) {
            for (Path file : walking.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList()) {
                if (file.getFileName().toString().equals("EveryRequirementCanBePointedAtTest.java")) {
                    // This file's own comments quote the numbers that went wrong, so that the next reader
                    // can see the shape. Reading itself, it claims them.
                    continue;
                }
                Matcher cites = CITES.matcher(unwrapped(Files.readString(file, StandardCharsets.UTF_8)));
                while (cites.find()) {
                    int at = numberIn(cites.group(1));
                    if (at > 0) {
                        // Every number a test says, and not only the ones that happen to be real. Filtered
                        // to the brief's range here, a claim about requirement eighty nine simply vanished
                        // and the test below could never see one: a break that wrote exactly that failed
                        // the count instead, which is the right build going red for the wrong reason.
                        claimed.computeIfAbsent(at, one -> new TreeSet<>())
                                .add(file.getFileName().toString());
                    }
                }
            }
        }
        return claimed;
    }

    @Test
    @DisplayName("the number of requirements a test claims never goes down")
    void theclaimsOnlyGrow() throws IOException {
        Map<Integer, String> brief = everyRequirement();
        long claimed = everyClaim().keySet().stream().filter(brief::containsKey).count();

        assertThat(claimed)
                .describedAs("a claim that goes away is a guard somebody deleted or a claim somebody took"
                        + " back, and both are worth a red build. Raise the floor when a slice claims one,"
                        + " and say in the entry which requirement it was")
                .isGreaterThanOrEqualTo(CLAIMED_SO_FAR);
    }

    @Test
    @DisplayName("every requirement a test claims is one the brief actually numbers")
    void everyclaimIsReal() throws IOException {
        Map<Integer, String> brief = everyRequirement();
        List<String> unreal = new ArrayList<>();

        for (Map.Entry<Integer, Set<String>> claim : everyClaim().entrySet()) {
            if (!brief.containsKey(claim.getKey())) {
                unreal.add(claim.getValue() + " claims requirement " + claim.getKey() + ", which the brief"
                        + " does not have");
            }
        }

        // The half that makes the count worth anything. Without it a renumbered brief leaves every
        // citation pointing somewhere else and the number above stays reassuringly high.
        assertThat(unreal)
                .describedAs("a citation is only evidence while it points at something. The brief is a"
                        + " file somebody edits, and a claim about requirement ninety is a claim about"
                        + " nothing")
                .isEmpty();
    }

    @Test
    @DisplayName("a citation is read as the number it says and not as the sentence around it")
    void anumberStopsWhereTheSentenceStarts() {
        // The reader that summed every number word in the phrase turned "requirement twenty six wants
        // three ways" into twenty nine and "requirement seventy one names seven" into seventy eight. Both
        // were then audited as false citations and nearly withdrawn, when what was wrong was the reader.
        assertThat(numberIn("twenty six wants three ways"))
                .describedAs("a counter that invents claims nobody made is worse than one that misses"
                        + " some: it hides the two that were made and puts two that were not in their"
                        + " place")
                .isEqualTo(26);
        assertThat(numberIn("seventy one names seven")).isEqualTo(71);
        assertThat(numberIn("eighty five: every window draws a form")).isEqualTo(85);
        assertThat(numberIn("nothing at all")).isZero();
    }

    @Test
    @DisplayName("a citation that wraps onto the next line of a javadoc is still a citation")
    void acitationSurvivesALineBreak() {
        // The shape every paragraph in this repository is written in. Before the fold, the word and its
        // number were separated by a newline, a star and a space, and the claim was not counted at all.
        String wrapped = " * 32 }}, was invisible to it, and requirement" + System.lineSeparator()
                + " * seventy three names them in the same breath as the prices."
                + System.lineSeparator();
        Matcher cites = CITES.matcher(unwrapped(wrapped));

        assertThat(cites.find())
                .describedAs("a citation is a sentence and a sentence wraps, so a reader that stops at the"
                        + " end of a line reads a properly written paragraph as saying nothing")
                .isTrue();
        assertThat(numberIn(cites.group(1))).isEqualTo(73);
    }

    @Test
    @DisplayName("the brief is read, so the count is not a walk over an empty file")
    void thebriefIsRead() throws IOException {
        Map<Integer, String> brief = everyRequirement();

        assertThat(brief)
                .describedAs("the brief numbers eighty seven requirements, so a reader that finds a"
                        + " handful has stopped reading rather than found a shorter brief")
                .hasSize(87);
        assertThat(brief.get(85))
                .describedAs("and it reads them in the right order rather than by accident")
                .startsWith("Every window draws a native Floodgate form");
    }
}
