package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.uxplima.uxmlib.content.ContentHooks;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * An operator's {@code {if=%mcmmo_level_mining% >= 50}} is answered by this plugin, and only by this plugin.
 *
 * <p>uxmLib is relocated into this jar. The skill source {@code Operands} reads is a static of the library,
 * so the one in this jar is this plugin's alone: a source another plugin of ours installs lands in that
 * plugin's copy and never reaches here. This plugin read every line through {@code Operands.standard()} and
 * installed nothing, so every skill comparison an operator wrote read the token as written and was never
 * true, unless the server happened to run the PlaceholderAPI expansion as well. A teammate found it by
 * reading the whole estate; nothing here would have.
 *
 * <p>Three things make it work and each is asked for: every place that reads an operator's line reads it
 * through {@code Operands}, the source is installed at start and forgotten at stop, and every skill plugin
 * the library knows loads before this one, because the source is built once at start and a plugin that had
 * not loaded is one it never finds. The last is asked of the library's own list, so a skill plugin it learns
 * later turns this red until it is declared.
 */
final class TheSkillSourceIsThisPluginsOwnTest {

    private static final Path MAIN = Path.of("src", "main", "java");
    private static final Path MODULE =
            MAIN.resolve(Path.of("com", "uxplima", "plots", "bootstrap", "PluginModule.java"));
    private static final Path DESCRIPTOR = Path.of("src", "main", "resources", "paper-plugin.yml");

    /** What builds something that reads an operator's line. */
    private static final List<String> READERS =
            List.of("ActionContext.builder(", "ConditionRequest.builder(", "ConditionList.parse(");

    @Test
    @DisplayName("every place that reads an operator's line reads it through Operands")
    void everyReaderGoesThroughOperands() throws IOException {
        List<String> readers = new ArrayList<>();
        List<String> bypassing = new ArrayList<>();
        for (Path file : sources()) {
            String code = compact(Files.readString(file, StandardCharsets.UTF_8));
            if (READERS.stream().noneMatch(code::contains)) {
                continue;
            }
            readers.add(file.getFileName().toString());
            if (!code.contains("Operands.standard(")) {
                bypassing.add(file.getFileName().toString());
            }
        }

        assertThat(readers)
                .describedAs("no reader was found, which is a pattern that stopped matching rather than a"
                        + " plugin that reads no operator line")
                .isNotEmpty();
        assertThat(bypassing)
                .describedAs("a reader with its own operand resolver skips the skill source, and a skill"
                        + " comparison written there is never true")
                .isEmpty();
    }

    @Test
    @DisplayName("the skill source is installed at start and forgotten at stop")
    void theSourceIsInstalledAndForgotten() throws IOException {
        String module = compact(Files.readString(MODULE, StandardCharsets.UTF_8));

        assertThat(module)
                .describedAs("nothing installs a skill source, so this plugin's copy of Operands answers no"
                        + " skill level at all")
                .contains("Operands.readingSkills(ContentHooks.skillLevels(");
        assertThat(module)
                .describedAs("a reload that kept the source would read the plugins of the server before it")
                .contains("Operands.forgetEverything(");
        assertThat(module.indexOf("Operands.readingSkills("))
                .describedAs("installed before the runner exists, so no list is read without it")
                .isLessThan(module.indexOf("newEffects("));
    }

    @Test
    @DisplayName("every skill plugin the library knows loads before this one")
    void everySkillPluginLoadsFirst() throws IOException {
        String descriptor = Files.readString(DESCRIPTOR, StandardCharsets.UTF_8);
        List<String> undeclared = new ArrayList<>();

        assertThat(ContentHooks.skillVendors())
                .describedAs("the library names no skill plugin, which would make this case pass on nothing")
                .isNotEmpty();
        for (String vendor : ContentHooks.skillVendors()) {
            // The library's id is the plugin's name lowered: mcmmo for mcMMO. The descriptor is matched
            // the same way, so a plugin's own spelling of its name is not what decides this.
            Pattern declared = Pattern.compile(
                    "(?m)^\\s+" + Pattern.quote(vendor) + ":\\s*\\n\\s+load: BEFORE\\s*\\n\\s+required: false",
                    Pattern.CASE_INSENSITIVE);
            if (!declared.matcher(descriptor).find()) {
                undeclared.add(vendor);
            }
        }

        assertThat(undeclared)
                .describedAs("a skill plugin that loads after this one is not there when the source is built,"
                        + " and the source then answers nothing for the life of the server. Declare it in"
                        + " paper-plugin.yml with load: BEFORE and required: false")
                .isEmpty();
    }

    private static List<Path> sources() throws IOException {
        try (Stream<Path> files = Files.walk(MAIN)) {
            return files.filter(path -> path.toString().endsWith(".java")).toList();
        }
    }

    /** Comments gone and whitespace collapsed, because the formatter wraps a call wherever it likes. */
    private static String compact(String code) {
        return code.replaceAll("(?s)/\\*.*?\\*/", "")
                .replaceAll("//[^\\n]*", "")
                .replaceAll("\\s+", "");
    }
}
