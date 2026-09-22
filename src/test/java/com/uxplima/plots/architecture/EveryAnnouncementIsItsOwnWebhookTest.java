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
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every event that can be announced has an address of its own, a message of its own, and a switch of its
 * own.
 *
 * <p>Requirement eighty two, in those words. Three things per event, and the reason for all three is the
 * same: a server that wants its contest results in one channel and its reports in another cannot be given
 * one address, and a server that wants the results and not the reports cannot be given one switch.
 *
 * <p>An event with no block in the shipped file is the failure worth catching, and it is invisible. The
 * announcement fires, the reader finds nothing for it, nothing is sent and nothing is logged. An operator
 * who wanted that event in a channel writes the block from memory, gets the name slightly wrong, and finds
 * out only that it still does not work.
 *
 * <p>The other direction matters too. A block in the file for an event the code no longer announces is a
 * channel an operator has set up and will wait on for ever, and there is nothing anywhere to tell them.
 *
 * <p>The shipped addresses are empty, which is the switch that matters most: a plugin that shipped a URL
 * would be a plugin posting somebody else's server into a channel on first boot.
 */
final class EveryAnnouncementIsItsOwnWebhookTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path KINDS = MAIN.resolve(Path.of("domain", "notice", "Announcement.java"));

    private static final Path SHIPPED = Path.of("src", "main", "resources", "discord.conf");

    private static final Path BRIEF = Path.of("..", "..", "uxm-briefs", "uxm-plots.md");

    /**
     * Each of requirement eighty two's own words, beside the event it is.
     *
     * <p>The two sides below agree with each other and would go on agreeing if the brief named an eighth
     * event that nobody built: the enum would not have it, the file would not have it, and both scans
     * read only those two. That is how thirty one of requirement thirteen's thirty two flags passed
     * every guard for months.
     */
    private static java.util.Map<String, String> whatTheBriefNames() {
        java.util.Map<String, String> named = new java.util.LinkedHashMap<>();
        named.put("A contest announced", "contest-announced");
        named.put("judging opened", "judging-opened");
        named.put("a result", "contest-result");
        named.put("a report filed", "report-filed");
        named.put("a report decided", "report-decided");
        named.put("a plot claimed", "plot-claimed");
        named.put("a plot sold", "plot-sold");
        return named;
    }

    /** Requirement eighty two, as it stands in the brief today, with its line breaks folded away. */
    private static String requirementEightyTwo() throws IOException {
        String brief = Files.readString(BRIEF, StandardCharsets.UTF_8);
        int at = brief.indexOf("82. **One webhook per event");
        assertThat(at)
                .describedAs("requirement eighty two is not where this guard looks for it, so the words"
                        + " below are describing a sentence nobody has read since")
                .isNotNegative();
        int next = brief.indexOf("\n83. ", at);
        return brief.substring(at, next < 0 ? brief.length() : next).replaceAll("\\s+", " ");
    }

    /** A constant of the enum: a name on its own line, with or without the comma the last one lacks. */
    private static final Pattern A_KIND = Pattern.compile("(?m)^    ([A-Z][A-Z_]*)\\s*(?:,|;|$)");

    /** A block of the shipped file: a name at one indent, opening a brace. */
    private static final Pattern A_BLOCK = Pattern.compile("(?m)^([a-z][a-z-]*) \\{");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** Every event this plugin can announce, by the name the file would use for it. */
    private static Set<String> everyEvent() throws IOException {
        Set<String> found = new LinkedHashSet<>();
        Matcher named = A_KIND.matcher(codeOf(KINDS));
        while (named.find()) {
            found.add(named.group(1).toLowerCase(java.util.Locale.ROOT).replace('_', '-'));
        }
        return found;
    }

    /** Every block the shipped file carries. */
    private static Set<String> everyBlock() throws IOException {
        Set<String> found = new LinkedHashSet<>();
        Matcher block = A_BLOCK.matcher(Files.readString(SHIPPED, StandardCharsets.UTF_8));
        while (block.find()) {
            found.add(block.group(1));
        }
        return found;
    }

    @Test
    @DisplayName("every event the brief names is one this plugin can announce")
    void everyeventTheBriefNamesExists() throws IOException {
        Set<String> have = everyEvent();
        List<String> missing = new ArrayList<>();

        for (java.util.Map.Entry<String, String> named : whatTheBriefNames().entrySet()) {
            if (!have.contains(named.getValue())) {
                missing.add(named.getKey() + " (" + named.getValue() + ")");
            }
        }

        assertThat(missing)
                .describedAs("requirement eighty two names an event this plugin cannot announce. An"
                        + " operator reading the brief sets a channel up for it and waits.")
                .isEmpty();
    }

    @Test
    @DisplayName("every word this table places is a word the brief still writes")
    void thetableStillDescribesTheBrief() throws IOException {
        String requirement = requirementEightyTwo();
        List<String> gone = new ArrayList<>();

        for (String word : whatTheBriefNames().keySet()) {
            if (!requirement.contains(word)) {
                gone.add(word);
            }
        }

        assertThat(gone)
                .describedAs("a word here is not in requirement eighty two any more. Either the brief was"
                        + " rewritten and this table is holding an old promise, or the word was never"
                        + " right.")
                .isEmpty();
    }

    @Test
    @DisplayName("every event the code can announce has a block in the shipped file")
    void everyeventIsInTheFile() throws IOException {
        Set<String> blocks = everyBlock();
        List<String> missing = new ArrayList<>();

        for (String event : everyEvent()) {
            if (!blocks.contains(event)) {
                missing.add(event + " can be announced and the file offers nothing to announce it with");
            }
        }

        assertThat(missing)
                .describedAs("the announcement fires, the reader finds nothing, nothing is sent and"
                        + " nothing is logged. The operator writes the block from memory and finds out"
                        + " only that it still does not work")
                .isEmpty();
    }

    @Test
    @DisplayName("every block in the shipped file is an event the code can announce")
    void everyblockIsAnEvent() throws IOException {
        Set<String> events = everyEvent();
        List<String> dead = new ArrayList<>();

        for (String block : everyBlock()) {
            if (!events.contains(block)) {
                dead.add(block + " is a block in the file and nothing announces it");
            }
        }

        // The other direction, and it costs somebody a morning: a channel set up and waited on for ever,
        // with nothing anywhere to say the event it names is not one this plugin has.
        assertThat(dead)
                .describedAs("a block for an event nothing fires is a channel an operator will wait on")
                .isEmpty();
    }

    @Test
    @DisplayName("each block carries its own address, message and switch")
    void eachblockHasAllThree() throws IOException {
        String file = Files.readString(SHIPPED, StandardCharsets.UTF_8);
        List<String> thin = new ArrayList<>();

        Matcher block = A_BLOCK.matcher(file);
        while (block.find()) {
            int to = file.indexOf("\n}", block.end());
            String inside = file.substring(block.end(), to < 0 ? file.length() : to);
            for (String part : List.of("enabled", "url", "message")) {
                if (!inside.contains(part + " ")) {
                    thin.add(block.group(1) + " has no " + part + " of its own");
                }
            }
        }

        assertThat(thin)
                .describedAs("a server that wants its results in one channel and its reports in another"
                        + " cannot be given one address, and one that wants the results and not the"
                        + " reports cannot be given one switch")
                .isEmpty();
    }

    @Test
    @DisplayName("no address is shipped, whatever else the file says")
    void noaddressIsShipped() throws IOException {
        String file = Files.readString(SHIPPED, StandardCharsets.UTF_8);
        List<String> filled = new ArrayList<>();

        int number = 0;
        for (String line : file.split("\n", -1)) {
            number++;
            String said = line.strip();
            if (said.startsWith("url") && !said.replace(" ", "").equals("url=\"\"")) {
                filled.add("line " + number + " ships an address");
            }
        }

        // The switch that matters most. A plugin that shipped a URL would post somebody else's server into
        // a channel on first boot, and the operator would find out from whoever owns the channel.
        assertThat(filled)
                .describedAs("an address is a credential, and one in a shipped file is one nobody chose")
                .isEmpty();
    }

    @Test
    @DisplayName("the sweep above reads the events and the file it says it reads")
    void thesweepReadsBoth() throws IOException {
        assertThat(everyEvent())
                .describedAs("this plugin announces contests, reports, claims and sales, so a reader that"
                        + " finds one has stopped reading")
                .hasSizeGreaterThan(4);
        try (Stream<Path> walking = Files.walk(Path.of("src", "main", "resources"))) {
            assertThat(walking.filter(path -> path.getFileName().toString().equals("discord.conf"))
                            .count())
                    .describedAs("and the file it reads is the one that ships")
                    .isEqualTo(1);
        }
    }
}
