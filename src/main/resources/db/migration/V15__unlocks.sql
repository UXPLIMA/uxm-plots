-- What each player owns for good.
--
-- Bought once and used anywhere. Not on a plot, not for a month, not until they abandon the plot they
-- bought it for: a player who paid for a disc owns that disc on every plot they will ever hold. That is
-- why this is keyed by the player and never by the plot, which is where every competitor in this
-- market ends up and why their players get charged twice for moving house.
--
-- kind is a namespace, so the floors and the walls join the discs later without a second table and
-- without anybody having to decide whether a floor called "cat" is the disc called "cat".
--
-- Nothing here remembers a price. What something cost is in the catalogue and it is read the day
-- somebody buys: a row holding the price would disagree with the file the first time an operator
-- changed their mind, and there is nothing useful to do with the disagreement.
--
-- There is no delete. An operator who stops offering something takes it out of the catalogue, and the
-- rows stay, so putting it back finds everybody who paid.
CREATE TABLE IF NOT EXISTS uxmplots_unlock (
    player_id VARCHAR(36) NOT NULL,
    kind      VARCHAR(32) NOT NULL,
    entry     VARCHAR(64) NOT NULL,
    bought_at BIGINT      NOT NULL,
    PRIMARY KEY (player_id, kind, entry)
);
