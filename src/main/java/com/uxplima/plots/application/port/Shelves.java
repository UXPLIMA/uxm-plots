package com.uxplima.plots.application.port;

import java.util.List;
import java.util.Optional;

import com.uxplima.plots.domain.shop.Offer;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface Shelves {

    List<String> kinds();

    List<Offer> of(String kind);

    Optional<Offer> find(String kind, String id);
}
