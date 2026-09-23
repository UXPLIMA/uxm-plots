package com.uxplima.plots.adapter.outbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import com.uxplima.plots.application.port.Currencies;
import com.uxplima.plots.application.port.Currency;
import com.uxplima.plots.domain.CurrencyId;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.content.Operands;
import com.uxplima.uxmlib.content.SkillLevels;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.slf4j.Logger;

/**
 * What the one effect runner does when a list does not go to plan.
 *
 * <p>Two failures arrive here and they are not the same thing, though both are a {@code RuntimeException}
 * and one {@code catch} answered both until today.
 *
 * <p>A line the engine cannot read is a fault. The operator wrote something the grammar does not have,
 * nothing about it will ever work, and it belongs in the console with everything that helps them find it.
 *
 * <p>A cost that cannot be paid is not a fault. It is the gate the operator built, doing its job, and
 * the player it refused already knows: the lines before the cost have been said. Logging it as a fault
 * fills a busy server's console with a rule working, and answering "nothing ran" invites the caller to
 * put this plugin's own wording on top of words the player has just read.
 */
final class EffectsTest {

    private ServerMock server;
    private PlayerMock player;
    private Logger logger;
    private Effects effects;
    private DirectScheduler lanes;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        player = server.addPlayer();
        logger = mock(Logger.class);
        // A server with no economy declared, which is what refuses the cost below. It is also the most
        // common server: every shipped price here is zero and nothing has to be installed.
        lanes = new DirectScheduler();
        effects = new Effects(logger, server, lanes, EffectsTest::noMonies);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a line may name its words by catalogue key, and they are read in the player's language")
    void aLineNamesItsWordsByKey() throws org.spongepowered.configurate.serialize.SerializationException {
        org.spongepowered.configurate.ConfigurationNode english =
                org.spongepowered.configurate.BasicConfigurationNode.root();
        english.node("plot", "welcome").set("Welcome to the build");
        com.uxplima.uxmlib.text.message.Messages catalogue = new com.uxplima.uxmlib.text.message.Messages(
                com.uxplima.uxmlib.text.message.MessageCatalogLoader.fromNodes(
                        java.util.Map.of(java.util.Locale.ENGLISH, english), java.util.Locale.ENGLISH),
                com.uxplima.uxmlib.text.message.LocaleSource.ofDefault(java.util.Locale.ENGLISH));
        Effects reading =
                new Effects(logger, server, lanes, EffectsTest::noMonies, () -> java.util.Optional.of(catalogue));

        reading.run(player, List.of("[message] @plot.welcome"));

        assertThat(player.nextMessage())
                .describedAs("the catalogue's words, not the key an operator wrote to point at them")
                .contains("Welcome to the build");
    }

    @Test
    @DisplayName("a line named by key carries the words its list was run with, in the player's language")
    void aKeyedLineCarriesItsWords() throws org.spongepowered.configurate.serialize.SerializationException {
        org.spongepowered.configurate.ConfigurationNode turkish =
                org.spongepowered.configurate.BasicConfigurationNode.root();
        turkish.node("effect", "follow", "published").set("<builder>, <what> yapısını yayınladı.");
        java.util.Locale tr = java.util.Locale.forLanguageTag("tr");
        com.uxplima.uxmlib.text.message.Messages catalogue = new com.uxplima.uxmlib.text.message.Messages(
                com.uxplima.uxmlib.text.message.MessageCatalogLoader.fromNodes(java.util.Map.of(tr, turkish), tr),
                com.uxplima.uxmlib.text.message.LocaleSource.ofDefault(tr));
        Effects reading =
                new Effects(logger, server, lanes, EffectsTest::noMonies, () -> java.util.Optional.of(catalogue));

        reading.run(
                player,
                List.of("[message] @effect.follow.published"),
                java.util.Map.of("builder", "Steve", "what", "Sky Garden"));

        // The shipped follow notice was an English sentence in config.conf. As a key it reads in the player's
        // language, and it still has to say who built what.
        assertThat(player.nextMessage()).contains("Steve, Sky Garden yapısını yayınladı.");
    }

    @Test
    @DisplayName("a line written in the theme's roles reaches the player styled, its label in the reader's writing")
    void aLineInTheThemesRolesIsStyled() throws org.spongepowered.configurate.ConfigurateException {
        // The theme this plugin ships, which writes English in small capitals. The first version of this pass
        // ran over the whole line, small capitals and all, and it turned [message] into [ᴍᴇꜱꜱᴀɢᴇ]. The second
        // ran over the whole line without them, so the label of an effect line was the one label not in them.
        com.uxplima.uxmlib.text.style.Theme theme = com.uxplima.uxmlib.text.style.ThemeFiles.load(
                java.nio.file.Path.of("src", "main", "resources", "theme.conf"));
        assertThat(theme.smallCaps(java.util.Locale.ENGLISH)).isTrue();
        List<String> painted = new java.util.ArrayList<>();
        Effects styled = new Effects(
                logger, server, lanes, EffectsTest::noMonies, java.util.Optional::empty, (reader, words) -> {
                    painted.add(words);
                    return new com.uxplima.uxmlib.text.style.Styler(theme).tokens(words, java.util.Locale.ENGLISH);
                });

        // The line config.conf ships for a vote, with its two words filled in.
        styled.run(
                player,
                List.of(
                        "[message] <tag:'PLOTS'><body>Thank you for looking. <value>1</value> of <value>10</value> today."));

        // The mock hands a message back with its colours as section codes, which are not what is being read here.
        assertThat(String.valueOf(player.nextMessage()).replaceAll("\u00a7.", ""))
                .describedAs("the vote thanks reached a player as <tag:'PLOTS'><body>Thank you for looking.")
                .doesNotContain("<tag", "<body>", "<value>")
                .containsIgnoringCase("1 of 10 today")
                .describedAs("the label is written the way the reader's language writes every other label")
                .contains("ᴘʟᴏᴛꜱ");
        assertThat(painted)
                .describedAs("the pass is handed the words, never the prefix the engine reads")
                .isNotEmpty()
                .noneMatch(words -> words.contains("[message]"));
    }

    @Test
    @DisplayName("a skill level an operator compares is read off the skill plugin, not left as the token")
    void askillLevelIsRead() {
        Operands.readingSkills(new SkillLevels() {
            @Override
            public boolean active() {
                return true;
            }

            @Override
            public OptionalInt levelOf(UUID player, String skill) {
                return "mining".equals(skill) ? OptionalInt.of(60) : OptionalInt.empty();
            }
        });
        try {
            effects.run(
                    player,
                    List.of(
                            "[message] {if=%mcmmo_level_mining% >= 50} reached",
                            "[message] {if=%mcmmo_level_mining% >= 70} beyond"));

            assertThat(player.nextMessage())
                    .describedAs("sixty is at least fifty, which a token read as written never is")
                    .contains("reached");
            assertThat(player.nextMessage())
                    .describedAs("and sixty is not seventy, so the comparison is a comparison")
                    .isNull();
        } finally {
            Operands.forgetEverything();
        }
    }

    @Test
    @DisplayName("a list asked for on the player's own thread runs there and then")
    void aListOnThePlayersThreadRunsAtOnce() {
        int before = lanes.scheduled;

        assertThat(effects.run(player, List.of("[message] here"))).isTrue();

        assertThat(lanes.scheduled)
                .describedAs("nothing to hand over: the caller is already where the player is")
                .isEqualTo(before);
        assertThat(player.nextMessage()).contains("here");
    }

    @Test
    @DisplayName("a list asked for off the player's thread is handed to the player's own lane")
    void aListOffThePlayersThreadGoesToThePlayer() throws InterruptedException {
        int before = lanes.scheduled;
        boolean[] answered = new boolean[1];

        // The async lane, which is where a contest vote is judged and a report is decided. A line paid in an
        // item currency puts items into an inventory, and an inventory belongs to its player's region.
        Thread elsewhere = new Thread(() -> answered[0] = effects.run(player, List.of("[message] there")));
        elsewhere.start();
        elsewhere.join();

        assertThat(answered[0])
                .describedAs("a list that was read is a list that will run, so the caller keeps its answer")
                .isTrue();
        assertThat(lanes.scheduled)
                .describedAs("run on the player's lane, not on the thread that asked")
                .isEqualTo(before + 1);
        assertThat(player.nextMessage()).contains("there");
    }

    @Test
    @DisplayName("a list that cannot be read is answered false wherever it was asked from")
    void anUnreadableListIsFalseOffThread() throws InterruptedException {
        boolean[] answered = {true};

        Thread elsewhere = new Thread(() -> answered[0] = effects.run(player, List.of("[not-a-verb] x")));
        elsewhere.start();
        elsewhere.join();

        assertThat(answered[0])
                .describedAs("read before the hop, so the caller can still say its own line")
                .isFalse();
    }

    @Test
    @DisplayName("a cost nobody can pay stops the list and is not a fault")
    void arefusedCostIsNotAFault() {
        boolean ran = effects.run(player, List.of("[message] before", "[take-money] 50", "[message] after"));

        assertThat(ran)
                .describedAs("the list ran and stopped where the operator's own cost said it should. False"
                        + " means nothing ran, and the caller would then say its own line on top of the"
                        + " words the player has already read.")
                .isTrue();
        verify(logger, never()).warn(anyString(), anyString(), any(Throwable.class));
    }

    @Test
    @DisplayName("a line the engine cannot read is a fault, and it is said out loud")
    void anunreadableLineIsAFault() {
        boolean ran = effects.run(player, List.of("[not-a-verb] whatever"));

        assertThat(ran)
                .describedAs("nothing ran, so the caller falls back to its own line rather than leaving"
                        + " the player with no answer at all")
                .isFalse();
        verify(logger).warn(anyString(), anyString(), any(Throwable.class));
    }

    @Test
    @DisplayName("an empty list is the operator asking for this plugin's own words")
    void anemptyListRunsNothing() {
        assertThat(effects.run(player, List.of())).isFalse();
        verify(logger, never()).warn(anyString(), anyString(), any(Throwable.class));
    }

    /** A server with nothing declared, so every currency is unknown and every cost is refused. */
    private static Currencies noMonies() {
        return new Currencies() {

            @Override
            public Optional<Currency> find(CurrencyId id) {
                return Optional.empty();
            }

            @Override
            public Optional<Currency> preferred() {
                return Optional.empty();
            }
        };
    }
}
