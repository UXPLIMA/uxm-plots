-- Which server runs which plot world, and who is on their way to a plot on another one.
--
-- A plot world lives on exactly one server. This table is how the others find out, and it is written
-- again on a timer rather than once at boot: a server that goes away stops writing, its rows age out,
-- and nothing has to notice it left. A "server left" message would be a message a crashed server never
-- gets to send.
CREATE TABLE IF NOT EXISTS uxmplots_server_world (
    world   VARCHAR(64) NOT NULL,
    server  VARCHAR(64) NOT NULL,
    seen_at BIGINT      NOT NULL,
    PRIMARY KEY (world)
);

-- Somebody who has been sent to another server and should be put on a plot when they arrive.
--
-- Written before the transfer, never after. A row written afterwards is a row for a transfer that may
-- already have happened, and the player lands with nothing waiting for them.
--
-- made_at is what stops it being a promise with no end. A transfer that fails, or a player who closes
-- the game on the way, leaves a row, and a row with no age would teleport them to somebody else's plot
-- next week when they happened to log in. The destination reads it, checks it is fresh, and deletes it
-- whether or not it used it.
CREATE TABLE IF NOT EXISTS uxmplots_travel (
    player_id VARCHAR(36) NOT NULL,
    world     VARCHAR(64) NOT NULL,
    x         INT         NOT NULL,
    z         INT         NOT NULL,
    made_at   BIGINT      NOT NULL,
    PRIMARY KEY (player_id)
);
