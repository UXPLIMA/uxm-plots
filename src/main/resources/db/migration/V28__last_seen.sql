-- When each player was last on any server of the network.
--
-- A plot expires on how long its owner has been away, and a server knows only when a player was last on that
-- server. On a network one server read a player who played every day on another as away since the start of time:
-- it told them their plots had been marked, and a server releasing on its own would have taken them. Every server
-- writes here on a join and a quit, and a plot's owner has been away since the latest of this and the server's own.
CREATE TABLE IF NOT EXISTS uxmplots_last_seen (
    player_id   VARCHAR(36)  NOT NULL,
    seen_at     BIGINT       NOT NULL,
    PRIMARY KEY (player_id)
);
