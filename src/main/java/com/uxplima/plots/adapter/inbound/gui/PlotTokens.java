package com.uxplima.plots.adapter.inbound.gui;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.adapter.outbound.PlotWords;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.gallery.GalleryCard;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class PlotTokens {

    private final PlotWords words;

    public PlotTokens(PlotWords words) {
        this.words = Objects.requireNonNull(words, "words");
    }

    public void register(MenuBindings bindings) {
        Objects.requireNonNull(bindings, "bindings");
        for (String name : words.names()) {
            bindings.placeholder(name, context -> answer(context, name));
        }
    }

    public Optional<GalleryCard> cardOf(MenuContext context) {
        Object entry = context.entry().orElse(null);
        if (entry instanceof GalleryCard card) {
            return Optional.of(card);
        }
        return plotOf(context).flatMap(words::cardOf);
    }

    private static Optional<PlotId> plotOf(MenuContext context) {
        Object entry = context.entry().orElse(null);
        if (entry instanceof GalleryCard card) {
            return Optional.of(card.id());
        }
        if (entry instanceof PlotId id) {
            return Optional.of(id);
        }
        Object subject = context.subjectRaw().orElse(null);
        return subject instanceof PlotId id ? Optional.of(id) : Optional.empty();
    }

    private String answer(MenuContext context, String name) {
        Object entry = context.entry().orElse(null);
        if (entry instanceof GalleryCard card) {
            return words.of(card, name);
        }
        return plotOf(context).map(plot -> words.of(plot, name)).orElse("");
    }
}
