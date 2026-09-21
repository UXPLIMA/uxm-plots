-- What visitors have tipped a plot, one row per plot per currency.
--
-- Per currency, and never added together. This plugin has no exchange rate and will never invent
-- one, so a plot tipped a hundred diamonds and one tipped a hundred coins are two facts rather
-- than one number, and the leaderboard is read per currency.
--
-- total is the plain text of a decimal rather than a floating point column. A double cannot hold
-- 0.1, and a total that drifts by a penny every thousand tips is the one defect an operator will
-- never be able to explain to a player.
CREATE TABLE IF NOT EXISTS uxmplots_tip (
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    currency    VARCHAR(32)  NOT NULL,
    total       VARCHAR(40)  NOT NULL,
    PRIMARY KEY (world, x, z, currency)
);
