package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * A button that opens a staff window, or does a staff verb, asks for the node its command asks for.
 *
 * <p>The report queue and the inactive list are each behind their own node, and the windows link to each
 * other. A link that asked nothing would be a side door: a member of staff given the reports and not the
 * inactive list would walk from one into the other, and a window a server never gave somebody is a window
 * they can release plots from. The node is asked twice, as the view, so the button is not drawn at all, and
 * as the click's requirement, because a view is only what is drawn.
 */
final class EveryDoorToAStaffWindowAsksItsNodeTest {

    private static final Path MENUS = Path.of("src", "main", "resources", "menus");
    private static final Path DESCRIPTOR = Path.of("src", "main", "resources", "paper-plugin.yml");

    /** Each staff window and the node its command asks for. */
    private static final Map<String, String> GUARDED = Map.of(
            "open:staff", "uxmplots.admin.reports",
            "open:inactive", "uxmplots.admin.inactive",
            "open:bench", "uxmplots.admin.reports",
            // The bench's own buttons, each behind the node of the command it is.
            "plots:bench-reset", "uxmplots.admin.reset",
            "plots:bench-snapshot", "uxmplots.admin.snapshot",
            "plots:bench-delete", "uxmplots.admin.delete",
            "plots:bench-unlock", "uxmplots.admin.unlock",
            "plots:bench-redstone", "uxmplots.admin.redstone");

    @Test
    @DisplayName("every button that opens a staff window asks for its node, drawn and clicked")
    void everyDoorAsks() throws IOException {
        List<String> open = new ArrayList<>();
        int doors = 0;
        for (Path file : files()) {
            ConfigurationNode items =
                    HoconConfigurationLoader.builder().path(file).build().load().node("items");
            for (Map.Entry<Object, ? extends ConfigurationNode> item :
                    items.childrenMap().entrySet()) {
                String view = String.valueOf(item.getValue().node("view").raw());
                for (ConfigurationNode gesture :
                        item.getValue().node("click").childrenMap().values()) {
                    String actions = String.valueOf(
                            gesture.isList()
                                    ? gesture.raw()
                                    : gesture.node("actions").raw());
                    String requirements =
                            String.valueOf(gesture.node("requirements").raw());
                    for (Map.Entry<String, String> guarded : GUARDED.entrySet()) {
                        if (!actions.contains(guarded.getKey())) {
                            continue;
                        }
                        doors++;
                        String asked = "plots:holds:" + guarded.getValue();
                        if (!view.contains(asked) || !requirements.contains(asked)) {
                            open.add(file.getFileName() + " " + item.getKey() + " reaches " + guarded.getKey()
                                    + " without " + asked);
                        }
                    }
                }
            }
        }

        assertThat(doors)
                .describedAs("no button opens a staff window, which is a scan that stopped finding them")
                .isPositive();
        assertThat(open)
                .describedAs("a window link that asks nothing is a side door past the command's node")
                .isEmpty();
    }

    @Test
    @DisplayName("every node asked for here is one the plugin declares")
    void everyNodeIsDeclared() throws IOException {
        String descriptor = Files.readString(DESCRIPTOR);
        assertThat(GUARDED.values())
                .describedAs("a node nobody declares is one no server has granted, so the door would be shut")
                .allMatch(node -> descriptor.contains("  " + node + ":"));
    }

    private static List<Path> files() throws IOException {
        try (Stream<Path> found = Files.list(MENUS)) {
            return found.filter(path -> path.toString().endsWith(".conf"))
                    .sorted()
                    .toList();
        }
    }
}
