# Stellarator

The Stellarator is a fusion ring for a whole city: a twisted tube of plasma between superconducting coils. It comes in
three widths and makes up to **32,000 NE/t**. It needs cold coils, a big store of energy to start, and a steady supply
of fuel. It can go out, but it can never explode.

![A Stellarator with its plasma burning](https://raw.githubusercontent.com/Neroland/neropower/main/art/gallery/neropower_gallery_13_stellarator.png)

## Three widths

| Width | Full output | Energy to start | Stellarator Vessels | Stellarator Coils |
| --- | --- | --- | --- | --- |
| **11 blocks** | 8,000 NE/t | 5 million NE | 31 | 54 |
| **15 blocks** | 16,000 NE/t | 12 million NE | 47 | 78 |
| **19 blocks** | 32,000 NE/t | 30 million NE | 63 | 110 |

Every ring also needs one **Stellarator Core** and is three blocks high. A server can change these numbers, see
[Configuration](Configuration.md#stellarator).

## Build it

1. Place the **Stellarator Core** one block above the ground. The ring grows behind it, so leave room there.
2. Open it and choose the width. You can change the width only while the ring is switched off.
3. Coloured marks show where every part goes. Put **Stellarator Vessels** and **Stellarator Coils** on the marks in
   their colour. The coils wind around the tube, above it, beside it and below it.
4. The screen counts the parts that are still missing. Once the last one is in place, the ring is complete.

A complete ring turns into one machine: an eight-sided steel hull with windows, inside square yellow coil frames with
bright blue light strips. The plasma glows purple and pink behind the windows while it burns. Break a part and you see the single blocks again, so it is easy to find the gap.

## Start it

| Step | What the ring needs | Screen says |
| --- | --- | --- |
| 1 | **Cryo Coolant** in the Core, then press **Start** | Cooling the coils |
| 2 | The start energy, from a cable, a [Battery Bank](Battery-Banks.md) or a [Storage Ring](Storage.md). It takes at least three minutes | Charging the coils |
| 3 | **Deuterium** and **Helium-3** | Ready, waiting for fuel |
| 4 | Nothing more: the plasma lights by itself | Plasma burning |

Cryo Coolant, Deuterium and Helium-3 all come from NeroTech and go into the Stellarator Core.

![The Stellarator screen](https://raw.githubusercontent.com/Neroland/neropower/main/art/gallery/neropower_gallery_15_stellarator_screen.png)

## Keep it burning

The output starts at a quarter and climbs to full in **ten minutes**. It climbs only while the coils are cold, fuel
flows and all the power finds a place to go, so connect a [power grid](Power-Grids.md) or large stores.

| Width | Cryo Coolant | Deuterium | Helium-3 |
| --- | --- | --- | --- |
| **11 blocks** | 1 mB a tick | 40 mB a second | 20 mB a second |
| **15 blocks** | 2 mB a tick | 80 mB a second | 40 mB a second |
| **19 blocks** | 3 mB a tick | 120 mB a second | 60 mB a second |

A ring that makes less than it could also burns less fuel, but never less than a quarter.

![The plasma at night](https://raw.githubusercontent.com/Neroland/neropower/main/art/gallery/neropower_gallery_14_stellarator_at_night.png)

## When something runs out

| What happens | What the ring does |
| --- | --- |
| Cryo Coolant stops | The coils warm up and the output falls. If they get too warm, the plasma goes out |
| Fuel stops | The coils lose their charge and the output falls. After a while the plasma goes out |
| You press **Stop** | The plasma goes out. The coils keep their charge until they get too warm |
| Somebody breaks a part | The plasma collapses. Put the part back and start again |

After a plasma collapse the coils have to cool down and charge again. No block is damaged, nobody is hurt and there is
no radiation.

## See also

- [Power Grids](Power-Grids.md): hand the power to your districts
- [Storage](Storage.md): where to keep the start energy
- [Quest Chapter](Quest-Chapter.md): three quests lead from the first coil to full output
