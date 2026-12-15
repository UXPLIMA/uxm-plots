package com.uxplima.plots.adapter.outbound;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

import com.uxplima.plots.adapter.inbound.Shop;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ShopWords {

    private final Map<String, Function<Shop.Row, String>> answers = built();

    public List<String> names() {
        return List.copyOf(answers.keySet());
    }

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
        map.put("shop_icon", row -> row.entry().icon());
        map.put(
                "shop_price",
                row -> row.entry().costs().map(ReadableMoney::plain).orElse(""));
        map.put("shop_state", Shop.Row::state);
        return Collections.unmodifiableMap(map);
    }
}
