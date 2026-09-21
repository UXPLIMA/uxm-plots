-- One row per player per plot. The headline number is how many different people have seen a plot
-- rather than how many times a door opened: a raw count of entries is farmed by walking in and out
-- of your own build, and every product in this market that shows one is showing that.
--
-- visits  how many separate times this player came back, each one past the cooldown
-- last_at when they were last there, which is what the cooldown is measured from
CREATE TABLE IF NOT EXISTS uxmplots_visit (
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    player_id   VARCHAR(36)  NOT NULL,
    visits      INT          NOT NULL,
    last_at     BIGINT       NOT NULL,
    PRIMARY KEY (world, x, z, player_id)
);
