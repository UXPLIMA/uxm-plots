-- Which plots are held as one.
--
-- One row per plot in a group, pointing at the group's root. The root has a row pointing at itself, so
-- the question "is this plot merged" is one lookup with no special case for the root.
--
-- Everything anybody asks about a merged plot is answered by the root: who owns it, who may build, what
-- its flags say, what it sounds like. Half a merged plot with its own flags is not a merged plot, it is
-- two plots with the wall knocked down, and a visitor who can break blocks in one half and not the
-- other is what that looks like from inside the game.
--
-- The root never changes while the group exists. Something has to be the root, the choice is arbitrary,
-- and an arbitrary choice that moves is worse than one that does not: the root's id is what every
-- snapshot, contest record and vote was written against.
CREATE TABLE IF NOT EXISTS uxmplots_merge (
    world      VARCHAR(64) NOT NULL,
    x          INT         NOT NULL,
    z          INT         NOT NULL,
    root_world VARCHAR(64) NOT NULL,
    root_x     INT         NOT NULL,
    root_z     INT         NOT NULL,
    PRIMARY KEY (world, x, z)
);
