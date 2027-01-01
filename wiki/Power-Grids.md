# Power Grids

A power grid hands the energy of your plant to up to eight **districts**, each with a name and a priority. When
power runs short the least important district goes dark first, and the lights come back in the right order.
Everything here is optional: a machine that is not joined to a Substation never notices a grid.

![A Substation with its feeders, a Grid Board and a Power Meter](https://raw.githubusercontent.com/Neroland/neropower/main/art/demo/neropower_demo_grid.png)

## Quick start

1. Craft one **Substation** and eleven **Substation Transformers** and build the box below.
2. Bring power to any of its sides, with a cable, a beam receiver or a generator that touches it.
3. Put stores against it as the reserve. For a [Battery Bank](Battery-Banks.md), let its **Battery Bank Controller**
   touch the box. A [Momentum Wheel or Storage Ring](Storage.md) works too.
4. Put a **Grid Feeder** on any outer side, its back to the Substation. A cable or a machine goes on its front.
   Everything behind that feeder is one district.
5. Open the Substation and give each district a priority.

NeroPower has no cables of its own. NeroLogistics' Energy Cable wires a district: set the cable side at the feeder
so that it takes energy in.

## The Substation

The box is **3 wide, 2 high and 2 deep**. The Substation itself is at the front, in the middle of the bottom row.
The other eleven blocks are Substation Transformers. It finds the box by itself as soon as the last block is in
place.

![The Substation screen with its districts, reserve and priorities](https://raw.githubusercontent.com/Neroland/neropower/main/art/demo/neropower_demo_substation_screen.png)

| On the screen | What it tells you |
| --- | --- |
| Stage | Normal, reserve low, saving power or blackout |
| Reserve | What the Substation and every store touching it hold, and how long that lasts at this rate |
| In, out | What comes in and what the districts ask for, in NE/t |
| District rows | Name, what it asks for, a switch, and a priority button (1 essential, 2 normal, 3 spare) |
| Reset | Resets every tripped [Circuit Breaker](Beam-Grids.md) of this grid |

Only the player who placed it, or an operator, can change anything. A comparator reads 0 while all is well, then
5, 10 and 15 for the three stages of a shortage.

## Districts and priorities

A feeder gives its district up to 20,000 NE/t. Pick a district name on the feeder's screen, or use a named Name Tag
on it.

![The Grid Feeder screen](https://raw.githubusercontent.com/Neroland/neropower/main/art/demo/neropower_demo_feeder_screen.png)

| Priority | Goes dark | Comes back |
| --- | --- | --- |
| **1 Essential** | Last | First |
| **2 Normal** | After the spare districts | Second |
| **3 Spare** | First | Last |

## When power runs short

The grid looks at how long its reserve lasts, once a second.

| Stage | When | What happens |
| --- | --- | --- |
| **Reserve low** | Less than 5 minutes left | The owner gets a message, lights turn amber, a [Backup Starter](Grid-Machines.md#backup-starter) lets its generators run |
| **Saving power** | Less than 2 minutes left | Spare districts go off, then the normal ones |
| **Blackout** | Nothing left | The essential districts go dark too |
| **Recovering** | Enough power again | Districts come back one by one, essential ones first |

Nothing explodes, breaks or loses items. Machines in a dark district stop and carry on later. A colony's life
support never depends on a grid.

A server can turn this off with `gridBlackouts=false`: a grid that runs short then warns and slows down, and never
switches a district off.

## Joining two grids

Put a [beam receiver](Beamed-Power.md) against the second Substation and feed its transmitter from a Grid Feeder of
the first. The second grid is then a district of the first, with its own priority.

## Recipes

| Item | Made from |
| --- | --- |
| Substation | 4 Cindersteel Plate, 2 Circuit Board, Power Monitor, Machine Frame, Basic Battery Cell |
| 4 Substation Transformers | 4 Cindersteel Plate, 2 Nero Coil, 2 Copper Ingot, Block of Iron |
| 2 Grid Feeders | 4 Iron Ingot, 2 Copper Ingot, 2 Circuit Board, [Circuit Breaker](Beam-Grids.md) |

The exact grids are in the recipe book.

## Questions

**The Substation says it is not complete.** Look for a gap in the box, and check that the Substation is in the
bottom row, at the front, in the middle.

**My Battery Bank does not count as reserve.** Its Battery Bank Controller has to touch the box.

**A district gets nothing.** Look at its row: it may be switched off, or cut to save power. Then check that a cable
takes energy in at the feeder's front.

**Does it work while I am away?** Yes, while its chunks are loaded. A grid never loads a chunk by itself.

## See also

- [Power Meter](Power-Meter.md): count power, limit it, sell it
- [Grid Machines](Grid-Machines.md): the Grid Board, Backup Starter, Field Booster and street lights
- [Colony Grid Office](Colony-Grid-Office.md): power for a colony from your grid
- [Configuration](Configuration.md#power-grids)
