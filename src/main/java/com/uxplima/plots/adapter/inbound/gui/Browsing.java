package com.uxplima.plots.adapter.inbound.gui;

import com.uxplima.plots.domain.gallery.GallerySort;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class Browsing {

    private volatile GallerySort sort = GallerySort.DEFAULT;

    private volatile int found;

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
