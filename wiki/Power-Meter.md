# Power Meter

A Power Meter counts the energy that passes through it. It can stop the line once a daily limit is reached and, with
NeroEconomy installed, sell your power to another player.

![The Power Meter screen](https://raw.githubusercontent.com/Neroland/neropower/main/art/demo/neropower_demo_meter_screen.png)

## Use it

Power goes in at the **back** and comes out at the **front**. Put it anywhere in a line: behind a Grid Feeder, in
front of a neighbour's base, or between a generator and a cable. Up to 50,000 NE/t fit through one meter.

| On the screen | What it does |
| --- | --- |
| Now, today, total | What passes now, what passed this Minecraft day, and everything so far. **Zero** sets the total back |
| Limit | Closes the line for the rest of the day once this much has passed. Each click is the next step, up to 50 million NE |
| Open, closed | Switches the line |

A comparator reads how much of the day's limit is used. Without a limit it reads how busy the line is.

Only the player who placed it, or an operator, can change these.

## Sell power

Needs **NeroEconomy**. Without it the meter only counts.

1. The owner sets a price in credits for every 1,000 NE.
2. Another player opens the meter and clicks **Buy at ...**. Nobody pays before they have accepted the price there.
3. While power flows the buyer pays in small lots, a little ahead. The owner gets the credits at once.

- The price is fixed while somebody is buying, so it can't go up behind the buyer's back.
- Either side can stop the sale at any time. Power already paid for still comes through.
- A buyer who is nearly out of credits gets a warning. Then the line closes until there is money again.
- A server can turn sales off with `powerMeterSales=false`.

## Recipe

4 Iron Ingot, 2 Copper Ingot, Glass Pane, Circuit Board and Redstone Dust make one Power Meter.

## Privacy

The meter remembers who placed it and who is buying, because only they may change or pay for it. Neither is shown to
other players, logged or sent to the app, and no list of payments is kept. See [Privacy](Privacy.md).

## See also

- [Power Grids](Power-Grids.md)
- [Configuration](Configuration.md#power-grids)
