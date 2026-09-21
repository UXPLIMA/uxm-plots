-- What has been entered into a contest.
--
-- Kept apart from the contest files on purpose. A file is what was asked for and these rows are what
-- happened, so an operator who deletes last month's contest file does not thereby delete the record
-- of who won it.
--
-- One row per build per contest. The plot is the key beside the contest, not the player, because a
-- team of four is one entry: the people are in the table below.
--
-- Nothing here touches ownership. A team entering one plot leaves that plot exactly as owned as it
-- was, and when the contest closes nothing about the plot has changed.
CREATE TABLE IF NOT EXISTS uxmplots_entry (
    contest     VARCHAR(64)  NOT NULL,
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    team_name   VARCHAR(32)  NULL,
    entered_at  BIGINT       NOT NULL,
    PRIMARY KEY (contest, world, x, z)
);

-- Everybody behind one entry. One person for a solo entry, several for a team.
--
-- The team lives for this contest only, which is why they are here rather than anywhere a team could
-- be looked up on its own: a team that outlived its contest would be a second membership list beside
-- the plot's, with its own way of going stale.
CREATE TABLE IF NOT EXISTS uxmplots_entry_builder (
    contest     VARCHAR(64)  NOT NULL,
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    player_id   VARCHAR(36)  NOT NULL,
    PRIMARY KEY (contest, world, x, z, player_id)
);
