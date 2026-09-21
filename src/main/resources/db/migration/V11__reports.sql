-- What players have said is wrong with a build.
--
-- Named by the plot, who filed it and when, which is how a member of staff refers to one. A generated
-- number would be a second thing to store and a second thing to show them.
--
-- The same person may have only one open report about one plot at a time, which the plugin keeps: the
-- key here allows a second row once the first is decided, because a build cleaned in March can be
-- wrong again in June and a plugin that refused the second report would stop working after a month.
--
-- decided_by and decided_at are null while a report is open and both filled once it is decided. Never
-- one of the two: a decided report has to say who decided it.
CREATE TABLE IF NOT EXISTS uxmplots_report (
    world       VARCHAR(64)  NOT NULL,
    x           INT          NOT NULL,
    z           INT          NOT NULL,
    reporter_id VARCHAR(36)  NOT NULL,
    filed_at    BIGINT       NOT NULL,
    reason      VARCHAR(256) NOT NULL,
    state       VARCHAR(16)  NOT NULL,
    decided_by  VARCHAR(36)  NULL,
    decided_at  BIGINT       NULL,
    PRIMARY KEY (world, x, z, reporter_id, filed_at)
);
