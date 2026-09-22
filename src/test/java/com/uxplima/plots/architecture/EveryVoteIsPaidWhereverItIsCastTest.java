package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * A contest vote is paid the same wherever it is cast.
 *
 * <p>Requirement sixty one says voting pays, with a daily cap. A vote is cast two ways: typed as a command,
 * or sent from the scorecard the vote tour opens at every stop. The command paid for a new vote. The card
 * paid nobody, and the card is where the tour sends every voter, so the requirement held only for somebody
 * who typed their vote instead of using the window built for it.
 *
 * <p>The card also told a voter they had given the entry as many stars as the entry had votes.
 *
 * <p>So every place that hears a vote was counted is read here: it pays a vote that is new, only a vote
 * that is new, and says what was given rather than what the entry holds.
 */
final class EveryVoteIsPaidWhereverItIsCastTest {

    private static final Path INBOUND = Path.of("src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound");

    private static final String ARM = "case JudgeEntry.Outcome.Judged ";

    @Test
    @DisplayName("every place a counted vote is heard pays it when it is new and only then")
    void everyCountedVoteIsPaid() throws IOException {
        List<String> wrong = new ArrayList<>();
        int found = 0;
        try (Stream<Path> files = Files.walk(INBOUND)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String code = Files.readString(file, StandardCharsets.UTF_8)
                        .replaceAll("(?s)/\\*.*?\\*/", "")
                        .replaceAll("//[^\\n]*", "");
                for (int at = code.indexOf(ARM); at >= 0; at = code.indexOf(ARM, at + 1)) {
                    found++;
                    int next = code.indexOf("case JudgeEntry.Outcome.", at + ARM.length());
                    String arm =
                            code.substring(at, next < 0 ? code.length() : next).replaceAll("\\s+", "");
                    boolean pays = arm.contains("forVote(") || arm.contains("paid.accept(");
                    boolean onlyNew = arm.matches("(?s).*if\\(!\\w+\\.changed\\(\\)\\).*");
                    if (!pays || !onlyNew || arm.contains("score().votes()")) {
                        wrong.add(file.getFileName().toString());
                    }
                }
            }
        }

        assertThat(found)
                .describedAs("both ways of voting hear a counted vote, the command and the scorecard")
                .isGreaterThanOrEqualTo(2);
        assertThat(wrong)
                .describedAs("a counted vote that is not paid, that is paid again when it is changed, or that"
                        + " is told the entry's vote count as the stars it gave")
                .isEmpty();
    }
}
