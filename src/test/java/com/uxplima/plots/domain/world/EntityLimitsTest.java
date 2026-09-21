package com.uxplima.plots.domain.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Two numbers and a table, and the reading of zero that is the same everywhere in this plugin. */
final class EntityLimitsTest {

    @Test
    @DisplayName("the table answers for what it names and the default answers for the rest")
    void thetableBeatsTheDefault() {
        EntityLimits limits = new EntityLimits(12, 0, Map.of("MINECART", 4));

        assertThat(limits.forType("MINECART")).isEqualTo(4);
        assertThat(limits.forType("COW")).isEqualTo(12);
    }

    @Test
    @DisplayName("a kind is named in whatever case the operator wrote it")
    void thecaseDoesNotMatter() {
        EntityLimits limits = new EntityLimits(0, 0, Map.of("minecart", 4));

        assertThat(limits.forType("MINECART")).isEqualTo(4);
        assertThat(limits.forType("Minecart")).isEqualTo(4);
    }

    @Test
    @DisplayName("zero is no limit, at every level")
    void zeroIsNoLimit() {
        assertThat(EntityLimits.none().limitsAnything()).isFalse();
        assertThat(new EntityLimits(0, 0, Map.of("COW", 0)).limitsAnything()).isFalse();
        assertThat(new EntityLimits(0, 0, Map.of("COW", 1)).limitsAnything()).isTrue();
        assertThat(new EntityLimits(1, 0, Map.of()).limitsAnything()).isTrue();
        assertThat(new EntityLimits(0, 1, Map.of()).limitsAnything()).isTrue();
    }

    @Test
    @DisplayName("a negative limit is refused rather than read as none")
    void anegativeLimitIsRefused() {
        assertThatThrownBy(() -> new EntityLimits(-1, 0, Map.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EntityLimits(0, -1, Map.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new EntityLimits(0, 0, Map.of("COW", -1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("the table cannot be changed through the map it was built from")
    void thetableIsCopied() {
        Map<String, Integer> mutable = new java.util.LinkedHashMap<>(Map.of("COW", 4));
        EntityLimits limits = new EntityLimits(0, 0, mutable);

        mutable.clear();

        assertThat(limits.forType("COW")).isEqualTo(4);
    }
}
