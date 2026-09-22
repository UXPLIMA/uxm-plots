-- How many extra plots each player has paid for.
--
-- A count rather than a row per slot. Somebody who buys ten is holding a number, not ten things, and a
-- row each would be ten rows saying the same word.
--
-- It is added to whatever their permission node already gives rather than replacing it, so an operator
-- tunes the node and the shop separately. That is requirement ten in one sentence.
--
-- There is no delete. Refunding somebody by deleting what they bought is a shop that took the money
-- and then took the thing; an operator who wants to undo a purchase gives them a node.
CREATE TABLE IF NOT EXISTS uxmplots_slot (
    player_id VARCHAR(36) NOT NULL,
    slots     INT         NOT NULL,
    PRIMARY KEY (player_id)
);
