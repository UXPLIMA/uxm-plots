package com.uxplima.plots.bootstrap;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.uxplima.uxmlib.menu.spec.MenuItemSpec;
import com.uxplima.uxmlib.menu.spec.MenuSpec;
import com.uxplima.uxmlib.menu.spec.MenuSpecLoader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The pane behind the buttons of every shipped window is the house filler: grey, no tooltip and no name. A pane
 * named {@code " "} still opens an empty box under the cursor, and one named {@code ""} makes the client print the
 * material's own English name. A pane that does something or says something is a button and keeps its own look.
 */
final class ShippedFillerTest {

    private static final Path MENUS = Path.of("src/main/resources/menus");

    private static final Path RESOURCES = Path.of("src/main/resources");

    private static final Path SOURCE = Path.of("src/main/java");

    /** A layout file's filler key, or the pane that pads a page: the panes a screen the engine draws is filled with. */
    private static final Pattern LAYOUT_FILLER =
            Pattern.compile("(?m)^\\s*([a-z-]*filler|gap-material)\\s*[=:]\\s*\"?([A-Z_]+)\"?");

    /** Sources that name a black pane for something other than a background. */
    private static final Set<String> BLACK_ON_PURPOSE = Set.of();

    @Test
    @DisplayName("every background pane in a shipped window is the house filler")
    void everyBackgroundPaneIsTheHouseFiller() throws IOException {
        List<String> wrong = new ArrayList<>();
        for (Path file : files()) {
            MenuSpec spec = new MenuSpecLoader().parse(Files.readString(file, StandardCharsets.UTF_8));
            for (Map.Entry<String, MenuItemSpec> entry : spec.items().entrySet()) {
                MenuItemSpec item = entry.getValue();
                if (isBackground(item) && !isHouseFiller(item)) {
                    wrong.add(MENUS.relativize(file) + " " + entry.getKey() + " (" + item.material() + ")");
                }
            }
        }

        assertThat(wrong)
                .describedAs(
                        "panes that are not GRAY_STAINED_GLASS_PANE with decor { hide-tooltip = true } and no name")
                .isEmpty();
    }

    @Test
    @DisplayName("every layout file fills its screen with the grey pane")
    void everyLayoutFillerIsTheGreyPane() throws IOException {
        List<String> wrong = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(RESOURCES)) {
            for (Path file : walk.filter(path -> path.toString().endsWith(".conf"))
                    .sorted()
                    .toList()) {
                Matcher filler = LAYOUT_FILLER.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (filler.find()) {
                    if (!"GRAY_STAINED_GLASS_PANE".equals(filler.group(2))) {
                        wrong.add(RESOURCES.relativize(file) + " " + filler.group(1) + " = " + filler.group(2));
                    }
                }
            }
        }

        assertThat(wrong)
                .describedAs("layout fillers that are not GRAY_STAINED_GLASS_PANE")
                .isEmpty();
    }

    @Test
    @DisplayName("no code default fills a screen with a black pane")
    void noCodeDefaultIsABlackPane() throws IOException {
        List<String> wrong = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(SOURCE)) {
            for (Path file : walk.filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList()) {
                if (!BLACK_ON_PURPOSE.contains(file.getFileName().toString())
                        && Files.readString(file, StandardCharsets.UTF_8).contains("BLACK_STAINED_GLASS_PANE")) {
                    wrong.add(SOURCE.relativize(file).toString());
                }
            }
        }

        assertThat(wrong)
                .describedAs("code defaults that fill a screen with black panes instead of the house filler")
                .isEmpty();
    }

    private static boolean isBackground(MenuItemSpec item) {
        return item.material().toUpperCase(Locale.ROOT).endsWith("_STAINED_GLASS_PANE")
                && !item.click().hasAnyAction()
                && item.lore().isEmpty()
                && item.name().isBlank();
    }

    private static boolean isHouseFiller(MenuItemSpec item) {
        return "GRAY_STAINED_GLASS_PANE".equalsIgnoreCase(item.material())
                && item.name().isEmpty()
                && item.decor().meta().components().hideTooltip().equals(Optional.of(true));
    }

    private static List<Path> files() throws IOException {
        try (Stream<Path> walk = Files.walk(MENUS)) {
            return walk.filter(file -> file.toString().endsWith(".conf"))
                    .sorted()
                    .toList();
        }
    }
}
