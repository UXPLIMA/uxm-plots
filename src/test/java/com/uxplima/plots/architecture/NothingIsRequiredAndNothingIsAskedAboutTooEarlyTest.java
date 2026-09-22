package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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
 * This plugin requires no other plugin, and every plugin it asks about has to have loaded before it asks.
 *
 * <p>Requirement twenty nine says uxmPlots never requires a world editor and that everything works without
 * one. It was read as though not declaring the editor were the way to say that. <b>It is the opposite.</b>
 * Leaving a plugin out of the descriptor does not make it optional. It makes the order it loads in nobody's
 * decision, and this plugin asks about every integration exactly once, while it is starting, and keeps the
 * answer.
 *
 * <p>So an undeclared integration that happens to load later answers no, and nothing ever asks again. The
 * editor's boundary is a hook taken off its own event bus at startup: taken before the editor is there, it
 * is not taken, and the server runs with an editor that walks over every claim on it. The economy is
 * resolved once into a bridge: resolved too early it is the dummy, every balance reads zero, every payment
 * fails, and the operator sees a shop nobody can afford anything in on a server whose economy is fine.
 *
 * <p>Neither of those says anything. No error, no warning in the console, and a doctor line that reads
 * "none" truthfully. They are found by a player complaining weeks later, and on the next restart they may
 * not reproduce.
 *
 * <p>Two of the four families were declared and two were not, which is the shape this kind of thing always
 * has: somebody added the integration and the descriptor was a separate file nothing connected it to. So
 * the guard reads the seams off the source tree. A seam this table does not know about is a red build, and
 * the next integration is therefore covered on the day somebody imports it rather than on the day somebody
 * remembers the descriptor.
 */
final class NothingIsRequiredAndNothingIsAskedAboutTooEarlyTest {

    private static final Path MAIN = Path.of("src", "main", "java");

    private static final Path DESCRIPTOR = Path.of("src", "main", "resources", "paper-plugin.yml");

    /**
     * Every library seam that decides about another plugin, and the plugins it decides about.
     *
     * <p>The keys are packages rather than classes because a package is what an import names, and the
     * import is what the tree can be read for. The values are knowledge and cannot be read off anything:
     * which plugin a seam talks to lives in the library, and the library is not this repository.
     */
    private static Map<String, List<String>> everySeam() {
        Map<String, List<String>> seams = new LinkedHashMap<>();
        seams.put("com.uxplima.uxmlib.bedrock", List.of("floodgate", "Geyser-Spigot"));
        seams.put("com.uxplima.uxmlib.hook", List.of("PlaceholderAPI"));
        seams.put("com.uxplima.uxmlib.hook.placeholder", List.of("PlaceholderAPI"));
        seams.put("com.uxplima.uxmlib.hook.economy", List.of("Vault", "VaultUnlocked"));
        seams.put("com.uxplima.uxmlib.hook.edit", List.of("WorldEdit", "FastAsyncWorldEdit"));
        // The content hooks decide about several plugins, and this plugin calls only the skill source, which
        // decides about the skill plugin. TheSkillSourceIsThisPluginsOwnTest asks the library for that list.
        seams.put("com.uxplima.uxmlib.content", List.of("mcMMO"));
        // The Treasury wallet, which a currency of type treasury is built on. Asked at start, like Vault.
        seams.put("com.uxplima.uxmlib.condition.wallet", List.of("Treasury"));
        return Map.copyOf(seams);
    }

    /** A library package an import names: everything up to the class, which starts with a capital. */
    private static final Pattern IMPORTED =
            Pattern.compile("(?m)^import (com\\.uxplima\\.uxmlib\\.[a-z0-9.]*[a-z0-9])\\.[A-Z]");

    /** A plugin declared under {@code dependencies.server}, which is a name at four spaces. */
    private static final Pattern DECLARED = Pattern.compile("(?m)^ {4}([A-Za-z0-9_.-]+):\\s*$");

    /** Every library package the plugin's own sources import. */
    private static Set<String> seamsInUse() throws IOException {
        Set<String> found = new TreeSet<>();
        try (Stream<Path> walking = Files.walk(MAIN)) {
            for (Path file :
                    walking.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher imports = IMPORTED.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (imports.find()) {
                    found.add(imports.group(1));
                }
            }
        }
        return found;
    }

    /** The {@code dependencies} block of the descriptor, by itself. */
    private static String dependencies() throws IOException {
        String descriptor = Files.readString(DESCRIPTOR, StandardCharsets.UTF_8);
        int from = descriptor.indexOf("dependencies:");
        assertThat(from)
                .describedAs("the descriptor has a dependencies block, so a read that finds none is broken")
                .isNotNegative();
        int to = descriptor.indexOf("\npermissions:", from);
        return to < 0 ? descriptor.substring(from) : descriptor.substring(from, to);
    }

    /** Every plugin the descriptor declares, with the lines it declares about each one. */
    private static Map<String, String> declared() throws IOException {
        String block = dependencies();
        Map<String, String> found = new LinkedHashMap<>();
        Matcher names = DECLARED.matcher(block);
        List<String> order = new ArrayList<>();
        List<Integer> at = new ArrayList<>();
        while (names.find()) {
            order.add(names.group(1));
            at.add(names.end());
        }
        for (int index = 0; index < order.size(); index++) {
            int stops = index + 1 < at.size() ? block.lastIndexOf('\n', at.get(index + 1) - 1) : block.length();
            found.put(order.get(index), block.substring(at.get(index), stops));
        }
        return found;
    }

    /** Every plugin a seam this plugin actually uses decides about. */
    private static Set<String> asked() throws IOException {
        Map<String, List<String>> seams = everySeam();
        Set<String> names = new LinkedHashSet<>();
        for (String seam : seamsInUse()) {
            names.addAll(seams.getOrDefault(seam, List.of()));
        }
        return names;
    }

    @Test
    @DisplayName("every library seam the sources import is one this guard knows the plugins for")
    void everyseamIsKnownHere() throws IOException {
        Map<String, List<String>> seams = everySeam();
        List<String> unknown = new ArrayList<>();

        for (String seam : seamsInUse()) {
            // Only the hook, bedrock and content families talk to another plugin. The rest of the library
            // is the menu engine, the scheduler, the storage pool and the rest, and none of them asks a
            // server what else is installed.
            if ((seam.startsWith("com.uxplima.uxmlib.hook")
                            || seam.startsWith("com.uxplima.uxmlib.bedrock")
                            || seam.startsWith("com.uxplima.uxmlib.content")
                            || seam.startsWith("com.uxplima.uxmlib.condition.wallet"))
                    && !seams.containsKey(seam)) {
                unknown.add(seam);
            }
        }

        assertThat(unknown)
                .describedAs("a new integration was imported and this guard does not know which plugin it"
                        + " decides about, so it cannot know whether the descriptor names it. Add the seam"
                        + " and its plugins above, and then the descriptor.")
                .isEmpty();
    }

    @Test
    @DisplayName("every plugin this one asks about is declared in the descriptor")
    void everypluginWeAskAboutIsDeclared() throws IOException {
        Set<String> declared = declared().keySet();
        List<String> missing = new ArrayList<>();

        for (String name : asked()) {
            if (!declared.contains(name)) {
                missing.add(name);
            }
        }

        assertThat(missing)
                .describedAs("an undeclared plugin loads in whatever order the server picks. This plugin"
                        + " asks about each one once, while it starts, and keeps the answer: asked too"
                        + " early the answer is no, nothing asks again, and nothing says so.")
                .isEmpty();
    }

    @Test
    @DisplayName("nothing is required, which is requirement twenty nine in one line")
    void nothingIsRequired() throws IOException {
        List<String> demanded = new ArrayList<>();

        for (Map.Entry<String, String> one : declared().entrySet()) {
            if (!one.getValue().contains("required: false")) {
                demanded.add(one.getKey());
            }
        }

        assertThat(demanded)
                .describedAs("a required plugin is a plugin whose absence stops this one starting, and"
                        + " everything here works with none of them installed")
                .isEmpty();
    }

    @Test
    @DisplayName("everything declared loads before this plugin, because that is the half that is not optional")
    void everythingDeclaredLoadsFirst() throws IOException {
        List<String> late = new ArrayList<>();

        for (Map.Entry<String, String> one : declared().entrySet()) {
            if (!one.getValue().contains("load: BEFORE")) {
                late.add(one.getKey());
            }
        }

        // required: false says the server may start without it. load: BEFORE says that if it is there, it
        // is there by the time anybody asks. A declaration with only the first is a declaration that
        // documents the integration and does nothing about it.
        assertThat(late)
                .describedAs("this plugin asks once and keeps the answer, so a plugin that loads after it"
                        + " is a plugin that is not there as far as this one ever knows")
                .isEmpty();
    }

    @Test
    @DisplayName("the descriptor declares nothing this plugin never asks about")
    void nothingIsDeclaredForNoReason() throws IOException {
        Set<String> asked = asked();
        List<String> spare = new ArrayList<>();

        for (String name : declared().keySet()) {
            if (!asked.contains(name)) {
                spare.add(name);
            }
        }

        // The other direction, and it is the one that catches a seam somebody stopped using. A descriptor
        // that names a plugin nothing here talks to is a promise about an integration that is not there,
        // and an operator who installs that plugin to get it gets nothing.
        assertThat(spare)
                .describedAs("a declared plugin nothing here asks about is an integration this plugin"
                        + " advertises and does not have")
                .isEmpty();
    }
}
