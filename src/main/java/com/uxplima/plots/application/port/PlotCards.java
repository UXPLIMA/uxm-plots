package com.uxplima.plots.application.port;

import java.util.List;

import com.uxplima.plots.domain.gallery.GalleryCard;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface PlotCards {

    List<GalleryCard> all();
}
