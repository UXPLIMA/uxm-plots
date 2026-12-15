-- The builds that won something, kept for good.
--
-- Keyed by the contest and the place, never by the plot. The plot will be reset, sold, abandoned or
-- given to somebody else, and none of that reaches this row. That is the whole point: a hall of fame
-- that forgot a build because its plot changed hands would be a hall of fame about plots.
--
-- contest_name and team_name are written as they were on the day. A contest file that is edited next
-- year does not rewrite last year's winner, because a history an edit can change is not a history.
--
-- file names the block data on disk, under a folder this plugin never deletes from. There is no way
-- to take a row out of here and there is no way to delete the file: an archive with a delete is
-- something an argument can be won by editing.
CREATE TABLE IF NOT EXISTS {prefix}archive (
    contest      VARCHAR(64)  NOT NULL,
    place        INT          NOT NULL,
    contest_name VARCHAR(128) NOT NULL,
    world        VARCHAR(64)  NOT NULL,
    x            INT          NOT NULL,
    z            INT          NOT NULL,
    team_name    VARCHAR(128),
    score        DOUBLE PRECISION NOT NULL,
    archived_at  BIGINT       NOT NULL,
    file         VARCHAR(128) NOT NULL,
    PRIMARY KEY (contest, place)
);

-- Who built it. A build with nobody behind it is not worth keeping, so there is always at least one.
CREATE TABLE IF NOT EXISTS {prefix}archive_builder (
    contest   VARCHAR(64) NOT NULL,
    place     INT         NOT NULL,
    player_id VARCHAR(36) NOT NULL,
    PRIMARY KEY (contest, place, player_id)
);
