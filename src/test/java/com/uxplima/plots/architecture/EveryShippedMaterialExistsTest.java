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

import org.bukkit.Material;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every material a shipped file names is one this version has.
 *
 * <p>A material the server does not know is a slot that draws nothing. The window opens, the tile is
 * there, the words are there, and the item is air: a player reads a floating label in an empty square and
 * an operator has no idea which of the forty lines in the file is the wrong one.
 *
 * <p>It is a real risk rather than a theoretical one, because item names move between versions. A file
 * written against 1.20 and shipped against 1.21 carries names that quietly stopped existing, and nothing
 * anywhere says so: {@code Material.matchMaterial} answers null and the tile is drawn without an icon.
 *
 * <p><b>The world files are left out and that is deliberate.</b> {@code EveryShippedWorldCanBeGenerated}
 * already asks about every material a world names, and it asks the better question: it reads the parsed
 * spec rather than the text, so it sees the layers a band splits into and the patterns a surface offers.
 * A second scan over the same text would be a second copy of one rule, and the copy that drifts is the
 * one nobody reads.
 */
final class EveryShippedMaterialExistsTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    /**
     * A material named as the value of a key that holds one.
     *
     * <p>{@code icon}, {@code material} and {@code item}, with anything after them, which covers
     * {@code icon}, {@code icon-owned}, {@code material} and {@code filled-item} without listing the
     * four. A value with a placeholder in it is somebody else's to answer for.
     */
    private static final Pattern NAMED =
            Pattern.compile("(?m)\\b(?:icon|material|item)[a-z-]*\\s*=\\s*\"([A-Za-z0-9_]+)\"");

    @Test
    @DisplayName("every material a shipped file names is one this version has")
    void everyshippedMaterialExists() throws IOException {
        List<String> unknown = new ArrayList<>();

        for (Path file : shippedFiles()) {
            String body = withoutComments(Files.readString(file, StandardCharsets.UTF_8));
            Matcher named = NAMED.matcher(body);
            while (named.find()) {
                String written = named.group(1);
                if (Material.matchMaterial(written) == null) {
                    unknown.add(file.getFileName() + ": " + written);
                }
            }
        }

        assertThat(unknown)
                .describedAs("a material this version does not have is a tile with words and no item in"
                        + " it. Nothing says which line is wrong, and item names do move between"
                        + " versions.")
                .isEmpty();
    }

    @Test
    @DisplayName("the scan reads the files, so it cannot pass by finding nothing")
    void thescanReadsTheFiles() throws IOException {
        List<String> found = new ArrayList<>();
        for (Path file : shippedFiles()) {
            Matcher named = NAMED.matcher(withoutComments(Files.readString(file, StandardCharsets.UTF_8)));
            while (named.find()) {
                found.add(named.group(1));
            }
        }

        assertThat(found)
                .describedAs("this plugin ships ten windows and a catalogue of icons, so a scan finding"
                        + " fewer than twenty materials is reading the wrong place")
                .hasSizeGreaterThan(20);
    }

    /** Every file a first boot writes out, apart from the words and the worlds. */
    private static List<Path> shippedFiles() throws IOException {
        try (Stream<Path> files = Files.walk(RESOURCES)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".conf"))
                    .filter(path -> !path.toString().contains("messages"))
                    .filter(path -> !path.toString().contains("worlds"))
                    .sorted()
                    .toList();
        }
    }

    private static String withoutComments(String body) {
        return body.replaceAll("(?m)^\\s*#.*$", "");
    }
}
