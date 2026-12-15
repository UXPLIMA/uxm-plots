package com.uxplima.plots.adapter.inbound.command;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import io.papermc.paper.command.brigadier.CommandSourceStack;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.uxplima.uxmlib.command.annotation.SuggestionSource;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ListedSuggestions implements SuggestionSource {

    public static final String DESIGNS = "designs";

    public static final String TEMPLATES = "design-templates";

    private final Supplier<List<String>> listed;

    public ListedSuggestions(Supplier<List<String>> listed) {
        this.listed = Objects.requireNonNull(listed, "listed");
    }

    @Override
    public CompletableFuture<Suggestions> suggest(
            CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        String typed = builder.getRemaining().toLowerCase(Locale.ROOT);
        for (String entry : listed.get()) {
            if (entry.toLowerCase(Locale.ROOT).startsWith(typed)) {
                builder.suggest(entry);
            }
        }
        return builder.buildFuture();
    }
}
