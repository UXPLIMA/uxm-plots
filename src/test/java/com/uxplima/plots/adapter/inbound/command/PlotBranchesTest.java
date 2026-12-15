package com.uxplima.plots.adapter.inbound.command;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PlotBranchesTest {

    private final PlotBranches branches = PlotBranches.read();

    @Test
    void aBranchOfPlotCarriesItsWordsAndNode() {
        assertThat(branches.find("slots-buy")).hasValueSatisfying(branch -> {
            assertThat(branch.root()).isEqualTo("plot");
            assertThat(branch.key()).isEqualTo("slots-buy");
            assertThat(branch.fallbackName()).isEqualTo("slots buy");
            assertThat(branch.permission()).isEqualTo("uxmplots.slots");
        });
    }

    @Test
    void aBranchOfContestIsNamedUnderContest() {
        assertThat(branches.find("contest.hall"))
                .hasValueSatisfying(branch -> assertThat(branch.root()).isEqualTo("contest"));
        assertThat(branches.find("hall")).isEmpty();
    }

    @Test
    void theBareContestIsTheCommandItself() {
        assertThat(branches.find("contest"))
                .hasValueSatisfying(branch -> assertThat(branch.key()).isEmpty());
    }

    @Test
    void aNameNoCommandDeclaresIsNotABranch() {
        assertThat(branches.find("fly")).isEmpty();
    }
}
