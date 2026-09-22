package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.uxplima.plots.adapter.outbound.PluginSettings;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every crossing requirement seventeen names has a switch of its own.
 *
 * <p>{@code EverySwitchSwitchesSomethingTest} already holds the three sides this plugin owns: a switch
 * is declared, read by the listener that obeys it, and written in the file an operator edits. All three
 * agree with each other, and all three would go on agreeing with each other if the brief named a
 * fourteenth crossing that nobody built.
 *
 * <p>That is not a hypothetical failure in this repository. Requirement thirteen is a sentence with
 * thirty two flags in it and this plugin had thirty one: flying was in the brief, in no enum and in no
 * listener, and every guard was green. Requirement one names twelve things a world carries and
 * {@code PlotWorldSpec} carried eleven. Both were found by reading the brief's own sentence against the
 * code, and both had been true for months.
 *
 * <p>So this reads the sentence. Each of the brief's own words sits beside the switch it is, a word the
 * table cannot place is a red build, and the words are asked of the brief as well, so a table written
 * from a sentence cannot go on describing a sentence nobody has read since.
 *
 * <p>A switch this plugin has and the brief does not name is not a defect. Portals are ours: nothing in
 * the market guards them and an operator who runs a nether under a plot world needs them.
 */
final class EveryCrossingTheBriefNamesHasASwitchTest {

    private static final Path BRIEF = Path.of("..", "..", "uxm-briefs", "uxm-plots.md");

    /** Each of requirement seventeen's own words, beside the switch it is. */
    private static Map<String, String> whatTheBriefNames() {
        Map<String, String> named = new LinkedHashMap<>();
        named.put("Piston", "pistons");
        named.put("sticky piston", "stickyPistons");
        named.put("dispenser", "dispensers");
        named.put("dropper", "droppers");
        named.put("liquid flow", "liquids");
        named.put("fire spread", "fire");
        named.put("explosion", "explosions");
        // One switch for the two, and the brief writes them as one clause. A door standing on the line
        // and a trapdoor standing on it are the same hole in the same wall.
        named.put("trapdoor and door on the line", "doors");
        named.put("tree growth", "treeGrowth");
        named.put("falling block", "fallingBlocks");
        named.put("projectile", "projectiles");
        named.put("entity teleport", "entityTeleport");
        return named;
    }

    private static Set<String> switches() {
        return Arrays.stream(java.util.Objects.requireNonNull(PluginSettings.CrossBoundary.class.getRecordComponents()))
                .map(RecordComponent::getName)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
    }

    private static String requirementSeventeen() throws IOException {
        String brief = Files.readString(BRIEF, StandardCharsets.UTF_8);
        int at = brief.indexOf("17. **The cross boundary layer");
        assertThat(at)
                .describedAs("requirement seventeen is not where this guard looks for it, so the words"
                        + " below are describing a sentence nobody has read since")
                .isNotNegative();
        int next = brief.indexOf("\n18. ", at);
        return brief.substring(at, next < 0 ? brief.length() : next);
    }

    @Test
    @DisplayName("every crossing the brief names is a switch this plugin has")
    void everycrossingHasASwitch() {
        Set<String> have = switches();
        List<String> missing = new ArrayList<>();

        for (Map.Entry<String, String> named : whatTheBriefNames().entrySet()) {
            if (!have.contains(named.getValue())) {
                missing.add(named.getKey() + " (" + named.getValue() + ")");
            }
        }

        assertThat(missing)
                .describedAs("requirement seventeen names a crossing with no switch. Every other guard"
                        + " over these reads our own three sides and they would all stay green: the"
                        + " listener obeys what it declares, the file writes what is declared, and the"
                        + " thing nobody built is in none of the three.")
                .isEmpty();
    }

    @Test
    @DisplayName("every word this table places is a word the brief still writes")
    void thetableStillDescribesTheBrief() throws IOException {
        String requirement = requirementSeventeen();
        List<String> gone = new ArrayList<>();

        for (String word : whatTheBriefNames().keySet()) {
            // The brief wraps its lines, so the sentence is read with its line breaks folded away.
            if (!requirement.replaceAll("\\s+", " ").contains(word)) {
                gone.add(word);
            }
        }

        assertThat(gone)
                .describedAs("a word here is not in requirement seventeen any more. Either the brief was"
                        + " rewritten and this table is holding an old promise, or the word was never"
                        + " right. Read the requirement and fix the table.")
                .isEmpty();
    }

    @Test
    @DisplayName("nothing in the requirement is left unplaced, counting the commas the brief wrote")
    void nothingIsLeftUnplaced() throws IOException {
        String body = requirementSeventeen().replaceAll("\\s+", " ");
        String list = body.substring(body.indexOf("switch.**") + "switch.**".length());
        long items = Arrays.stream(list.split(","))
                .map(String::strip)
                .filter(item -> !item.isEmpty())
                .count();

        // Twelve clauses for thirteen things, because the brief writes the trapdoor and the door as one.
        // Counting is not enough on its own and it is not alone: the table above places each word. This
        // is what notices a word added to the sentence that the table never looked at.
        assertThat(items)
                .describedAs(
                        "requirement seventeen has %d comma separated clauses and this table places"
                                + " %d. A clause nobody placed is a crossing nobody built.",
                        items, whatTheBriefNames().size())
                .isEqualTo(whatTheBriefNames().size());
    }
}
