package com.uxplima.plots.adapter.inbound.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.entity.Player;

import com.uxplima.plots.application.JudgeEntry;
import com.uxplima.plots.domain.PlotId;
import com.uxplima.plots.domain.contest.ContestEntry;
import com.uxplima.plots.domain.contest.ContestScore;
import com.uxplima.plots.domain.contest.ContestSpec;
import com.uxplima.plots.domain.contest.ContestVote;
import com.uxplima.plots.testing.DirectScheduler;
import com.uxplima.uxmlib.menu.binding.MenuBindings;
import com.uxplima.uxmlib.menu.runtime.MenuActionContext;
import com.uxplima.uxmlib.menu.runtime.MenuContext;
import com.uxplima.uxmlib.menu.spec.ClickKind;
import com.uxplima.uxmlib.text.message.LocaleSource;
import com.uxplima.uxmlib.text.message.MessageCatalogLoader;
import com.uxplima.uxmlib.text.message.Messages;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * The scorecard pays for a new vote and never for a changed one.
 *
 * <p>Requirement sixty one pays a voter for looking at a build, with a daily cap, because without one the reward is
 * a farm. Somebody who changes their mind about an entry has not looked at a second build, so a changed vote is
 * not paid. The card is where the tour sends every voter, so this is where the rule has to hold.
 */
final class ScorecardMenuTest {

    private static final PlotId ENTRY = PlotId.of("contest", 0, 0);

    private final MenuBindings bindings = new MenuBindings();
    private final JudgeEntry judging = Mockito.mock(JudgeEntry.class);
    private final ContestSpec contest = Mockito.mock(ContestSpec.class, Mockito.RETURNS_DEEP_STUBS);
    private final List<Player> paid = new ArrayList<>();

    private final UUID voterId = UUID.randomUUID();

    private Player voter;
    private ScorecardMenu scorecard;

    @BeforeEach
    void setUp() {
        voter = Mockito.mock(Player.class);
        Mockito.when(voter.getUniqueId()).thenReturn(voterId);
        Mockito.when(voter.locale()).thenReturn(Locale.ENGLISH);
        Mockito.when(contest.judging().categories()).thenReturn(List.of());
        Mockito.when(judging.voteOf(Mockito.any(), Mockito.any(), Mockito.any()))
                .thenReturn(Optional.<ContestVote>empty());
        scorecard = new ScorecardMenu(
                bindings,
                Mockito.mock(Windows.class),
                () -> judging,
                new Messages(
                        MessageCatalogLoader.fromNodes(Map.of(), Locale.ENGLISH),
                        LocaleSource.ofDefault(Locale.ENGLISH)),
                new DirectScheduler(),
                () -> "/contest tour",
                paid::add);
        scorecard.open(voter, contest, ENTRY);
    }

    @Test
    @DisplayName("a new vote sent from the card is paid")
    void aNewVoteIsPaid() {
        judged(false);

        send();

        assertThat(paid).containsExactly(voter);
    }

    @Test
    @DisplayName("a changed vote sent from the card is not paid, because no second build was looked at")
    void aChangedVoteIsNotPaid() {
        judged(true);

        send();

        assertThat(paid).isEmpty();
    }

    @Test
    @DisplayName("a card sent without being opened writes and pays nothing")
    void noCardNoVote() {
        scorecard.forget(voterId);

        send();

        Mockito.verify(judging, Mockito.never()).judge(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any());
        assertThat(paid).isEmpty();
    }

    @Test
    @DisplayName("the row every card has reads as a word, not as the id its votes are stored under")
    void theRowReadsAsAWord() {
        String drawn = bindings.placeholder("card_category")
                .orElseThrow()
                .apply(MenuContext.of(voter, null, 0)
                        .withEntry(new ScorecardMenu.Row(
                                ContestVote.OVERALL,
                                com.uxplima.plots.domain.Stars.parse(3).orElseThrow())));

        // A contest with no categories scores one row, and every card drew it as "overall" in every language.
        assertThat(drawn).isEqualTo("Overall");
    }

    private void judged(boolean changed) {
        Mockito.when(judging.judge(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.anyMap()))
                .thenReturn(new JudgeEntry.Outcome.Judged(
                        Mockito.mock(ContestEntry.class), Mockito.mock(ContestScore.class), changed));
    }

    private void send() {
        bindings.action("plots:card-send")
                .orElseThrow()
                .accept(new MenuActionContext(MenuContext.of(voter, null, 0), voter, ClickKind.LEFT, Map.of()));
    }
}
