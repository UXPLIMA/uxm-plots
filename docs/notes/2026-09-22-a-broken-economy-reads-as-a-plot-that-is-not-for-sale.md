# A broken economy reads as a plot that is not for sale

Date: 2026-09-22
Found while: sweeping the message catalogue for words nothing hands over.

## What happened

`PlotSales` sends `plot.sale.not-for-sale` when the sale's currency cannot be found or is not
ready. That line reads:

    This plot is not for sale.

The plot **is** for sale. The sign is up, the price is on it, and the owner is waiting. What is
wrong is the server: the economy plugin is absent, still starting, or configured with a currency
the sale names and the server does not have.

So the buyer is told a fact that is false, and the one person who could fix it is told nothing.
The console does carry a warning, which is why this was survivable, but a buyer does not read the
console and an operator does not read it either until somebody complains about the right thing.
The complaint they get is "this plot will not sell", which points at the sign.

## How it was found

Not by reading `PlotSales`. The send site passes `Text.placeholder("currency", ...)` and the line
it sends writes no word at all, so a sweep for callers handing over a word their message never
writes listed it beside three deliberate ones. The placeholder is the fingerprint: somebody wrote
the call meaning to name the currency, and the line they aimed it at was the wrong line.

## What we changed

Fixed the same day, in the slice after the one that found it. Four keys, because reading the file
to fix the one showed three more wearing the same sentence:

- `plot.sale.not-ready`, naming the currency, for the branch above.
- `plot.sale.seller-away`, naming the currency, for a seller who is offline and money that cannot
  reach them. **That branch wrote nothing to the console either**, so a server whose economy pays
  only online players refused every purchase of every plot whose seller had logged off, silently.
- `plot.sale.seller-unpaid`, for a sale undone because the seller could not be paid, saying that
  the buyer's money is back.
- `plot.sale.stuck`, for the same thing when the money did not come back, which is the one an
  operator has to hear about.

The tip path in this same plugin already answered the first two separately: `plot.tip.not-ready`
and `plot.tip.owner-away` both exist and both name the currency. So nobody had failed to think of
it. One path got it right and the other collapsed four answers into one sentence, and no test read
the two paths together.

## The rule that came out of it

`EveryRefusalOfASaleIsItsOwnSentenceTest`: no two refusals of a purchase share a key, and the
plot's own sentence is said once in the whole of it. **Counted across `buy` and `handOver`
together**, which is the part worth copying. The guard's own first draft read `buy` alone and the
fourth refusal survived it: alone on its page in the other method, it looked like the only use of
the key. A purchase is one thing happening and a guard that reads one method at a time cannot see
a second sentence.

## The half that stays a sweep

`EveryWordAMessageWritesIsAnsweredTest` guards the other half: a word a message writes and its
sender does not hand over. The half in this note, a sender handing over a word its message does
not write, is **not** guarded, and deliberately: `shop.header` is handed a `kind` its shipped line
ignores so that an operator who wants the shelf named can write `<kind>` into it. An offered word
and a misaimed one look identical from outside, so this half stays a sweep somebody runs and reads
rather than a guard that fails the build.
