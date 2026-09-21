package com.uxplima.plots.adapter.inbound.gui;

import com.uxplima.plots.domain.gallery.GallerySort;
import org.jspecify.annotations.NullMarked;

/**
 * What the gallery last answered, for the bar along the bottom of one open window.
 *
 * <p>The engine holds what the viewer asked for: which page they are on, which order they picked, which
 * filters they set. What it does not hold is what came back, and the bar wants to say that: sorted by
 * trending, forty two found. So the page callback writes it down here and the tiles read it.
 *
 * <p>One of these per open window, handed in as the window's subject. Two players browsing are two of them,
 * and neither can see the other's.
 *
 * <p>Both fields are volatile. A click arrives on the viewer's thread and the page behind it is read on the
 * async lane, so the write and the read are on different threads by design.
 */
@NullMarked
public final class Browsing {

    private volatile GallerySort sort = GallerySort.DEFAULT;

    private volatile int found;

    /** What the order was and how many matched, the last time a page was read. */
    public void answered(GallerySort order, int matched) {
        this.sort = order;
        this.found = matched;
    }

    public GallerySort sort() {
        return sort;
    }

    public int found() {
        return found;
    }
}
