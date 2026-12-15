package com.uxplima.plots.domain.shop;

import java.util.Objects;
import java.util.Optional;

import com.uxplima.plots.domain.Money;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
public record Offer(
        String kind,
        String id,
        String word,
        String icon,
        String permission,
        @Nullable Money price) {

    public Offer {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(word, "word");
        Objects.requireNonNull(icon, "icon");
        Objects.requireNonNull(permission, "permission");
        if (kind.isBlank() || id.isBlank()) {
            throw new IllegalArgumentException("an offer has to say what it is");
        }
    }

    public Optional<Money> costs() {
        return Optional.ofNullable(price);
    }

    public boolean freeToAll() {
        return permission.isBlank() && price == null;
    }
}
