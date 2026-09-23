-- Contest prizes that could not be handed over when the contest closed, because the winner was away and
-- the currency lives inside a player. Paid on their next join, and the row goes as it is paid.
--
-- One row per prize, per currency: a place pays each currency of its rung separately. The amount is text,
-- as every amount in this plugin is, so no database rounds it.
CREATE TABLE IF NOT EXISTS uxmplots_owed_reward (
    player_id VARCHAR(36) NOT NULL,
    contest   VARCHAR(64) NOT NULL,
    place     INT         NOT NULL,
    currency  VARCHAR(64) NOT NULL,
    amount    VARCHAR(64) NOT NULL,
    owed_at   BIGINT      NOT NULL,
    PRIMARY KEY (player_id, contest, place, currency, owed_at)
);
