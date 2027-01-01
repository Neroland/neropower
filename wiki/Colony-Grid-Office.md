# Colony Grid Office

With **NeroColonies** installed, a colony can build NeroPower's **Grid Office**. It takes the power you bring it from
your [grid](Power-Grids.md) and shares it among the colony's buildings. People like a town with steady power, so it
also lifts the colony's morale.

NeroPower ships it as data only. Without NeroColonies nothing changes, and it needs NeroColonies 1.0.0 or later.

## The three levels

| Level | Colony stage | Size (W x D x H) | Most power a colony cycle | Morale |
| --- | --- | --- | --- | --- |
| Grid Office I | Settled | 7 x 7 x 5 | 50,000 NE | +1 |
| Grid Office II | Growing | 9 x 9 x 5 | 100,000 NE | +2 |
| Grid Office III | Thriving | 11 x 11 x 5 | 200,000 NE | +3 |

The colony starts a level once its whole bill of materials is in storage.

## Connect it

1. Find the **City Connection** in the office's south wall.
2. Bring a cable from a Grid Feeder to it from outside. It fills from the sides and from below.
3. Give that district a priority on the Substation.

The City Connection holds 250,000 NE. Once each colony cycle the colony shares what it holds, up to the amount above,
with its buildings that use energy and its oxygen generators. If your grid cuts the district off, the colony uses up
what the City Connection holds and then goes on without it. Life support never depends on it.

You can also place a City Connection yourself, as a small buffer: power leaves it at the top. Outside a Grid Office
no colony takes from it.

Recipe: 2 Copper Ingot, 3 Cindersteel Plate, 2 Nero Coil, a Machine Frame and a Circuit Board.

## See also

- [Colony Power House](Colony-Power-House.md): a hall of Radioisotope Generators that the colony runs itself
- [Power Grids](Power-Grids.md)
