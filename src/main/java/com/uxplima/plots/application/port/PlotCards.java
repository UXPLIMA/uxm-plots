package com.uxplima.plots.application.port;

import java.util.List;

import com.uxplima.plots.domain.gallery.GalleryCard;
import org.jspecify.annotations.NullMarked;

/**
 * Every claimed plot, flattened into what the gallery reads.
 *
 * <p>A separate port from {@link PlotRepository} because it is a separate cost. A protection check wants
 * one plot and wants it now; the gallery wants all of them with their ratings, their visits and their
 * owners' names attached, which is three stores and a name cache per row. Asking the plot repository for
 * that would put the gallery's cost on the path a block place takes.
 *
 * <p>Off a region thread, like every other port here.
 */
@NullMarked
public interface PlotCards {

    /** Every claimed plot as a card. The order is not promised: the gallery sorts what it is given. */
    List<GalleryCard> all();
}
