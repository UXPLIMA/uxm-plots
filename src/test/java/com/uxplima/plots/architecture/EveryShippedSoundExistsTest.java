package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.bukkit.Sound;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every sound a shipped file names is one this server has.
 *
 * <p>A sound this version does not have is silence. Nothing throws, nothing is logged where anybody
 * looks, and a click that was meant to answer with a note answers with nothing. The operator hears a menu
 * that feels half finished and has no way to tell a missing sound from a sound they cannot hear over the
 * rest of the server. A name is also the easiest thing in a file to get wrong, because both spellings are
 * legal and neither is checked where it is written.
 *
 * <p>Two spellings ship here and both are read. {@code BLOCK_NOTE_BLOCK_PLING} is the constant an
 * operator copies out of a wiki and {@code minecraft:ambient.cave} is the key the server prints, and
 * uxmLib answers either. The fold runs the way uxmLib's does, forwards from the key to the constant:
 * the namespace goes, dots become underscores, and the whole thing is upper cased. Folding the other way
 * would have to guess which underscores were dots.
 *
 * <p><b>The music catalogue is the half that matters most here.</b> An operator sells a disc as a
 * personality choice, somebody buys it, and a misspelt name means they paid for silence on their own
 * plot. The menu sounds are one wrong note; a sold sound that does not exist is a refund.
 *
 * <p>The names come out of the class rather than out of a list. Reading the fields of {@code Sound} is
 * offline work: names are read and never a value, so no registry and no server is wanted, and the set is
 * exactly what the platform this build compiles against has.
 */
final class EveryShippedSoundExistsTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    /**
     * A sound named in an effect list or a click binding.
     *
     * <p>Both spellings: {@code [sound] NAME 1.0 1.0} is the engine's grammar and {@code sound:NAME 1 1}
     * is the menu engine's binding. A brace block may sit between the verb and the name, as
     * {@code [sound] {chance=0.2} NAME 1 1}, so it is skipped rather than read as a name.
     */
    private static final Pattern ACTION =
            Pattern.compile("(?:sound:|\\[sound\\]\\s*(?:\\{[^}]*\\}\\s*)?)([A-Za-z0-9_.:]+)");

    /** Where the discs and the loops an owner may choose are written. */
    private static final Path CATALOGUE = RESOURCES.resolve(Path.of("catalogues", "personality.conf"));

    /** One entry's value inside the music block, which is a sound and nothing else. */
    private static final Pattern VALUE = Pattern.compile("value\\s*=\\s*\"([A-Za-z0-9_.:]+)\"");

    @Test
    @DisplayName("every sound a shipped file names is one the server has")
    void everyshippedSoundExists() throws IOException {
        Set<String> known = soundConstants();
        List<String> unknown = new ArrayList<>();

        for (Path file : shippedFiles()) {
            for (String written : soundsIn(file)) {
                if (!known.contains(constantOf(written))) {
                    unknown.add(file.getFileName() + ": " + written);
                }
            }
        }

        assertThat(unknown)
                .describedAs("a sound the server does not have is silence, and silence is what a click"
                        + " that was meant to answer sounds like. A sold one is worse: somebody paid for"
                        + " it.")
                .isEmpty();
    }

    @Test
    @DisplayName("every disc and loop an owner may choose is one the server has")
    void everysoldSoundExists() throws IOException {
        Set<String> known = soundConstants();
        List<String> unknown = new ArrayList<>();

        for (String written : musicValues()) {
            if (!known.contains(constantOf(written))) {
                unknown.add(written);
            }
        }

        assertThat(unknown)
                .describedAs("the music catalogue offers a sound this server does not have. An owner"
                        + " chooses it, or buys it, and their plot is silent.")
                .isEmpty();
    }

    @Test
    @DisplayName("both sides are read, so this cannot pass by finding nothing")
    void bothsidesAreRead() throws IOException {
        assertThat(soundConstants())
                .describedAs("the platform names its sounds in Sound, so an empty set is a broken read")
                .hasSizeGreaterThan(100);

        List<String> named = new ArrayList<>();
        for (Path file : shippedFiles()) {
            named.addAll(soundsIn(file));
        }
        assertThat(named)
                .describedAs("this plugin ships windows that make a noise, so finding none is a broken scan")
                .isNotEmpty();
        assertThat(musicValues())
                .describedAs("this plugin ships a music catalogue, so finding nothing in it is a broken scan")
                .isNotEmpty();
    }

    /** The name the platform knows, folded from the key the way uxmLib folds it. */
    private static String constantOf(String written) {
        String name = written.strip();
        int namespace = name.indexOf(':');
        if (namespace >= 0) {
            name = name.substring(namespace + 1);
        }
        return name.replace('.', '_').toUpperCase(Locale.ROOT);
    }

    /** Every sound this file names in either spelling, comments taken out first. */
    private static List<String> soundsIn(Path file) throws IOException {
        String body = withoutComments(Files.readString(file, StandardCharsets.UTF_8));
        List<String> found = new ArrayList<>();
        Matcher named = ACTION.matcher(body);
        while (named.find()) {
            String written = named.group(1).strip();
            if (!written.isEmpty() && written.indexOf('%') < 0) {
                found.add(written);
            }
        }
        return found;
    }

    /**
     * Every sound the music catalogue offers, which is the {@code value} of each entry under
     * {@code music}.
     *
     * <p>The block is walked to its own closing brace rather than matched, because the entries nest and
     * because the three lists after it hold particles, tick counts and weather under the same word. A
     * pattern that read every {@code value} in the file would ask the server for a sound called
     * {@code FLAME}.
     */
    private static List<String> musicValues() throws IOException {
        String body = withoutComments(Files.readString(CATALOGUE, StandardCharsets.UTF_8));
        int at = body.indexOf("music");
        if (at < 0) {
            return List.of();
        }
        int open = body.indexOf('{', at);
        if (open < 0) {
            return List.of();
        }
        int depth = 0;
        int end = open;
        while (end < body.length()) {
            char here = body.charAt(end);
            if (here == '{') {
                depth++;
            } else if (here == '}') {
                depth--;
                if (depth == 0) {
                    break;
                }
            }
            end++;
        }
        List<String> found = new ArrayList<>();
        Matcher value = VALUE.matcher(body.substring(open, Math.min(end + 1, body.length())));
        while (value.find()) {
            found.add(value.group(1));
        }
        return found;
    }

    /** Every sound the platform has, read as names and never as values, so no server is wanted. */
    private static Set<String> soundConstants() {
        Set<String> found = new LinkedHashSet<>();
        for (Field field : Sound.class.getFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.getType() == Sound.class) {
                found.add(field.getName());
            }
        }
        return found;
    }

    /** Every file a first boot writes out, apart from the words, which name no sound. */
    private static List<Path> shippedFiles() throws IOException {
        try (Stream<Path> files = Files.walk(RESOURCES)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".conf"))
                    .filter(path -> !path.toString().contains("messages"))
                    .sorted()
                    .toList();
        }
    }

    private static String withoutComments(String body) {
        return body.replaceAll("(?m)^\\s*#.*$", "");
    }
}
