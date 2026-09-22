# A team cannot be joined on a fresh plot contest

Date: 2026-09-22
Found while: claiming requirement 49, the two entry modes.

## What happens

`/contest join` refuses on every contest that hands out its own ground, and the sentence
it refuses with says the plot is not claimed by anybody.

The chain is short and every link is deliberate.

A handed out plot is nobody's. `HandOutAPlot.firstFree` picks a plot only when
`plots.find(plot).isEmpty()`, and nothing claims it afterwards: `ContestGround` is the one
answer to "may this person build on unclaimed ground", and it answers yes only for somebody
who is already on the entry standing on it.

`EnterContest.join` asks whether the joiner can build on the plot, and it asks the plot:

    Optional<Plot> held = plots.find(plot);
    if (held.isEmpty()) {
        return new Outcome.NotClaimed(plot);
    }

On an own plot contest that question is the owner's consent, expressed as a trust grade.
On a fresh plot contest there is no owner to consent and the question is circular: you may
join if you may build, and you may build if you have joined.

So requirement 50 holds in one of the two entry modes. A team on a fresh plot contest can
never have more than the one person who entered it.

## Why it is not fixed here

Opening `join` on unclaimed contest ground would let anybody join any team. That is not a
tidiness problem: every member of a team is paid what the place pays, so a stranger who
waits for a good build and joins its team is paid for it. The gate that exists on an own
plot contest is the thing that stops that, and the fresh plot mode has nothing in its place.

Every answer needs a decision the brief does not make:

- the entrant invites, which is a new verb and a store of invitations
- the team is named at entry and nobody joins afterwards, which is the smallest change and
  makes `join` an own plot verb on purpose
- anybody may join, which is the hole above

The brief says a team may enter and says nothing about which mode, so this is a gap in the
brief before it is a gap in the code. It is the owner's to settle.

## What the tests say meanwhile

Requirement 49 is held across the two tests that are the two modes: `EnterContestTest` for a
plot the player already owns, and `HandOutAPlotTest` for a plot the contest hands out. Each
holds that the other's ground is refused.

`EnterContestTest.refusesAJoinOnHandedOutGround` holds the refusal above exactly as it is and
names this note. It is not there because the refusal is right. It is there so that the day
somebody settles the question, a test fails and says so, rather than the behaviour quietly
changing under a rule nobody wrote down.

## Resolved

Settled the same day by the first of the three answers: the entrant invites. The loop the owner
set runs on "decide it yourself", and of the three this is the only one that keeps requirement 50
true in both modes without opening the hole. Naming the team at entry would have made teams on
handed out ground a list typed once and never grown, and anybody may join is the hole itself.

`/contest invite <contest> <player>` is typed by anybody already on the entry. It is refused on an
own plot contest, where the plot's trust already answers and a second answer could only disagree
with the owner. The player asked types `/contest join <contest>` from anywhere and is taken to the
plot once they are in.

An invitation is held in memory, one per player per contest, and the latest one wins. It is spent
by the join it opens. It lapses when entries close and when whoever sent it leaves the entry, and
both are asked at the join rather than remembered, so there is nothing to sweep. A restart forgets
them, which costs somebody typing the invite again.

`EnterContestTest.refusesAJoinOnHandedOutGround` failed as this note said it would, and it now
holds the new refusal: nobody asked, nobody joins. The `inviting` block beside it holds the rest.
