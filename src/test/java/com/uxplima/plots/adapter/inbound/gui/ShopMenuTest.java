package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.uxplima.plots.adapter.inbound.Shop;
import com.uxplima.plots.adapter.outbound.ShopWords;
import com.uxplima.plots.application.SetPersonality;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.domain.Money;
import com.uxplima.plots.domain.shop.Offer;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.spec.ClickKind;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Mockito;
import org.spongepowered.configurate.hocon.HoconConfigurationLoader;

/**
 * The shop says what a row costs and how the reader stands to it in their own words, and a click on something
 * they already have for nothing does not read as a refusal.
 *
 * <p>Found by a bot pressing every row on a scratch server. The window read "Costs" with nothing after it and
 * "You free", "You granted", "You for-sale". A click on a free disc answered "Pigstep is not something you can
 * buy", about a disc the player could already put on their plot.
 */
final class ShopMenuTest {

    private static final Locale TURKISH = Locale.forLanguageTag("tr");

    private final MenuBindings bindings = new MenuBindings();
    private final Shop shop = Mockito.mock(Shop.class);

    private PlayerMock reader;

    @BeforeEach
    void setUp() throws IOException {
        ServerMock server = MockBukkit.mock();
        reader = server.addPlayer();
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
        new ShopMenu(
                bindings,
                Mockito.mock(Windows.class),
                shop,
                new ShopWords(),
                Mockito.mock(SetPersonality.class),
                turkish,
                new DirectScheduler());
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("each row says its cost and the reader's standing in the reader's language")
    void aRowIsInWords() {
        assertThat(said("shop_cost", free())).isEqualTo("bedava");
        assertThat(said("shop_standing", free())).isEqualTo("herkese açık");
        assertThat(said("shop_cost", granted())).isEqualTo("satılmıyor");
        assertThat(said("shop_standing", granted())).isEqualTo("sana verildi");
        assertThat(said("shop_cost", forSale()))
                .describedAs("the currency in the reader's words, not its id")
                .isEqualTo("16.00 elmas");
        assertThat(said("shop_standing", forSale())).isEqualTo("satılık");
        assertThat(said("shop_state", forSale()))
                .describedAs("the raw word stays, for an operator's own line")
                .isEqualTo("for-sale");
    }

    @Test
    @DisplayName("a row is drawn with its catalogue's block and named in the reader's words")
    void aRowWearsItsIcon() throws java.io.IOException {
        assertThat(said("shop_icon", free())).isEqualTo("MUSIC_DISC_CAT");
        assertThat(said(
                        "shop_word",
                        new Shop.Row(
                                new Offer("weather", "storm", "@catalogue.weather.storm", "LIGHTNING_ROD", "", null),
                                false,
                                false)))
                .isEqualTo("Fırtına");
        // The window every server gets. It drew each row as paper, so a disc and a floor of gold looked alike.
        assertThat(java.nio.file.Files.readString(Path.of("src", "main", "resources", "menus", "shop.conf")))
                .contains("material = \"%shop_icon%\"");
    }

    @Test
    @DisplayName("a click on a free row says it is theirs already, and never reaches the till")
    void aFreeRowIsNotRefused() {
        buy(free());
        buy(granted());

        assertThat(read())
                .hasSize(2)
                .allMatch(line -> line.contains("zaten kullanabileceğin"))
                .noneMatch(line -> line.contains("satın alınabilecek bir şey değil"));
        Mockito.verifyNoInteractions(shop);
    }

    @Test
    @DisplayName("a click on a row for sale still goes to the till")
    void aRowForSaleIsBought() {
        buy(forSale());

        Mockito.verify(shop).buy(reader, "music", "otherside");
    }

    private String said(String name, Shop.Row row) {
        return bindings.placeholder(name)
                .orElseThrow()
                .apply(MenuContext.of(reader, null, 0).withEntry(row));
    }

    private void buy(Shop.Row row) {
        bindings.action("plots:shop-buy")
                .orElseThrow()
                .accept(new MenuActionContext(
                        MenuContext.of(reader, null, 0).withEntry(row), reader, ClickKind.LEFT, Map.of()));
    }

    private static Shop.Row free() {
        return new Shop.Row(new Offer("music", "cat", "Cat", "MUSIC_DISC_CAT", "", null), false, false);
    }

    private static Shop.Row granted() {
        return new Shop.Row(
                new Offer("music", "pigstep", "Pigstep", "MUSIC_DISC_PIGSTEP", "plots.disc", null), false, true);
    }

    private static Shop.Row forSale() {
        Money price = new Money(new CurrencyId("diamonds"), BigDecimal.valueOf(16));
        return new Shop.Row(
                new Offer("music", "otherside", "Otherside", "MUSIC_DISC_OTHERSIDE", "", price), false, false);
    }

    private List<String> read() {
        List<String> lines = new ArrayList<>();
        for (String line = reader.nextMessage(); line != null; line = reader.nextMessage()) {
            lines.add(line);
        }
        return lines;
    }
}
