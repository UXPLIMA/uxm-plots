package com.uxplima.plots.adapter.outbound;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

import com.uxplima.plots.adapter.inbound.Shop;
import com.uxplima.plots.domain.Money;
import org.jspecify.annotations.NullMarked;

/**
 * What this plugin can say about a row of the shop, in one vocabulary.
 *
 * <p>The same shape and the same reason as {@link PlotWords} and {@link HallWords}: the names and the
 * answers are one structure, so a name cannot be offered and left unanswered, and an answer cannot exist
 * under a name nothing offers.
 *
 * <p>Its own vocabulary rather than more names in one of the others, because a shop row is about a thing on
 * offer and not about a plot. {@code shop_word} is what a disc is called; {@code plot_name} is what a
 * builder called their house. Sharing a vocabulary between them would be one word meaning two things.
 */
@NullMarked
public final class ShopWords {

    private final Map<String, Function<Shop.Row, String>> answers = built();

    /** Every name this plugin answers about a row, in the order they are worth reading. */
    public List<String> names() {
        return List.copyOf(answers.keySet());
    }

    /** What {@code name} says about {@code row}, or empty when it is not a name this plugin knows. */
    public String of(Shop.Row row, String name) {
        Objects.requireNonNull(row, "row");
        Objects.requireNonNull(name, "name");
        Function<Shop.Row, String> answer = answers.get(name);
        return answer == null ? "" : answer.apply(row);
    }

    private static Map<String, Function<Shop.Row, String>> built() {
        Map<String, Function<Shop.Row, String>> map = new LinkedHashMap<>();
        map.put("shop_id", row -> row.entry().id());
        map.put("shop_word", row -> row.entry().word());
        map.put("shop_kind", Shop.Row::kind);
        // The block the catalogue draws the thing with. The shop drew every row as paper, so a disc, a lantern
        // and a floor of gold looked alike until somebody read them.
        map.put("shop_icon", row -> row.entry().icon());
        // Empty rather than a zero for something that is not for sale. A price of nought reads as free,
        // and a thing behind a permission node is not free: it is not for sale at all.
        map.put("shop_price", row -> row.entry().costs().map(Money::toString).orElse(""));
        map.put("shop_state", Shop.Row::state);
        // Kept in the order it was written rather than copied into an immutable map, because Map.copyOf
        // salts its walk order per run and this list is what a window and a set of docs are read in.
        return Collections.unmodifiableMap(map);
    }
}
