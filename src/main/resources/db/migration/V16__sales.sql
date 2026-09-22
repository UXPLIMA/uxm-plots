-- Which plots are up for sale.
--
-- A sign rather than an escrow. The plot is still the seller's, they still build on it and still hold
-- the keys; this row says what somebody else would pay to take it over.
--
-- seller_id is written beside the plot and it is not redundant. A plot that changed hands while a sign
-- was up would otherwise pay the money to whoever owns it now, which is the buyer. A sign whose seller
-- no longer owns the plot has expired, and that is worked out rather than swept.
--
-- This is the one table in this plugin whose rows are deleted in the ordinary course of things, and it
-- is right: a sign is not part of a plot's history, it is a thing its owner said this week.
CREATE TABLE IF NOT EXISTS uxmplots_sale (
    world     VARCHAR(64) NOT NULL,
    x         INT         NOT NULL,
    z         INT         NOT NULL,
    seller_id VARCHAR(36) NOT NULL,
    currency  VARCHAR(32) NOT NULL,
    amount    VARCHAR(32) NOT NULL,
    listed_at BIGINT      NOT NULL,
    PRIMARY KEY (world, x, z)
);
