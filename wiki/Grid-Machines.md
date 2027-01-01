# Grid Machines

Four machines that work with a [power grid](Power-Grids.md). Each is linked with Neroland Core's **Configurator**:
use it on the grid, then on the machine, or the other way round. Machine and grid may be 128 blocks apart.

| Machine | Link it to | What it does |
| --- | --- | --- |
| [Grid Board](#grid-board) | The Substation or a Grid Feeder | Shows the whole grid on a wall |
| [Backup Starter](#backup-starter) | The Substation or a Grid Feeder | Keeps generators waiting for a shortage |
| [Field Booster](#field-booster) | A Grid Feeder | Makes machines work twice as fast |
| [Street Main](#street-lights) | A Grid Feeder | Lights the streets |

## Grid Board

A wall display with the same figures as the Substation's screen: stage, reserve, what comes in, what is asked for and
every district. A comparator reads the same signal as at the Substation.

Recipe: 3 Iron Ingot, 3 Glass Pane, 2 Redstone Dust and a Circuit Board make two.

## Backup Starter

Holds generators still while the grid is fine, lets them run from the first warning, and stops them again once the
reserve is back.

1. Put it within 8 blocks of the generators and link it. It takes the generators you may use.
2. Added one later? Click **Find generators**.
3. Choose at which reserve they stop. 80% is the usual value.

It works with the generators of NeroTech and NeroPower, turbines and reactors included (block tag
`neropower:backup_generators`). If you unlink or break it, its generators simply run. A comparator reads 15 while they
run for the grid.

Recipe: 4 Iron Ingot, 2 Redstone Dust, Lever, Circuit Board and a capacitor.

## Field Booster

NeroTech machines around it work **2 times as fast for 4 times the energy**.

![The Field Booster screen](https://raw.githubusercontent.com/Neroland/neropower/main/art/demo/neropower_demo_booster_screen.png)

- It takes up to 64 machines within 8 blocks that you may use. Click **Find machines** after adding one.
- It takes 200 NE/t from its district for itself. Without that, the machines go back to normal speed.
- A machine that is not working uses no more energy than before.
- Two boosters on one machine do not add up.

A boosted workshop is a hungry district. Give it a low priority, so it goes dark before your home does.

Recipe: 4 Cindersteel Plate, 2 Nero Coil, a logic processor, a Machine Frame and a capacitor.

## Street lights

A **Street Main** lights every **Street Lamp** within 48 blocks from one district. Each lit lamp uses 2 NE/t.

![A street lit by a Street Main](https://raw.githubusercontent.com/Neroland/neropower/main/art/demo/neropower_demo_grid_street.png)

Stack lamps to make a taller post: the lantern is always on the topmost one. When the grid runs short the lamps dim,
and in a blackout they go out, so you can see a shortage from the street.

![The Street Main screen](https://raw.githubusercontent.com/Neroland/neropower/main/art/demo/neropower_demo_street_screen.png)

Recipes: 4 Iron Ingot, 2 Copper Ingot, 2 Glowstone Dust and a Circuit Board make a Street Main. 4 Iron Ingot and a
Glowstone Dust make four Street Lamps.

## See also

- [Power Grids](Power-Grids.md)
- [Configuration](Configuration.md#power-grids)
