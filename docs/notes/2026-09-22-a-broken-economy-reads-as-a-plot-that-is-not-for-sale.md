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

## What to do

A key of its own, in the shape `plot.sale.cannot-be-bought`, saying that the plot is for sale and
the server cannot take the money right now, naming the currency. The buyer then waits rather than
walks away, and the operator hears the sentence that names their own mistake.

It is not fixed here. This note is the record so that the next slice picks it up rather than
finding it again.

## The rule that came out of it

`EveryWordAMessageWritesIsAnsweredTest` guards the other half: a word a message writes and its
sender does not hand over. The half in this note, a sender handing over a word its message does
not write, is **not** guarded, and deliberately: `shop.header` is handed a `kind` its shipped line
ignores so that an operator who wants the shelf named can write `<kind>` into it. An offered word
and a misaimed one look identical from outside, so this half stays a sweep somebody runs and reads
rather than a guard that fails the build.
