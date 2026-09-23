package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Scoring by category is something somebody can actually do.
 *
 * <p>Requirement sixty two says a jury member scores by category and may change a score until judging
 * closes. Every part of that was built except the part a player touches. {@code JudgeEntry.judge} has
 * taken a score per category since it was written, it refuses a jury that misses one, the contest file
 * declares its categories and the vote record holds a map.
 *
 * <p><b>And the only caller in the plugin handed it one number under {@code overall}.</b> So a jury on a
 * contest with three categories was refused by the plugin's own rule: score all of them or none, and there
 * was no way to score all of them. The feature was complete in every layer except the one that can be
 * reached from inside the game, which is the shape three slices of this sweep have now found and the
 * reason this guard asks about the call rather than the code behind it.
 *
 * <p>Requirement fifty nine is the other half. The vote tour teleported the voter and said one line in the
 * chat. Showing the scorecard is what the requirement says the tour does, and it is also the only place a
 * card can come from without knowing a command.
 */
final class AJuryCanScoreByCategoryTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path CARD = MAIN.resolve(Path.of("adapter", "inbound", "gui", "ScorecardMenu.java"));

    private static final Path COMMAND = MAIN.resolve(Path.of("adapter", "inbound", "command", "ContestCommand.java"));

    private static final Path WINDOW = Path.of("src", "main", "resources", "menus", "scorecard.conf");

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

    @Test
    @DisplayName("something in this plugin scores every category a contest names")
    void everycategoryCanBeScored() throws IOException {
        String card = codeOf(CARD);

        // The contest decides what is scored, read off the spec, so a contest with three categories puts
        // three lines on the card and a contest with none puts one. A window that listed its own would be
        // a second opinion about what a contest wants.
        assertThat(card)
                .describedAs("the categories come from the contest or the card is guessing")
                .contains("contest.judging().categories()");
        assertThat(bodyOf(card, "private void send(MenuActionContext context)"))
                .describedAs("and the whole card goes at once, because the use case refuses a jury that"
                        + " scores some of them. Sending one line at a time could never satisfy it")
                .contains("judging.get().judge(");
    }

    @Test
    @DisplayName("nothing sends a map this plugin built by hand with one entry in it")
    void nobodyHardCodesTheOverall() throws IOException {
        List<String> hardCoded = new ArrayList<>();
        try (Stream<Path> walking = Files.walk(MAIN)) {
            for (Path file : walking.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList()) {
                Matcher only = Pattern.compile("judge\\([^;]*Map\\.of\\(ContestVote\\.OVERALL")
                        .matcher(codeOf(file).replaceAll("\\s+", " "));
                if (only.find()) {
                    hardCoded.add(file.getFileName().toString());
                }
            }
        }

        // The command that takes a number still exists and should: typing one star is faster than opening
        // a window, and a contest without categories wants exactly one number. What it must not be is the
        // only way in, which is what it was.
        assertThat(hardCoded)
                .describedAs("a caller that can only ever send one overall number is a caller a jury"
                        + " cannot use, and for a while it was the only one there was")
                .hasSize(1)
                .containsExactly("ContestCommand.java");
    }

    @Test
    @DisplayName("the vote tour shows the card rather than naming a command")
    void thetourShowsTheCard() throws IOException {
        String code = codeOf(COMMAND);
        // The walk is one method, reached from vote with nothing after it and from tour, so both show the card.
        assertThat(bodyOf(code, "public void vote(").replaceAll("\\s+", ""))
                .describedAs("the brief's verb is contest vote, and on its own it walks the entries")
                .contains("walk(player,");
        assertThat(bodyOf(code, "public void tour(Sender sender").replaceAll("\\s+", ""))
                .contains("walk(player,");
        String tour = bodyOf(code, "private void walk(Player player, ContestSpec contest)")
                .replaceAll("\\s+", "");
        assertThat(tour.indexOf("travel.mayEnter("))
                .describedAs(
                        "the tour went to an entry whose gate was shut and handed the voter a card for a build they"
                                + " could not enter; it picks one they would be let into")
                .isNotNegative()
                .isLessThan(tour.indexOf("travel.goToPlot("));

        assertThat(tour.indexOf("travel.goToPlot("))
                .describedAs("the card is shown after the voter is put in the build, because a card about"
                        + " a build they are not standing in is a card they cannot judge: the dwell time"
                        + " this plugin counts has not started")
                .isNotNegative()
                .isLessThan(tour.indexOf("card.show("));
    }

    @Test
    @DisplayName("the card is a file an operator can rewrite, like every other window")
    void thecardIsAFile() throws IOException {
        String file = Files.readString(WINDOW, StandardCharsets.UTF_8);

        assertThat(file)
                .describedAs("every menu is a file the operator can rewrite, and a window drawn in code"
                        + " would be the one thing on this server nobody can move")
                .contains("title = \"@menu.scorecard.title\"")
                .contains("source = \"plots:scorecard\"");
        assertThat(codeOf(CARD))
                .describedAs("and the file's name is the one the code opens, or the operator edits a"
                        + " window nothing draws")
                .contains("MENU = \"scorecard\"");
    }
}
