-- What a plot feels like to stand in.
--
-- Four names out of the operator's catalogue, and every one of them optional. Names rather than
-- values: the plugin ships no disc, no particle and no hour, and a row that held a sound name or a
-- tick count would be a row that outlived the catalogue entry it came from with nothing to check it
-- against.
--
-- Nothing here is a fact about the world. All four are sent to the players standing in the plot, and
-- the world's own time, weather and sound go on exactly as they were.
--
-- A row whose name is no longer in the catalogue is not an error. The operator took the entry off the
-- list, and the plot quietly stops playing it.
CREATE TABLE IF NOT EXISTS uxmplots_personality (
    world    VARCHAR(64) NOT NULL,
    x        INT         NOT NULL,
    z        INT         NOT NULL,
    music    VARCHAR(64),
    ambience VARCHAR(64),
    time_of  VARCHAR(64),
    weather  VARCHAR(64),
    PRIMARY KEY (world, x, z)
);
