package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.uxplima.plots.adapter.outbound.work.PlotOperations;
import com.uxplima.plots.application.WhatTheyOwn;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.world.BiomeChoice;
import com.uxplima.plots.domain.world.PlotWorldSpec;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.plots.testing.Worlds;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Mockito;

/**
 * Putting the biome an owner chose on their build.
 *
 * <p>A biome the world does not offer and one the owner has not unlocked set nothing, and a biome the operator
 * wrote that this server does not have is said by name rather than set as nothing.
 */
final class PlotBiomesTest {

    private static final PlotWorldSpec SPEC = Worlds.withBiomes(
            "creative", List.of(new BiomeChoice("desert", "desert", ""), new BiomeChoice("moon", "example:moon", "")));

    private final PlotId plot = PlotId.of("creative", 0, 0);
    private final PlotOperations operations = Mockito.mock(PlotOperations.class);
    private final WhatTheyOwn owning = Mockito.mock(WhatTheyOwn.class);

    private PlayerMock owner;
    private PlotBiomes biomes;

    @BeforeEach
    void setUp() {
        owner = MockBukkit.mock().addPlayer();
        Mockito.when(owning.mayUse(Mockito.any(), Mockito.any())).thenReturn(true);
        Mockito.when(operations.setBiome(
                        Mockito.any(), Mockito.any(), Mockito.eq("desert"), Mockito.any(), Mockito.any()))
                .thenReturn(Optional.of(1));
        Mockito.when(operations.setBiome(
                        Mockito.any(), Mockito.any(), Mockito.eq("example:moon"), Mockito.any(), Mockito.any()))
                .thenReturn(Optional.empty());
        biomes = new PlotBiomes(
                operations,
                owning,
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new DirectScheduler(),
                square -> Set.of(square));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("a biome the world offers and the owner may use is set")
    void anOfferedBiomeIsSet() {
        biomes.set(owner, plot, SPEC, "desert");

        verifySet("desert", 1);
    }

    @Test
    @DisplayName("a biome the world does not offer, and a locked one, set nothing")
    void unknownAndLockedSetNothing() {
        biomes.set(owner, plot, SPEC, "jungle");
        Mockito.when(owning.mayUse(Mockito.any(), Mockito.any())).thenReturn(false);
        biomes.set(owner, plot, SPEC, "desert");

        Mockito.verify(operations, Mockito.never())
                .setBiome(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("a biome this server does not have is said by name")
    void aMissingBiomeIsSaid() {
        biomes.set(owner, plot, SPEC, "moon");

        List<String> said = new ArrayList<>();
        for (String line = owner.nextMessage(); line != null; line = owner.nextMessage()) {
            said.add(line);
        }
        assertThat(said)
                .anyMatch(line ->
                        line.contains("moon") && line.toLowerCase(Locale.ROOT).contains("server"));
    }

    private void verifySet(String biome, int times) {
        Mockito.verify(operations, Mockito.times(times))
                .setBiome(Mockito.eq(plot), Mockito.eq(SPEC), Mockito.eq(biome), Mockito.any(), Mockito.any());
    }
}
