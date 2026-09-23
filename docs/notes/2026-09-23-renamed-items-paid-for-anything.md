# Renamed items paid for anything

Date: 2026-09-23
Found while: writing the first test of the item currency.

## What happened

`ItemCurrency` counted a balance as every stack of its material, and took a payment by asking the inventory
to remove plain items of that material. The inventory removes only stacks that match a plain item, so a
renamed, enchanted or modelled diamond is never handed over. The take did not read what the inventory could
not find, and reported the payment as made.

A player holding diamonds renamed on an anvil showed a balance, paid nothing, and got what they bought: a
plot, a slot, a place in the gallery, a tip, a rent. A probe on the old code took 5 from 10 renamed diamonds,
answered yes, and left all 10 in the pocket.

## The rule

- What a currency counts is exactly what it can take. An item currency counts plain items only.
- A take reads its own result. A part payment is put back and answered as no.

## Resolved

The same day. The balance counts stacks similar to a plain item, and a take that the inventory cannot cover
in full puts back what it took and refuses. `ItemCurrencyTest` holds renamed diamonds and reads a balance of
nothing and a refused take with every diamond still in the pocket.
