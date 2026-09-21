package com.uxplima.plots.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * Everything this plugin ships a price for works on a server with nothing else installed.
 *
 * <p>A first install is one jar in a folder. There is no Vault, no economy plugin, no placeholder
 * expansion, and a plugin whose shipped prices all name a currency that needs one of those is a plugin
 * whose first five minutes are a console full of refusals. The operator does not conclude that they are
 * missing Vault; they conclude that the plugin is broken, because from where they are sitting it is.
 *
 * <p>Two things are held here. The shipped currency file offers at least one enabled currency of a type
 * that needs nothing installed, and every currency any shipped file names is one the currency file
 * declares. The second half is what catches the ordinary mistake: a price written in {@code coins} on a
 * server whose file calls it something else is a price nobody can pay, and nothing else would say so.
 */
final class EveryShippedPriceWorksBareTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path CURRENCIES = RESOURCES.resolve("currencies.conf");

    /** The types that need no other plugin: they are the player, and the player is always there. */
    private static final Set<String> NEEDS_NOTHING = Set.of("item", "experience");

    /** A price naming its currency, as any shipped file writes it: {@code currency = "diamonds"}. */
    private static final Pattern NAMED = Pattern.compile("(?m)^\\s*currency\\s*=\\s*\"?([a-z0-9-]+)\"?\\s*$");

    @Test
    @DisplayName("the shipped currency file offers something that works with nothing else installed")
    void theshippedFileWorksBare() throws IOException {
        List<String> usableBare = new ArrayList<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> entry : declared().entrySet()) {
            ConfigurationNode written = entry.getValue();
            String type = written.node("type").getString("").trim().toLowerCase(Locale.ROOT);
            if (written.node("enabled").getBoolean(true) && NEEDS_NOTHING.contains(type)) {
                usableBare.add(String.valueOf(entry.getKey()));
            }
        }

        assertThat(usableBare)
                .describedAs("A first install is one jar in a folder: no Vault, no economy plugin, no"
                        + " placeholder expansion. Ship at least one enabled currency of a type that needs"
                        + " none of them, or the plugin's first five minutes are a console full of refusals"
                        + " and the operator concludes the plugin is broken.")
                .isNotEmpty();
    }

    @Test
    @DisplayName("every currency a shipped file names is one the shipped currency file declares")
    void everynamedCurrencyIsDeclared() throws IOException {
        Set<String> ids = new LinkedHashSet<>();
        declared().forEach((key, node) -> ids.add(String.valueOf(key)));

        List<String> unpayable = new ArrayList<>();
        try (Stream<Path> files = Files.walk(RESOURCES)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                if (file.equals(CURRENCIES)) {
                    continue;
                }
                Matcher named = NAMED.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (named.find()) {
                    if (!ids.contains(named.group(1))) {
                        unpayable.add(file.getFileName() + " prices in '" + named.group(1) + "'");
                    }
                }
            }
        }

        assertThat(unpayable)
                .describedAs("A price naming money this server does not have is a price nobody can pay, and"
                        + " nothing at runtime says so louder than a refusal at the moment somebody tries.")
                .isEmpty();
    }

    @Test
    @DisplayName("the currency file was really read, so a clean pass is not an empty scan")
    void thecurrencyFileWasRead() throws IOException {
        assertThat(declared())
                .describedAs("this plugin ships a currency file, so a read that finds no currency in it is a"
                        + " broken read rather than a file with nothing to say")
                .isNotEmpty();
    }

    private static Map<Object, ? extends ConfigurationNode> declared() throws IOException {
        ConfigurationNode root =
                HoconConfigurationLoader.builder().path(CURRENCIES).build().load();
        return root.node("currencies").childrenMap();
    }
}
