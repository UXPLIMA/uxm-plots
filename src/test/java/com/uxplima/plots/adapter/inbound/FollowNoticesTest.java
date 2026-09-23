package com.uxplima.plots.adapter.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.entity.Player;

import com.uxplima.plots.adapter.outbound.Effects;
import com.uxplima.plots.application.Following;
import com.uxplima.plots.application.PlotLevels;
import com.uxplima.plots.application.port.PlotRepository;
import com.uxplima.plots.domain.Plot;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.level.PlotLevel;
import com.uxplima.plots.domain.social.Milestone;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockito.Mockito;

/**
 * Who hears what a followed builder did, and when a level is news.
 *
 * <p>Requirement forty five. A follower who is online hears it through the operator's list, somebody away hears
 * nothing and is not owed it later, an empty list turns the milestone off, a restart announces nothing, and a
 * level only counts as news when it rose.
 */
final class FollowNoticesTest {

    private final UUID builder = UUID.randomUUID();
    private final PlotId plot = PlotId.of("creative", 0, 0);
    private final List<String> told = new ArrayList<>();

    private final Following following = Mockito.mock(Following.class);
    private final PlotLevels levels = Mockito.mock(PlotLevels.class);
    private final PlotRepository plots = Mockito.mock(PlotRepository.class);
    private final Effects effects = Mockito.mock(Effects.class);

    private ServerMock server;
    private PlayerMock online;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        online = server.addPlayer();
        Mockito.when(following.toTellAbout(builder)).thenReturn(List.of(online.getUniqueId(), UUID.randomUUID()));
        Mockito.when(following.everybodyFollowed()).thenReturn(Set.of(builder));
        Mockito.when(plots.ownedBy(builder)).thenReturn(List.of(Plot.claimedBy(plot, builder, Instant.EPOCH)));
        Mockito.when(effects.run(Mockito.any(Player.class), Mockito.anyList(), Mockito.anyMap()))
                .thenAnswer(asked -> told.add(((Player) asked.getArgument(0)).getName() + " "
                        + String.valueOf(((Map<?, ?>) asked.getArgument(2)).get("what"))));
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    @DisplayName("an online follower hears it, one who is away does not, and an empty list says nothing")
    void onlyTheOnlineHear() {
        notices(Map.of(Milestone.PUBLISHED, List.of("[message] <builder> finished <what>")))
                .tell(builder, Milestone.PUBLISHED, "Lighthouse");
        notices(Map.of()).tell(builder, Milestone.PUBLISHED, "Lighthouse");

        assertThat(told).containsExactly(online.getName() + " Lighthouse");
    }

    @Test
    @DisplayName("a restart announces nothing, a level that rose is news, and one that fell is not")
    void onlyARiseIsNews() {
        FollowNotices notices = notices(Map.of(Milestone.LEVELLED, List.of("[message] <builder> reached <what>")));

        levelIs(3);
        notices.watchLevels();
        levelIs(4);
        notices.watchLevels();
        levelIs(2);
        notices.watchLevels();

        assertThat(told)
                .describedAs("the first look is seeded, then four is news and two is not")
                .containsExactly(online.getName() + " 4");
    }

    private void levelIs(int level) {
        PlotLevel now = Mockito.mock(PlotLevel.class);
        Mockito.when(now.level()).thenReturn(level);
        Mockito.when(levels.of(plot)).thenReturn(now);
    }

    private FollowNotices notices(Map<Milestone, List<String>> lines) {
        return new FollowNotices(following, plots, levels, effects, server, who -> "Ada", () -> lines);
    }
}
