package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Every window this plugin ships is a window the boot reads.
 *
 * <p>A window is a file under {@code menus/}, and the composition root reads them by name: one
 * {@code read} call per window, with the rows it falls back to. A file that ships and is never read is a
 * window nobody can open. It is written, translated, styled, shipped in the jar, extracted into the
 * operator's folder, and dead, and nothing anywhere says so: the file is valid, the keys it names are
 * answered, the command that would open it says the window has no file.
 *
 * <p>That failure has no symptom an operator can act on. They see "the window has no file" while looking
 * at the file. So it is caught here, where adding a window and forgetting one line is a red build.
 *
 * <p>The other direction as well. A {@code read} of a window this plugin does not ship is a window that
 * exists only if the operator writes it, which is a promise the jar does not keep.
 */
final class EveryWindowIsReadTest {

    private static final Path WINDOWS = Path.of("src", "main", "resources", "menus");

    private static final Path ROOT =
            Path.of("src", "main", "java", "com", "uxplima", "plots", "bootstrap", "PluginModule.java");

    private static final String SUFFIX = ".conf";

    /** What a read looks like: {@code open.read(PlotPanel.MENU, PlotPanel.ROWS)}. */
    private static final Pattern READ = Pattern.compile("\\.read\\(\\s*([A-Za-z0-9_]+)\\.MENU");

    /** What a window names itself: {@code public static final String MENU = "panel";}. */
    private static final Pattern DECLARED =
            Pattern.compile("(?m)^\\s*public static final String MENU\\s*=\\s*\"([a-z0-9-]+)\"");

    @Test
    @DisplayName("every window file under menus/ is read by the composition root")
    void everywindowIsRead() throws IOException {
        Set<String> shipped = shipped();
        Set<String> read = read();

        List<String> dead = new ArrayList<>(shipped);
        dead.removeAll(read);

        assertThat(dead)
                .describedAs("A window the boot never reads is a window nobody can open, and the command that"
                        + " would open it says the file is missing while the operator is looking at the file."
                        + " Add one read call, or take the file out.")
                .isEmpty();
    }

    @Test
    @DisplayName("every window the root reads is a window this plugin ships")
    void everyreadIsShipped() throws IOException {
        Set<String> shipped = shipped();
        List<String> promised = new ArrayList<>(read());
        promised.removeAll(shipped);

        assertThat(promised)
                .describedAs("The root reads a window that is not in the jar, so it exists only if the operator"
                        + " writes the file themselves. Ship it, or stop reading it.")
                .isEmpty();
    }

    @Test
    @DisplayName("both sides were really read, so a clean pass is not an empty scan twice over")
    void bothsidesWereRead() throws IOException {
        assertThat(shipped())
                .describedAs("this plugin ships windows, so a walk over menus/ that finds none is a broken walk")
                .isNotEmpty();
        assertThat(read())
                .describedAs("the root reads windows, so a scan of it that finds none is a broken scan")
                .isNotEmpty();
    }

    /** Every window in the jar, by the name of its file. */
    private static Set<String> shipped() throws IOException {
        Set<String> found = new LinkedHashSet<>();
        try (Stream<Path> files = Files.walk(WINDOWS)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString();
                if (name.endsWith(SUFFIX)) {
                    found.add(name.substring(0, name.length() - SUFFIX.length()));
                }
            }
        }
        return found;
    }

    /**
     * Every window the root reads, by the id the class it names declares.
     *
     * <p>Read through the class rather than by looking for a string, because the root writes
     * {@code PlotPanel.MENU} and not {@code "panel"}: the id belongs to the window and a root that spelled
     * it out would be a second place for it to be written and a second place to get it wrong.
     */
    private static Set<String> read() throws IOException {
        String root = Files.readString(ROOT, StandardCharsets.UTF_8);
        Set<String> found = new LinkedHashSet<>();
        Matcher reads = READ.matcher(root);
        while (reads.find()) {
            idOf(reads.group(1)).ifPresent(found::add);
        }
        return found;
    }

    /** The id one window class declares, found by its name under the gui package. */
    private static java.util.Optional<String> idOf(String className) throws IOException {
        Path file = Path.of(
                "src", "main", "java", "com", "uxplima", "plots", "adapter", "inbound", "gui", className + ".java");
        if (!Files.isRegularFile(file)) {
            return java.util.Optional.empty();
        }
        Matcher declared = DECLARED.matcher(Files.readString(file, StandardCharsets.UTF_8));
        return declared.find() ? java.util.Optional.of(declared.group(1)) : java.util.Optional.empty();
    }
}
