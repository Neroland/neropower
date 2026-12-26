# Radiation

Radiation is an **optional world system**. Waste and failures can contaminate the chunk they are in;
contamination hurts creatures standing there and fades by itself. It never damages blocks, never
spreads on its own and **stores nothing about players**.

![A waste line: spent fuel racks and shielded casks](https://raw.githubusercontent.com/Neroland/neropower/main/art/gallery/neropower_gallery_07_waste_line.png)

## How it works

### The setting

Radiation is a server setting, `radiationMode`:

| Value | Effect |
| --- | --- |
| `auto` (default) | On in singleplayer and LAN worlds, **off on a dedicated server** until the operator turns it on |
| `on` | Always on |
| `off` | Nothing is contaminated, existing contamination is frozen, and Decontaminant is not used up |

### Where it comes from

Contamination is measured in **pall (pl)**, from 0 to 1,000 per chunk.

| Source | What it adds |
| --- | --- |
| A Fission Reactor that fails | 600 pl to its chunk, a third of that to each of the eight around it |
| A Spent Fuel Rack that fails | 300 pl to its chunk |
| A Dry Cask holding spent rods or residue | 1 pl for every face not covered by shielding, regularly |
| A Hot Spent Fuel Rod dropped on the ground | 4 pl every 5 seconds |
| A Spent Fuel Rod or Fission Residue dropped on the ground | 1 pl every 5 seconds |

Contamination decays over a few hours (`radiationDecayPermillePerMinute`), never spreads to the next
chunk and never harms blocks. Each dimension keeps at most `radiationMaxChunksPerDimension`
contaminated chunks; past that the lowest levels go first.

### What it does

Creatures in a contaminated chunk are affected in the moment:

| Level | Effect |
| --- | --- |
| 200 pl | Weakness |
| 500 pl | Weakness and Hunger |
| 800 pl | Weakness, Hunger and radiation damage |

Each piece of shielding armour you wear takes a quarter off; a full set makes you immune. A piece counts
when it is in the item tag `neropower:radiation_shielding`. A piece that is also in
`neropower:radiation_shielding_lined` counts only while it carries a Nerospace rad lining. The Nerospace
oxygen suit pieces are optional entries in both tags, so a Nerospace suit protects once it is lined.
Modpack makers can add any armour to the first tag.

No dose is added up per player. See [Privacy](Privacy.md).

**Protected ground.** Radiation never changes a block. NeroPower also asks its protection check before
it writes contamination to a chunk (dropped rods, leaking casks, failure bursts) and before it harms any
creature: a chunk whose centre is protected is never contaminated, and nothing standing on protected
ground is harmed. The check knows vanilla spawn protection on a dedicated server and every claims mod that
registers with Neroland Core. On a server with another kind of land claims, keep `radiationMode` off (the
default on a dedicated server) or accept that claimed land is not exempt. Dropped rods and residue add at most 40
to one chunk per pass, however many lie there.

### Carrying radioactive items

Radioactive items irradiate whoever carries them, for as long as they carry them:

| Item | What each one adds |
| --- | --- |
| Hot Spent Fuel Rod | 250 pl (`radiationCarriedHotRod`) |
| Spent Fuel Rod, Fission Residue | 50 pl (`radiationCarriedSpent`) |

What you carry adds up to at most 700 pl (`radiationCarriedMax`) and is added to the contamination of the
chunk you stand in. The table above then decides what happens, so on clean ground rods weaken you and make
you hungry but never hurt you, while carrying them across badly contaminated ground does. Shielding armour
takes its quarter per piece off the total.

A box does not help: rods inside a shulker box or a bundle count too. Put them in a Spent Fuel Rack or a
[Dry Cask](Waste.md) instead. Creative players and players on protected ground are not affected, and
nothing about what you carry is stored.

Modpack makers can add items to the tags `neropower:radioactive/strong` (counts as a hot rod) and
`neropower:radioactive/weak` (counts as a spent rod). A mod with its own item containers or equipment slots
can report what is in them through `za.co.neroland.neropower.api.CarriedRadiation`.

### Shielding Block and Shielding Glass

Put them against a waste store: every face you cover stops leaking. A Dry Cask boxed in on all six sides
gives off nothing, and the glass lets you see in. Shielding does not hold back the burst from a failure.
Both are in `#neropower:radiation_barrier`.

### Measuring and cleaning

- The **Geiger Counter** shows the contamination of your chunk and the eight around it, and how many
  leaking sources are within 16 blocks. It clicks faster the hotter the ground, and it does not show what you carry.
- The **Dosimeter Badge** adds up the radiation it has been in, what you carry included, on the badge itself.
- **Decontaminant**, used on any block, cleans 250 pl from that chunk (`decontaminantStrength`).

See [Tools](Tools.md) for the Geiger Counter and Dosimeter Badge.

With a Neroland map mod installed, contamination is also a map field: where you have held a Geiger
Counter, the map shows each chunk's level as a heat map. See [Maps](Maps.md#contamination-field).

## Recipes

| Result | How |
| --- | --- |
| **Shielding Block** ×8 | Crafting: 4 × Polished Deepslate, 4 × any `#c:plates/cindersteel`, Iron Ingot |
| **Shielding Glass** ×4 | Crafting: 4 × Glass, Shielding Block |
| **Geiger Counter** | Crafting: 5 × any `#c:plates/cindersteel`, Tinted Glass, 2 × Redstone, any `#nerotech:processors/logic` |
| **Dosimeter Badge** | Crafting (shapeless): any `#c:plates/cindersteel`, Paper, Glowstone Dust, String |
| **Dosimeter Badge** | Crafting (shapeless): Dosimeter Badge |
| **4 × Decontaminant** | NeroTech Reaction Vat: 2 × Clay Ball, Bone Meal, 100 mB any `#c:sulfuric_acid` (40 NE/t, 200 ticks) |

## Config keys

See [Configuration](Configuration.md#radiation) for every radiation key (mode, decay, caps, effect
passes, the size of each source and the Decontaminant's strength).
