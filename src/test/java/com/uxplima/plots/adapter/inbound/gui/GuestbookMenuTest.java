package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.inbound.command.PlayerDirectory;
import com.uxplima.plots.adapter.inbound.command.PlotReplies;
import com.uxplima.plots.application.Guestbook;
import com.uxplima.plots.domain.GuestbookNote;
import com.uxplima.plots.domain.NoteText;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.runtime.MenuControl;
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
import org.mockito.Mockito;
import org.slf4j.helpers.NOPLogger;

/**
 * The guestbook window dates a note in the reader's language, and draws itself again after a note is tended.
 *
 * <p>A date formatter given no locale takes the machine's, so a Turkish reader on an English host read "Sep 23"
 * under every note. And pinning or removing a note said so and left the page as it was: the window reads the book
 * when it is drawn, and nothing drew it, so a pinned note stayed where it was until the window was reopened.
 */
final class GuestbookMenuTest {

    private static final PlotId PLOT = PlotId.of("creative", 0, 0);
    private static final Instant WRITTEN = Instant.parse("2026-09-23T10:00:00Z");

    private final MenuBindings bindings = new MenuBindings();
    private final Guestbook guestbook = Mockito.mock(Guestbook.class);
    private final GuestbookNote note = new GuestbookNote(
            PLOT, UUID.randomUUID(), NoteText.of("What a lighthouse", 120, List.of()), WRITTEN, false);

    private Player owner;

    @BeforeEach
    void setUp() {
        ServerMock server = MockBukkit.mock();
        owner = Mockito.mock(Player.class);
        Mockito.when(owner.getUniqueId()).thenReturn(UUID.randomUUID());
        Mockito.when(owner.locale()).thenReturn(Locale.forLanguageTag("tr"));
        Mockito.when(guestbook.of(PLOT)).thenReturn(List.of(note));
        Mockito.when(guestbook.pin(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any()))
                .thenReturn(new Guestbook.Outcome.Pinned(note));
        Messages messages = new Messages(
                MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH), LocaleSource.ofDefault(Locale.ENGLISH));
        new GuestbookMenu(
                bindings,
                Mockito.mock(Windows.class),
                guestbook,
                new PlotReplies(
                        messages,
                        new PlayerDirectory(server),
                        (plot, flag) -> false,
                        plot -> false,
                        NOPLogger.NOP_LOGGER,
                        branch -> "/plot " + branch),
                messages,
                new DirectScheduler(),
                UUID::toString,
                Clock.fixed(WRITTEN, ZoneOffset.UTC));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a note is dated in the reader's language, whatever the machine's is")
    void theDateIsTheReaders() {
        MenuContext row = MenuContext.of(owner, PLOT, 0).withEntry(note);

        String when = bindings.placeholder("note_when").orElseThrow().apply(row);

        assertThat(when).contains("Eyl").doesNotContain("Sep");
    }

    @Test
    @DisplayName("pinning a note draws the window again, so the note moves where the owner can see it")
    void pinningRedraws() {
        MenuControl control = Mockito.mock(MenuControl.class);

        bindings.action("plots:note-pin")
                .orElseThrow()
                .accept(new MenuActionContext(
                        MenuContext.of(owner, PLOT, 0).withEntry(note), owner, ClickKind.LEFT, Map.of(), control));

        Mockito.verify(guestbook).pin(Mockito.any(), Mockito.eq(PLOT), Mockito.eq(note.author()), Mockito.eq(WRITTEN));
        Mockito.verify(control).refresh();
    }
}
