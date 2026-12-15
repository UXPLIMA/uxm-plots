package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.uxplima.uxmlib.config.HoconConfig;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;

class WindowTitlesFitTest {

    private static final int ROOM = 160;

    private static final Path RESOURCES = Path.of("src/main/resources");

    private static final Pattern TITLE = Pattern.compile("title\\s*=\\s*\"@([a-z0-9.-]+)(\\.%[a-z_]+%)?\"");

    private static final Map<Character, Integer> NARROW = Map.ofEntries(
            Map.entry(' ', 4),
            Map.entry('i', 2),
            Map.entry('l', 3),
            Map.entry('t', 4),
            Map.entry('f', 5),
            Map.entry('k', 5),
            Map.entry('I', 4),
            Map.entry('.', 2),
            Map.entry(',', 2),
            Map.entry(':', 2),
            Map.entry(';', 2),
            Map.entry('!', 2),
            Map.entry('|', 2),
            Map.entry('\'', 2),
            Map.entry('"', 5),
            Map.entry('(', 5),
            Map.entry(')', 5),
            Map.entry('<', 5),
            Map.entry('>', 5),
            Map.entry('*', 5),
            Map.entry('@', 7),
            Map.entry('~', 7),
            Map.entry('«', 7),
            Map.entry('»', 7));

    @Test
    void everyWindowTitleFitsItsChest() throws IOException {
        Set<String> keys = titleKeys();
        assertThat(keys).as("window titles found in menus/").isNotEmpty();
        List<String> tooWide = new ArrayList<>();
        try (Stream<Path> files = Files.list(RESOURCES.resolve("messages"))) {
            for (Path file : files.sorted().toList()) {
                ConfigurationNode root = HoconConfig.load(file).nodeAt();
                for (String key : keys) {
                    for (ConfigurationNode line : linesAt(root, key)) {
                        String text = line.getString("");
                        int width = width(text);
                        if (width > ROOM) {
                            tooWide.add(file.getFileName() + " " + key + " (" + width + "): " + text);
                        }
                    }
                }
            }
        }
        assertThat(tooWide).isEmpty();
    }

    private static Set<String> titleKeys() throws IOException {
        Set<String> keys = new TreeSet<>();
        try (Stream<Path> files = Files.list(RESOURCES.resolve("menus"))) {
            for (Path file : files.toList()) {
                Matcher found = TITLE.matcher(Files.readString(file));
                while (found.find()) {
                    keys.add(found.group(1) + (found.group(2) == null ? "" : ".*"));
                }
            }
        }
        return keys;
    }

    private static List<ConfigurationNode> linesAt(ConfigurationNode root, String key) {
        boolean children = key.endsWith(".*");
        String path = children ? key.substring(0, key.length() - 2) : key;
        ConfigurationNode node = root.node((Object[]) path.split("\\."));
        if (node.virtual()) {
            return List.of();
        }
        return children ? List.copyOf(node.childrenMap().values()) : List.of(node);
    }

    private static int width(String line) {
        String plain = line.replaceAll("<[^>]+>", "");
        int width = 0;
        for (int at = 0; at < plain.length(); at++) {
            width += NARROW.getOrDefault(plain.charAt(at), 6);
        }
        return width;
    }
}
