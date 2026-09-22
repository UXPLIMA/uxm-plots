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
 * <p>Three things are held here. The shipped currency file offers at least one enabled currency of a type
 * that needs nothing installed. Every currency any shipped file names is one the currency file declares:
 * a price written in {@code coins} on a server whose file calls it something else is a price nobody can
 * pay, and nothing else would say so. <b>And every one of them is a currency that works bare.</b>
 *
 * <p>The third was the clause this guard was named after and did not hold, and it cost exactly what the
 * paragraph above says it costs. The shipped shop priced four decorations in {@code coins}, which is the
 * Vault currency, which the shipped currency file ships turned off. A first install opened the shop to
 * four things with a price on each and nobody able to buy any of them. Declared is not the same as
 * usable, and this guard checked the first while its own name promised the second.
 *
 * <p>Two things hid it. Being declared was the whole test, so a currency that is off, or that needs a
 * plugin the operator has not got, read as fine. And the reader only saw a price whose currency was
 * alone on its line, so every reward in a contest file, written {@code { currency = "diamonds", amount =
 * 32 }}, was invisible to it: <b>the shipped rewards were never checked at all</b>, and requirement
 * seventy three names them in the same breath as the prices.
 */
final class EveryShippedPriceWorksBareTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path CURRENCIES = RESOURCES.resolve("currencies.conf");

    /** The types that need no other plugin: they are the player, and the player is always there. */
    private static final Set<String> NEEDS_NOTHING = Set.of("item", "experience");

    /**
     * A price naming its currency, wherever a shipped file writes it.
     *
     * <p>Anchored to the line was the first version and it saw only half the files: a reward is written
     * {@code { currency = "diamonds", amount = 32 }} and a price under a world is written the same way,
     * so every contest reward in this plugin was invisible to the thing that checks prices.
     *
     * <p>{@code tips-currency} and {@code sponsored-currency} are read too, because a currency is a
     * currency whatever the key in front of it is called, and both of those name one.
     */
    private static final Pattern NAMED = Pattern.compile("(?:^|[\\s{,])[a-z-]*currency\\s*=\\s*\"?([a-z0-9-]+)\"?");

    /**
     * Money an effect line moves, {@code [give-money] diamonds 1}, which names its currency before the amount.
     *
     * <p>A reward is as often a line as a block. The vote reward and the reporter's reward are effect lists,
     * and a currency written there was invisible to the reader above, so a shipped line paying in a money
     * the server has not got would have passed. A line with the amount alone names no currency and means the
     * preferred one, which is not a name to check.
     */
    private static final Pattern MOVED = Pattern.compile("\\[(?:give|take)-money\\]\\s+([a-z][a-z0-9-]*)\\s+\\S");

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
                for (String named : currenciesIn(withoutComments(file))) {
                    if (!ids.contains(named)) {
                        unpayable.add(file.getFileName() + " prices in '" + named + "'");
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

    @Test
    @DisplayName("every currency a shipped file names is one a bare server can actually pay in")
    void everyshippedPriceIsPayableBare() throws IOException {
        Set<String> bare = new LinkedHashSet<>();
        for (Map.Entry<Object, ? extends ConfigurationNode> entry : declared().entrySet()) {
            ConfigurationNode written = entry.getValue();
            String type = written.node("type").getString("").trim().toLowerCase(Locale.ROOT);
            if (written.node("enabled").getBoolean(true) && NEEDS_NOTHING.contains(type)) {
                bare.add(String.valueOf(entry.getKey()));
            }
        }

        List<String> unpayable = new ArrayList<>();
        for (Map.Entry<String, String> named : namedInShippedFiles().entrySet()) {
            if (!bare.contains(named.getKey())) {
                unpayable.add(named.getValue() + " prices in '" + named.getKey() + "'");
            }
        }

        // Declared is not the same as usable. The shipped shop priced four decorations in the Vault
        // currency, which the shipped currency file ships turned off, so a first install opened a window
        // with four things in it and a price on each and nobody able to buy any of them.
        assertThat(unpayable)
                .describedAs("A shipped price in a currency that is turned off, or that needs a plugin the"
                        + " operator has not installed, is a price nobody can pay on the day they install"
                        + " this. They do not conclude they are missing Vault. They conclude the plugin is"
                        + " broken, and from where they are sitting it is.")
                .isEmpty();
    }

    @Test
    @DisplayName("the reader sees a price written on one line, which is how every reward is written")
    void thereaderSeesAPriceOnOneLine() {
        // The anchored reader saw none of these, so the shipped contest rewards went unchecked for as long
        // as this guard has existed. A reader that cannot see a shape is worse than no reader: it reports
        // clean over the files it never opened.
        assertThat(currenciesIn("    money = [ { currency = \"diamonds\", amount = 32 } ]"))
                .containsExactly("diamonds");
        assertThat(currenciesIn("    price { currency = \"coins\", amount = 16 }"))
                .containsExactly("coins");
        assertThat(currenciesIn("  currency = \"diamonds\"")).containsExactly("diamonds");
        assertThat(currenciesIn("  tips-currency = \"diamonds\"")).containsExactly("diamonds");
        assertThat(currenciesIn("  sponsored-currency = \"\"")).isEmpty();
        assertThat(currenciesIn("  currency = \"\"")).isEmpty();
        assertThat(currenciesIn("    \"[give-money] diamonds 1\"")).containsExactly("diamonds");
        assertThat(currenciesIn("    \"[take-money] coins 50\"")).containsExactly("coins");
        assertThat(currenciesIn("    \"[give-money] 5\""))
                .describedAs("the amount alone is the preferred money, and names nothing to check")
                .isEmpty();
    }

    /** Every currency one piece of text names. */
    private static List<String> currenciesIn(String text) {
        List<String> found = new ArrayList<>();
        Matcher named = NAMED.matcher(text);
        while (named.find()) {
            found.add(named.group(1));
        }
        Matcher moved = MOVED.matcher(text);
        while (moved.find()) {
            found.add(moved.group(1));
        }
        return found;
    }

    /** One shipped file with its comment lines taken out, so a sentence about money is not a price. */
    private static String withoutComments(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8).replaceAll("(?m)^\\s*#.*$", "");
    }

    /** Every currency any shipped file names, with the file that names it. */
    private static Map<String, String> namedInShippedFiles() throws IOException {
        Map<String, String> found = new LinkedHashMap<>();
        try (Stream<Path> files = Files.walk(RESOURCES)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                if (file.equals(CURRENCIES)) {
                    continue;
                }
                for (String one : currenciesIn(withoutComments(file))) {
                    found.putIfAbsent(one, file.getFileName().toString());
                }
            }
        }
        return found;
    }

    private static Map<Object, ? extends ConfigurationNode> declared() throws IOException {
        ConfigurationNode root =
                HoconConfigurationLoader.builder().path(CURRENCIES).build().load();
        return root.node("currencies").childrenMap();
    }
}
