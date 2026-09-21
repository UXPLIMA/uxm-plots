-- Who is listening to whom.
--
-- One way round and never both: following somebody does not ask their permission, the same way a
-- gallery has no say in who walks past it. A follow that had to be accepted would be a friend list
-- with a different name.
--
-- muted is 1 when the follower has asked for quiet without letting go. It is on the follow rather
-- than on the follower, so somebody who follows nine builders and is tired of one mutes that one: a
-- mute that covered all nine would make them unfollow instead, which loses what they wanted.
CREATE TABLE IF NOT EXISTS uxmplots_follow (
    follower_id VARCHAR(36) NOT NULL,
    builder_id  VARCHAR(36) NOT NULL,
    since       BIGINT      NOT NULL,
    muted       INT         NOT NULL,
    PRIMARY KEY (follower_id, builder_id)
);
