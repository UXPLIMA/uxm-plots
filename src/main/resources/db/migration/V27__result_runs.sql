-- A contest's result, one per run.
--
-- A contest that repeats, weekly or monthly, closes once a run under the same id. The result was keyed by the
-- contest and the place alone, so the second run's first place collided with the first run's: the insert failed,
-- the sweep threw every minute from then on, and nobody was announced or paid. The run is the moment it closed,
-- which is already on every row, so it joins the key here and on the builders.
CREATE TABLE IF NOT EXISTS uxmplots_contest_result (
    contest     VARCHAR(64)  NOT NULL,
    closed_at   BIGINT       NOT NULL,
    place       INT          NOT NULL,
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    team_name   VARCHAR(32)  NULL,
    score       VARCHAR(40)  NOT NULL,
    votes       INT          NOT NULL,
    PRIMARY KEY (contest, closed_at, place)
);

CREATE TABLE IF NOT EXISTS uxmplots_contest_result_builder (
    contest     VARCHAR(64)  NOT NULL,
    closed_at   BIGINT       NOT NULL,
    place       INT          NOT NULL,
    player_id   VARCHAR(36)  NOT NULL,
    PRIMARY KEY (contest, closed_at, place, player_id)
);

INSERT INTO uxmplots_contest_result (contest, closed_at, place, world, x, z, team_name, score, votes)
    SELECT contest, closed_at, place, world, x, z, team_name, score, votes FROM uxmplots_result;

INSERT INTO uxmplots_contest_result_builder (contest, closed_at, place, player_id)
    SELECT b.contest, r.closed_at, b.place, b.player_id
    FROM uxmplots_result_builder b
    JOIN uxmplots_result r ON r.contest = b.contest AND r.place = b.place;

DROP TABLE uxmplots_result_builder;
DROP TABLE uxmplots_result;
