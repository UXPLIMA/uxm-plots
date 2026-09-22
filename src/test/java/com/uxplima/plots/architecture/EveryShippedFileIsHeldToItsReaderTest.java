package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.google.common.base.Splitter;
import com.uxplima.plots.domain.contest.ContestPhase;
import com.uxplima.plots.domain.level.LevelWeights;
import com.uxplima.plots.domain.notice.Announcement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Every key a shipped file writes is a key its reader reads.
 *
 * <p>{@code EverySettingIsShownTest} holds config.conf to this and {@code EveryWorldSettingIsShownTest}
 * holds the world file. The five files below had no such check. Each has its own reader, each is a file an
 * operator edits, and the contest file is one they copy for every contest after the first. A key written
 * there and read nowhere is a promise the code does not keep, and the operator cannot tell it from a value
 * that did not take effect.
 *
 * <p>A name is read when it is spelled in quotes in one of the file's readers, or when the domain the reader
 * hands it to spells it: a phase, an announcement and a level weight are each named by their own type, and
 * this asks the type rather than a copy of its list. A block keyed by the operator's own words is asked for
 * as a block, because what sits under it cannot appear in a reader.
 */
final class EveryShippedFileIsHeldToItsReaderTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path CODE = Path.of("src", "main", "java", "com", "uxplima", "plots");

    private static final Pattern QUOTED = Pattern.compile("\"([A-Za-z][A-Za-z0-9_-]*)\"");

    /** One shipped file, the code that reads it, and what it may say without the reader spelling it. */
    private record Held(String file, List<String> readers, Set<String> operatorNamed, Set<String> spoken) {}

    private static List<Held> held() {
        return List.of(
                new Held(
                        "hologram.conf",
                        List.of("adapter/outbound/SignFile.java"),
                        // A sign theme is called whatever its author called it.
                        Set.of("themes"),
                        Set.of()),
                new Held(
                        "levels.conf",
                        List.of("adapter/outbound/LevelFile.java"),
                        // An unlock is keyed by the level that earns it.
                        Set.of("unlocks"),
                        Set.copyOf(LevelWeights.NAMES)),
                new Held(
                        "discord.conf",
                        List.of("adapter/outbound/Announcements.java"),
                        Set.of(),
                        Arrays.stream(Announcement.values())
                                .map(Announcement::id)
                                .collect(Collectors.toUnmodifiableSet())),
                new Held(
                        "currencies.conf",
                        List.of("adapter/outbound/currency/CurrencyFiles.java"),
                        // A currency is called whatever the server calls its money.
                        Set.of("currencies"),
                        Set.of()),
                new Held(
                        "contests/example.conf",
                        List.of(
                                "adapter/outbound/contest/ContestFiles.java",
                                "adapter/outbound/contest/ContestEffects.java",
                                "adapter/outbound/contest/RewardLadder.java",
                                "adapter/outbound/contest/ContestSheet.java"),
                        Set.of(),
                        Arrays.stream(ContestPhase.values())
                                .map(ContestPhase::id)
                                .collect(Collectors.toUnmodifiableSet())));
    }

    @Test
    @DisplayName("every key a shipped file writes is one its reader reads")
    void everyShippedKeyIsRead() throws IOException {
        List<String> dead = new ArrayList<>();

        for (Held one : held()) {
            Set<String> read = spelledIn(one.readers());
            read.addAll(one.spoken());
            ConfigurationNode root = HoconConfigurationLoader.builder()
                    .path(RESOURCES.resolve(one.file()))
                    .build()
                    .load();
            for (String path : leavesOf(root)) {
                if (!isRead(one, read, path)) {
                    dead.add(one.file() + ": " + path);
                }
            }
        }

        assertThat(dead)
                .describedAs("a key a shipped file writes and nothing reads is a setting the operator tunes"
                        + " and waits on. Read it, or take it out of the file.")
                .isEmpty();
    }

    @Test
    @DisplayName("every reader named here exists, so a move cannot empty the question")
    void everyReaderExists() {
        List<String> missing = new ArrayList<>();
        for (Held one : held()) {
            if (!Files.isRegularFile(RESOURCES.resolve(one.file()))) {
                missing.add(one.file());
            }
            for (String reader : one.readers()) {
                if (!Files.isRegularFile(CODE.resolve(reader))) {
                    missing.add(reader);
                }
            }
        }

        assertThat(missing)
                .describedAs("a reader that moved reads nothing here, and every key of its file would"
                        + " then fail for a reason that is not the file's")
                .isEmpty();
    }

    /** Whether this key, or a block it sits under, is read. */
    private static boolean isRead(Held one, Set<String> read, String path) {
        for (String segment : Splitter.on('.').split(path)) {
            if (one.operatorNamed().contains(segment)) {
                return true;
            }
        }
        for (String segment : Splitter.on('.').split(path)) {
            if (!read.contains(segment)) {
                return false;
            }
        }
        return true;
    }

    /** Every name spelled in quotes in these readers. */
    private static Set<String> spelledIn(List<String> readers) throws IOException {
        Set<String> found = new LinkedHashSet<>();
        for (String reader : readers) {
            Matcher names = QUOTED.matcher(Files.readString(CODE.resolve(reader), StandardCharsets.UTF_8));
            while (names.find()) {
                found.add(names.group(1));
            }
        }
        return found;
    }

    /** Every leaf of a tree as a dotted path, walking into the entries of a list. */
    private static Set<String> leavesOf(ConfigurationNode node) {
        Set<String> found = new LinkedHashSet<>();
        collect(node, "", found);
        return found;
    }

    private static void collect(ConfigurationNode node, String prefix, Set<String> into) {
        if (node.isMap()) {
            node.childrenMap()
                    .forEach((name, child) ->
                            collect(child, prefix.isEmpty() ? name.toString() : prefix + "." + name, into));
            return;
        }
        if (node.isList() && node.childrenList().stream().anyMatch(ConfigurationNode::isMap)) {
            for (ConfigurationNode entry : node.childrenList()) {
                collect(entry, prefix, into);
            }
            return;
        }
        if (!prefix.isEmpty()) {
            into.add(prefix);
        }
    }
}
