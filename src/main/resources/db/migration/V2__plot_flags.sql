-- What an owner has said about a switch on their own plot. Only what they changed is here: a flag
-- nobody touched has no row, so an operator who changes a world default reaches every plot that
-- never disagreed with it.
--
-- value is 1 for on and 0 for off. A flag this version does not have is read and dropped rather
-- than thrown over, so a row written by a newer release cannot stop an older one from starting.
CREATE TABLE IF NOT EXISTS uxmplots_flag (
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    flag        VARCHAR(32)  NOT NULL,
    value       INT          NOT NULL,
    PRIMARY KEY (world, x, z, flag)
);
