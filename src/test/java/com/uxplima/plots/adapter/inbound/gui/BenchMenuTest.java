package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.Confirmations;
import com.uxplima.plots.adapter.inbound.StaffBench;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

/**
 * The bench window asks twice before it takes something away, and once for everything else.
 *
 * <p>The commands behind these buttons are not asked twice. A button is easier to press by mistake than a
 * word is to type, and a reset or a delete pressed by mistake is a plot somebody has to be told about.
 */
final class BenchMenuTest {

    private final List<String> ran = new ArrayList<>();

    private final StaffBench.Verbs verbs = new StaffBench.Verbs() {
        @Override
        public void reset(Player staff) {
            ran.add("reset");
        }

        @Override
        public void snapshot(Player staff) {
            ran.add("snapshot");
        }

        @Override
        public void handOver(Player staff, String named) {
            ran.add("hand over");
        }

        @Override
        public void delete(Player staff) {
            ran.add("delete");
        }

        @Override
        public void unlock(Player staff) {
            ran.add("unlock");
        }

        @Override
        public void endPhase(Player staff, String contest) {
            ran.add("end phase");
        }

        @Override
        public void redstone(Player staff) {
            ran.add("redstone");
        }
    };

    private PlayerMock staff;
    private BenchMenu bench;

    @BeforeEach
    void setUp() {
        staff = MockBukkit.mock().addPlayer();
        bench = new BenchMenu(
                new MenuBindings(),
                () -> Optional.of(verbs),
                new Confirmations(Clock.fixed(Instant.parse("2026-09-22T12:00:00Z"), ZoneOffset.UTC)),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a reset runs on the second press and not the first")
    void resetIsAskedTwice() {
        bench.press(staff, BenchMenu.Verb.RESET);
        assertThat(ran).describedAs("the first press only asks").isEmpty();

        bench.press(staff, BenchMenu.Verb.RESET);
        assertThat(ran).containsExactly("reset");
    }

    @Test
    @DisplayName("a delete is asked twice as well")
    void deleteIsAskedTwice() {
        bench.press(staff, BenchMenu.Verb.DELETE);
        bench.press(staff, BenchMenu.Verb.DELETE);

        assertThat(ran).containsExactly("delete");
    }

    @Test
    @DisplayName("a press of one never confirms the other")
    void pressesDoNotMix() {
        bench.press(staff, BenchMenu.Verb.RESET);
        bench.press(staff, BenchMenu.Verb.DELETE);

        assertThat(ran)
                .describedAs("a reset pressed and then a delete pressed is two first presses")
                .isEmpty();
    }

    @Test
    @DisplayName("a picture and an unlock take nothing away, so they run on the first press")
    void theRestRunAtOnce() {
        bench.press(staff, BenchMenu.Verb.SNAPSHOT);
        bench.press(staff, BenchMenu.Verb.UNLOCK);

        assertThat(ran).containsExactly("snapshot", "unlock");
    }

    @Test
    @DisplayName("switching redstone back on takes nothing away, so it runs on the first press")
    void redstoneRunsAtOnce() {
        bench.press(staff, BenchMenu.Verb.REDSTONE);

        assertThat(ran).containsExactly("redstone");
    }

    @Test
    @DisplayName("with no bench built, because the admin command is off, a press does nothing")
    void noBenchNoVerb() {
        BenchMenu off = new BenchMenu(
                new MenuBindings(),
                Optional::empty,
                new Confirmations(),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)));

        off.press(staff, BenchMenu.Verb.SNAPSHOT);

        assertThat(ran).isEmpty();
    }

    @Test
    @DisplayName("the question before a delete is a Turkish sentence on a Turkish bench, with no English verb in it")
    void theQuestionIsOneSentenceInTheReadersLanguage() throws java.io.IOException {
        Locale turkish = Locale.forLanguageTag("tr");
        org.spongepowered.configurate.ConfigurationNode shipped =
                org.spongepowered.configurate.hocon.HoconConfigurationLoader.builder()
                        .path(java.nio.file.Path.of("src", "main", "resources", "messages", "messages_tr.conf"))
                        .build()
                        .load();
        BenchMenu turkishBench = new BenchMenu(
                new MenuBindings(),
                () -> Optional.of(verbs),
                new Confirmations(Clock.fixed(Instant.parse("2026-09-22T12:00:00Z"), ZoneOffset.UTC)),
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(turkish, shipped), turkish),
                        LocaleSource.ofDefault(turkish)));

        turkishBench.press(staff, BenchMenu.Verb.DELETE);

        String asked = staff.nextMessage();
        assertThat(asked).contains("sahibinden geri almak").doesNotContain("delete");
    }
}
