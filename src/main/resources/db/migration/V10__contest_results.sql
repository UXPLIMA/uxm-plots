-- How a contest ended.
--
-- The only stored half of a contest. The phase, the score and the standing are all worked out when
-- somebody asks, because a stored copy of any of them goes stale; a result cannot, because judging
-- is closed, the votes cannot change, and what happened is now a fact.
--
-- It is also what makes settling a contest happen exactly once. A contest that is closed and has no
-- row here owes its ladder a payout; one with a row has been paid. That question survives a restart,
-- a crash halfway through paying, and an operator reloading the file, and it needs no flag anywhere.
--
-- These rows outlive the contest file and the plot. An operator who deletes last month's contest has
-- not deleted who won it, and a winner who sells their plot has not sold the honour.
CREATE TABLE IF NOT EXISTS uxmplots_result (
    contest     VARCHAR(64)  NOT NULL,
    place       INT          NOT NULL,
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    team_name   VARCHAR(32)  NULL,
    score       VARCHAR(40)  NOT NULL,
    votes       INT          NOT NULL,
    closed_at   BIGINT       NOT NULL,
    PRIMARY KEY (contest, place)
);

-- Everybody who was behind a placed entry. A team is paid member by member.
CREATE TABLE IF NOT EXISTS uxmplots_result_builder (
    contest     VARCHAR(64)  NOT NULL,
    place       INT          NOT NULL,
    player_id   VARCHAR(36)  NOT NULL,
    PRIMARY KEY (contest, place, player_id)
);
