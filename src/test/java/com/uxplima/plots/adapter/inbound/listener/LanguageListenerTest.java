package com.uxplima.plots.adapter.inbound.listener;

import java.util.Locale;
import java.util.UUID;

import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerLocaleChangeEvent;

import com.uxplima.uxmlib.text.language.LanguageResolver;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * The language a client reports is written down against the player, so the next join is already in it.
 *
 * <p>The client's settings arrive a few ticks after the join, and a plugin reading only the player's locale draws
 * the first line of every join in the wrong language. Each report, and each later change in the client, is kept.
 */
final class LanguageListenerTest {

    @Test
    @DisplayName("a reported language is remembered against the player who reported it")
    void theReportIsKept() {
        LanguageResolver resolver = Mockito.mock(LanguageResolver.class);
        UUID id = UUID.randomUUID();
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(id);
        PlayerLocaleChangeEvent changed = Mockito.mock(PlayerLocaleChangeEvent.class);
        Mockito.when(changed.getPlayer()).thenReturn(player);
        Mockito.when(changed.locale()).thenReturn(Locale.forLanguageTag("tr"));

        new LanguageListener(resolver).onLocaleChange(changed);

        Mockito.verify(resolver).rememberClient(id, Locale.forLanguageTag("tr"));
    }
}
