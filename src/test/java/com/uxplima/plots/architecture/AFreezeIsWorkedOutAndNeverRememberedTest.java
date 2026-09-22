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
 * Which phase a contest is in is worked out, never remembered.
 *
 * <p>Requirement fifty one: a phase that passed while the server was down is caught up at boot, and a
 * contest that was running resumes where it stopped. Requirement fifty three: the entry is locked when
 * building ends, and stays locked until judging closes, so that nobody repairs their build while people
 * vote on it.
 *
 * <p><b>The second requirement is the reason the first one is hard.</b> A phase is not an event anybody can
 * subscribe to: there is no moment when building ends, only a moment after which it has. If the lock were
 * applied by something watching for that moment, a server that was down through it would come back with
 * every entry open, and the entrants would have the whole of the judging phase to work on their builds
 * while people voted. Nothing would look wrong: the bar would count down, the votes would arrive, and the
 * winner would be whoever kept editing.
 *
 * <p>So there is nothing to catch up. The phase is read from the schedule and the clock every time anybody
 * asks, and the freeze is one of the things that asks. A boot is the same as any other second.
 *
 * <p>The one thing held in memory is the opposite: which entries a member of staff has unlocked by hand.
 * That is a decision about this afternoon rather than a fact about the contest, and it does not outlive
 * the server that was asked. <b>The direction matters.</b> Forgetting an unlock re-freezes a build, which
 * costs somebody a conversation; remembering one would leave an entry open across a restart that nobody
 * asked to be open.
 */
final class AFreezeIsWorkedOutAndNeverRememberedTest {

    private static final Path MAIN = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Path FREEZE = MAIN.resolve(Path.of("adapter", "inbound", "ContestFreeze.java"));

    /** A field of the freeze, which is where a remembered phase would have to live. */
    private static final Pattern A_FIELD = Pattern.compile("(?m)^    private final ([\\w.<>, ]+?) (\\w+)\\s*[=;]");

    /**
     * The one place a phase may be held, and what makes it different.
     *
     * <p>{@code ContestWatch} keeps what it last announced, which is not the same thing as keeping what
     * phase a contest is in. Nothing decides from it: it is compared with the phase read from the clock so
     * that a change is announced once instead of every sweep. <b>Seeded silently</b>, so a restart
     * announces nothing rather than announcing every phase every contest is already in.
     *
     * <p>The test below asks for that seeding, because it is the whole of what makes this exception safe.
     * A watch that announced on its first pass would be a server telling everybody, at every boot, about
     * phases that began last week.
     */
    private static final java.util.Set<String> REMEMBERS_WHAT_IT_SAID = java.util.Set.of("ContestWatch.java");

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
    @DisplayName("the freeze asks the schedule and the clock every time")
    void thefreezeAsksTheClock() throws IOException {
        String deciding = bodyOf(codeOf(FREEZE), "public Optional<ContestSpec> frozenBy(PlotId plot)")
                .replaceAll("\\s+", "");

        assertThat(deciding)
                .describedAs("a phase is not an event: there is no moment when building ends, only a"
                        + " moment after which it has, so the answer is worked out rather than watched for")
                .contains("contest.get().phaseAt(clock.instant())")
                .contains("phase.entriesAreFrozen()");
    }

    @Test
    @DisplayName("nothing about a phase is held between one question and the next")
    void nophaseIsHeld() throws IOException {
        String code = codeOf(FREEZE);
        List<String> held = new ArrayList<>();

        Matcher field = A_FIELD.matcher(code);
        while (field.find()) {
            String type = field.group(1);
            if (type.contains("ContestPhase") || type.contains("Instant") || type.contains("Boolean")) {
                held.add(field.group(2) + " holds a " + type.strip() + ", which goes stale the moment the"
                        + " clock moves past it");
            }
        }

        // A cached phase is the change somebody makes for speed. It would be right for one second and
        // wrong for every second after, and a server that was down through a phase change would come back
        // holding the phase it had when it stopped.
        assertThat(held)
                .describedAs("there is nothing to catch up at boot, because there is nothing kept")
                .isEmpty();
    }

    @Test
    @DisplayName("what staff unlock by hand does not outlive the server that was asked")
    void anunlockIsForgotten() throws IOException {
        String code = codeOf(FREEZE).replaceAll("\\s+", " ");

        assertThat(code)
                .describedAs("an unlock is somebody deciding this one entry has to be touched now, which"
                        + " is about this afternoon and not about the contest")
                .contains("private final java.util.Set<PlotId> letGo = java.util.concurrent"
                        + ".ConcurrentHashMap.newKeySet();");
        assertThat(code)
                .describedAs("and it is asked first, so an unlocked entry is not frozen however the" + " contest reads")
                .doesNotContain("letGoRepository")
                .doesNotContain("saveUnlock");
    }

    @Test
    @DisplayName("nothing else in the plugin keeps a contest's phase either")
    void nobodyElseRemembersIt() throws IOException {
        List<String> keeping = new ArrayList<>();

        try (Stream<Path> walking = Files.walk(MAIN)) {
            for (Path file : walking.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList()) {
                Matcher field = A_FIELD.matcher(codeOf(file));
                while (field.find()) {
                    if (field.group(1).contains("ContestPhase")
                            && !REMEMBERS_WHAT_IT_SAID.contains(
                                    file.getFileName().toString())) {
                        keeping.add(file.getFileName() + " holds a phase in " + field.group(2));
                    }
                }
            }
        }

        // Read across the tree rather than in one file, because the cache that breaks this would be added
        // wherever somebody noticed the cost, and the freeze is not the only thing that asks.
        assertThat(keeping)
                .describedAs("a phase held anywhere is a phase that is right for one second and wrong for"
                        + " every second after")
                .isEmpty();
        assertThat(codeOf(MAIN.resolve(Path.of("adapter", "inbound", "ContestWatch.java")))
                        .replaceAll("\\s+", " "))
                .describedAs("and the one that keeps what it said seeds itself quietly, or a boot"
                        + " announces every phase every contest is already in")
                .contains("private final Map<String, ContestPhase> lastSeen = new HashMap<>();");
    }
}
