-- One row per player per plot. A second vote from the same player replaces the first rather than
-- adding to it, which is what makes an average mean anything.
--
-- stars    one to five
-- rated_at when they said it, which the trending score reads: a vote halves in weight with age, so
--          a plot built this week can be found at all.
CREATE TABLE IF NOT EXISTS uxmplots_rating (
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    player_id   VARCHAR(36)  NOT NULL,
    stars       INT          NOT NULL,
    rated_at    BIGINT       NOT NULL,
    PRIMARY KEY (world, x, z, player_id)
);
