-- What people have said about the entries in a contest.
--
-- One row per voter per entry per category. A public vote is one row under 'overall'; a jury member
-- scoring build, detail and theme is three. One shape covers both, so everything that reads a vote
-- reads the same rows either way.
--
-- A vote can be changed until judging closes, which is a delete and an insert rather than an update:
-- a jury member who drops a category would otherwise leave the old row behind.
--
-- There is no score column anywhere. A score is worked out from these rows every time anybody asks,
-- for the reason a contest phase is never stored: a stored score is wrong the moment somebody
-- changes their vote, and fixing it needs a routine that runs on the morning it is needed and has
-- therefore never been tested.
CREATE TABLE IF NOT EXISTS uxmplots_vote (
    contest     VARCHAR(64)  NOT NULL,
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    voter_id    VARCHAR(36)  NOT NULL,
    category    VARCHAR(32)  NOT NULL,
    stars       INT          NOT NULL,
    voted_at    BIGINT       NOT NULL,
    is_jury     INT          NOT NULL,
    PRIMARY KEY (contest, world, x, z, voter_id, category)
);
