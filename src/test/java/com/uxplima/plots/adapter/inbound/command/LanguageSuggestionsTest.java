package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import io.papermc.paper.command.brigadier.CommandSourceStack;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.uxplima.uxmlib.text.language.LanguageChoices;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * A language argument is completed with the languages this server has, and only those.
 *
 * <p>A completion that offers what the command then refuses is a bad interface, so the list is the same set of
 * message files the command accepts, filtered by what has been typed so far.
 */
final class LanguageSuggestionsTest {

    @Test
    @DisplayName("what has been typed is completed with the languages the server has that start with it")
    void theServersLanguages() {
        LanguageChoices choices = Mockito.mock(LanguageChoices.class);
        Mockito.when(choices.suggestions("t")).thenReturn(List.of("tr"));
        @SuppressWarnings("unchecked")
        CommandContext<CommandSourceStack> context = Mockito.mock(CommandContext.class);

        List<String> offered = new LanguageSuggestions(choices)
                .suggest(context, new SuggestionsBuilder("/plot lang t", 11)).join().getList().stream()
                        .map(Suggestion::getText)
                        .toList();

        assertThat(offered).containsExactly("tr");
    }
}
