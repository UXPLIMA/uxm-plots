package com.uxplima.plots.domain.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * One biome an operator decided this world offers.
 *
 * <p>The pair of names is the point. What a player types and what the server is asked for are two different
 * strings on purpose, so an operator can offer {@code summer} and hand over {@code minecraft:plains}, and a
 * player never reads a namespace to change the colour of their grass.
 */
final class BiomeChoiceTest {

    @Test
    @DisplayName("what a player types and what the server is asked for are two different names")
    void thetwoNamesAreSeparate() {
        BiomeChoice summer = new BiomeChoice("summer", "minecraft:plains", "");

        assertThat(summer.id()).isEqualTo("summer");
        assertThat(summer.biome()).isEqualTo("minecraft:plains");
    }

    @Test
    @DisplayName("a name is matched however it was typed, because a player types what they read")
    void anameIsLowered() {
        assertThat(new BiomeChoice("Snowy", "minecraft:snowy_taiga", "").id()).isEqualTo("snowy");
    }

    @Test
    @DisplayName("a choice with no node is one every owner in the world has")
    void ablankNodeIsFreeToAll() {
        assertThat(new BiomeChoice("plains", "minecraft:plains", "").freeToAll())
                .isTrue();
        assertThat(new BiomeChoice("snowy", "minecraft:snowy_taiga", "a.node").freeToAll())
                .isFalse();
    }

    @Test
    @DisplayName("a choice naming no biome is refused rather than offered and then silent")
    void anemptyBiomeIsRefused() {
        assertThatThrownBy(() -> new BiomeChoice("broken", "  ", ""))
                .describedAs("an entry that reaches a player's list and then does nothing when they pick"
                        + " it is worse than one that was never offered")
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("a choice with no name is one nobody can ask for")
    void anemptyNameIsRefused() {
        assertThatThrownBy(() -> new BiomeChoice(" ", "minecraft:plains", ""))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
