package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * An amount is written in the reader's name for its currency, and no amount reaches a player as its id.
 *
 * <p>A Turkish reader was told a plot cost "100.00 diamonds": thirty five lines put a price into a message with
 * the money's own text, which is the amount and the currency's id.
 */
final class ReadableMoneyTest {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    /** A price, an amount or a fee handed to a message as the money's own text. */
    private static final Pattern RAW = Pattern.compile("Text\\.placeholder\\(\\s*\"(price|amount|fee)\",\\s*[\\w.()]+"
            + "(\\.toString\\(\\)|\\.map\\((Object|Money)::toString\\))");

    private PlayerMock reader;

    @BeforeEach
    void setUp() {
        reader = MockBukkit.mock().addPlayer();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("the currency is named in the reader's language, and one no file names reads as its id")
    void theCurrencyIsNamed() throws IOException {
        Messages turkish = new Messages(
                MessageCatalogLoader.fromNodes(
                        Map.of(
                                TURKISH,
                                HoconConfigurationLoader.builder()
                                        .path(Path.of("src", "main", "resources", "messages", "messages_tr.conf"))
                                        .build()
                                        .load()),
                        TURKISH),
                LocaleSource.ofDefault(TURKISH));

        assertThat(ReadableMoney.of(money("diamonds", "100"), turkish, reader)).isEqualTo("100.00 elmas");
        assertThat(ReadableMoney.name(new CurrencyId("diamonds"), turkish, reader))
                .describedAs("a refusal that names a currency alone names it the same way")
                .isEqualTo("elmas");
        assertThat(ReadableMoney.of(money("shells", "3"), turkish, reader))
                .describedAs("an operator's own currency with no line anywhere still reads as something")
                .isEqualTo("3.00 shells");
    }

    @Test
    @DisplayName("no price, amount or fee reaches a message as the money's own text")
    void noAmountIsItsId() throws IOException {
        List<String> raw = new ArrayList<>();
        try (Stream<Path> sources = Files.walk(Path.of("src", "main", "java"))) {
            for (Path file :
                    sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (RAW.matcher(Files.readString(file, StandardCharsets.UTF_8)).find()) {
                    raw.add(file.getFileName().toString());
                }
            }
        }

        assertThat(raw).describedAs("write it with ReadableMoney").isEmpty();
        assertThat(RAW.matcher("Text.placeholder(\n        \"price\", poor.price().toString())")
                        .find())
                .isTrue();
        assertThat(RAW.matcher("Text.placeholder(\"fee\", contest.fee().map(Object::toString)")
                        .find())
                .describedAs("the form the contest info page used, which the first version of this scan missed")
                .isTrue();
    }

    @Test
    @DisplayName("no currency reaches a message as its id")
    void noCurrencyIsItsId() throws IOException {
        Pattern named = Pattern.compile("Text\\.placeholder\\(\\s*\"currency\",\\s*[\\w.()]+\\.id\\(\\)\\)");
        List<String> raw = new ArrayList<>();
        try (Stream<Path> sources = Files.walk(Path.of("src", "main", "java"))) {
            for (Path file :
                    sources.filter(path -> path.toString().endsWith(".java")).toList()) {
                if (named.matcher(Files.readString(file, StandardCharsets.UTF_8))
                        .find()) {
                    raw.add(file.getFileName().toString());
                }
            }
        }

        assertThat(raw).describedAs("name it with ReadableMoney.name").isEmpty();
        assertThat(named.matcher("Text.placeholder(\"currency\", price.currency().id())")
                        .find())
                .isTrue();
    }

    private static Money money(String currency, String amount) {
        return new Money(new CurrencyId(currency), new BigDecimal(amount));
    }
}
