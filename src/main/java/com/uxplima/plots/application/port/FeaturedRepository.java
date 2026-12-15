package com.uxplima.plots.application.port;

import java.util.List;

import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.gallery.Featured;
import com.uxplima.plots.domain.gallery.Showcase;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface FeaturedRepository {

    List<Featured> all();

    void put(Featured featured);

    void take(PlotId plot, Showcase row);
}
