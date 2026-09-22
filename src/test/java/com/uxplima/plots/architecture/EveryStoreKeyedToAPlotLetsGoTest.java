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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A plot given back takes everything keyed to it with it.
 *
 * <p>A plot is a square on a grid. The next player to claim it gets the same id, so anything left in a
 * store under that id becomes theirs: four and a half stars for a build they never saw, a visit count that
 * puts an empty square on the front page, a guestbook of somebody else's conversations.
 *
 * <p>That list is the point of {@code AbandonPlot.run} and it has been wrong twice. Ratings and visits
 * were added first. <b>Reports were found missing in slice 98</b>, which meant a build handed back with an
 * open report kept it and the member of staff working the queue teleported to the next owner's plot and
 * decided on it. <b>The merge was found missing here</b>, and it is the worst of them: a merge answers
 * every question about a member with the root's plot and asks nobody who owns either, so a group that
 * outlives one member tells the next player to claim that square that it belongs to somebody else, with
 * their flags and their trust list, and no command about the square reaches the square.
 *
 * <p>Both were found by a sweep and neither by reading the method, which reads correctly: it is a list of
 * five or six lines that all look alike, and a missing one looks like nothing at all.
 *
 * <p>So the list is asked of the ports rather than written here. A store that grows a way to forget a plot
 * tomorrow is on this list the day it grows one, and the person who adds it finds out from the build
 * rather than from a player.
 *
 * <p><b>The call is checked against the field it is made on, not the name of the verb.</b> The first
 * version of this guard asked whether the method body contained {@code .forget(id)}, and five of these
 * stores spell their verb {@code forget}: taking {@code reports.forget(id)} out left {@code ratings},
 * {@code visits}, {@code notes} and {@code tips} spelling it, and the guard passed on the exact defect it
 * was written for. That is the same mistake {@code EveryPortMethodIsCalledTest} had, found and fixed one
 * slice earlier, written again here by the person who had just fixed it. It is worth the sentence: a name
 * is not an identity, and in a tree this size the common verbs are common everywhere.
 */
final class EveryStoreKeyedToAPlotLetsGoTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path PORTS = MAIN.resolve(Path.of("application", "port"));

    private static final Path ABANDON = MAIN.resolve(Path.of("application", "AbandonPlot.java"));

    /** A way to let a plot go: one verb, one argument, and that argument is the plot. */
    private static final Pattern LETS_GO = Pattern.compile("(?m)^\\s*void (\\w+)\\(PlotId \\w+\\);");

    /**
     * What is keyed to a plot and outlives it on purpose.
     *
     * <p>Written out because it is a decision rather than a shape. A contest place is worn by the build
     * for ever, and the brief says so: a winner who sells their plot has not sold the honour. Nothing else
     * is on this list and nothing should be added to it without a line in the brief to point at.
     */
    private static final List<String> KEPT_ON_PURPOSE = List.of("ContestResultRepository");

    private static String codeOf(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "");
    }

    /** One method body, counted out by braces. */
    private static String bodyOf(String code, String signature) {
        int at = code.indexOf(signature);
        assertThat(at)
                .describedAs(
                        "there is no method matching '%s' any more, so this guard is reading"
                                + " something that is not there",
                        signature)
                .isNotNegative();
        int open = code.indexOf('{', at);
        int depth = 0;
        for (int index = open; index < code.length(); index++) {
            char character = code.charAt(index);
            if (character == '{') {
                depth++;
            } else if (character == '}') {
                depth--;
                if (depth == 0) {
                    return code.substring(open, index + 1);
                }
            }
        }
        throw new IllegalStateException("the method " + signature + " has no closing brace");
    }

    /** Every port that can be told to let one plot go, by port name and verb. */
    private static Map<String, String> everyWayToLetGo() throws IOException {
        Map<String, String> found = new LinkedHashMap<>();
        try (Stream<Path> walking = Files.walk(PORTS)) {
            for (Path file : walking.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList()) {
                String name = file.getFileName().toString().replace(".java", "");
                if (KEPT_ON_PURPOSE.contains(name)) {
                    continue;
                }
                String code = codeOf(file);
                if (!code.contains("interface ")) {
                    continue;
                }
                Matcher verb = LETS_GO.matcher(code);
                while (verb.find()) {
                    found.put(name, verb.group(1));
                }
            }
        }
        return found;
    }

    /** What this use case calls the store of that port, so a verb is checked against its own field. */
    private static String fieldHolding(String port) throws IOException {
        Matcher held = Pattern.compile("private final " + port + " (\\w+);").matcher(codeOf(ABANDON));
        return held.find() ? held.group(1) : "";
    }

    @Test
    @DisplayName("every store that can let one plot go is told to when a plot is given back")
    void everystoreIsTold() throws IOException {
        String giving = bodyOf(codeOf(ABANDON), "public Outcome run(UUID player, PlotId id)");
        List<String> keeping = new ArrayList<>();

        for (Map.Entry<String, String> port : everyWayToLetGo().entrySet()) {
            // The plot's own store deletes rather than forgets, and it is the subject rather than a
            // bystander. The merge is reached through a seam, because three classes may name that store
            // and this use case is not one of them.
            if (port.getKey().equals("PlotRepository") || port.getKey().equals("MergeRepository")) {
                continue;
            }
            String field = fieldHolding(port.getKey());
            if (field.isEmpty()) {
                keeping.add(port.getKey() + " is not held at all, so nothing can tell it");
                continue;
            }
            if (!giving.contains(field + "." + port.getValue() + "(id)")) {
                keeping.add(port.getKey() + "." + port.getValue() + " is never told");
            }
        }

        assertThat(keeping)
                .describedAs("a plot is a square on a grid and the next player to claim it gets the same"
                        + " id, so anything left under that id becomes theirs")
                .isEmpty();
    }

    @Test
    @DisplayName("the group holding it is broken up before anything else is written")
    void thegroupGoesFirst() throws IOException {
        String giving = bodyOf(codeOf(ABANDON), "public Outcome run(UUID player, PlotId id)")
                .replaceAll("\\s+", "");

        assertThat(giving.indexOf("unmerge.accept("))
                .describedAs("a merged view answers a member with its root, so every line below reads the"
                        + " wrong plot until the group lets go. It is also the one of these with no filter"
                        + " behind it: the next owner is told their own ground is somebody else's")
                .isNotNegative()
                .isLessThan(giving.indexOf("plots.delete(id)"));
    }

    @Test
    @DisplayName("nothing is let go until the refusals are past")
    void arefusalLetsNothingGo() throws IOException {
        String giving = bodyOf(codeOf(ABANDON), "public Outcome run(UUID player, PlotId id)")
                .replaceAll("\\s+", "");

        // A member of the plot who types the command is refused, and a refusal that had already emptied
        // the guestbook would be the worst kind: the command said no and the plot is ruined anyway.
        assertThat(giving.lastIndexOf("returnnewOutcome.NotTheOwner("))
                .describedAs("every refusal comes before the first store is touched")
                .isNotNegative()
                .isLessThan(giving.indexOf("unmerge.accept("));
    }

    @Test
    @DisplayName("the sweep above finds the ports it says it reads")
    void thesweepFindsThePorts() throws IOException {
        Map<String, String> ways = everyWayToLetGo();

        // Without this the guard above passes by having nothing to demand, which a change to how a port
        // spells the verb would do to it quietly.
        assertThat(ways)
                .describedAs("this plugin keeps ratings, visits, a guestbook, tips, reports, signs and"
                        + " letting offers against a plot id")
                .hasSizeGreaterThan(5);
        assertThat(ways).containsKeys("RatingRepository", "ReportRepository", "SaleRepository");
    }
}
