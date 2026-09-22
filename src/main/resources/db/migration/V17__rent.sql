-- Which plots are up to rent, and who is renting what.
--
-- Two tables because they are two things. A sign can be up while nobody is renting, and a tenancy runs
-- on whether or not the sign is still up.
--
-- period_seconds is a length rather than an end date, because a sign is an offer and not a booking:
-- two people renting the same plot a month apart each get their own period from the day they paid.
CREATE TABLE IF NOT EXISTS uxmplots_rent (
    world          VARCHAR(64) NOT NULL,
    x              INT         NOT NULL,
    z              INT         NOT NULL,
    owner_id       VARCHAR(36) NOT NULL,
    currency       VARCHAR(32) NOT NULL,
    amount         VARCHAR(32) NOT NULL,
    period_seconds BIGINT      NOT NULL,
    listed_at      BIGINT      NOT NULL,
    PRIMARY KEY (world, x, z)
);

-- Somebody renting a plot for a while.
--
-- Ownership does not move: the plot is the owner's throughout, and what the tenant has is the right to
-- build on it until a moment. That is why a rent running out cannot destroy anything. There is nothing
-- to undo, because nothing was moved.
--
-- There is no "lapsed" column and there never will be. Whether a tenancy runs is until_at against the
-- clock. A stored state is wrong every time the server is down over the moment it should have changed,
-- and a sweep that set it is a sweep somebody eventually asks to also tidy the plot up.
--
-- A tenancy that has run out is kept. It is how a tenant who comes back next month is offered a
-- renewal rather than a fresh start, and how an owner can see who has been building here.
CREATE TABLE IF NOT EXISTS uxmplots_tenancy (
    world     VARCHAR(64) NOT NULL,
    x         INT         NOT NULL,
    z         INT         NOT NULL,
    tenant_id VARCHAR(36) NOT NULL,
    owner_id  VARCHAR(36) NOT NULL,
    from_at   BIGINT      NOT NULL,
    until_at  BIGINT      NOT NULL,
    PRIMARY KEY (world, x, z)
);
