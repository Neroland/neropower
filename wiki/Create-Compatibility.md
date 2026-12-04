# Create Compatibility

NeroPower ships one optional data file for the [Create](https://github.com/Creators-of-Create/Create) mod: a
block tag that tells Create which NeroPower blocks its contraptions must leave in place. NeroPower has no code
dependency on Create, and the tag does nothing unless Create is installed.

Create is available for Forge 1.20.1, Fabric 1.20.1 and NeoForge 1.21.1, so the tag matters on those Minecraft
versions and loaders.

## Blocks a contraption will not move

- **Fission Reactor:** Fission Core, Fission Casing, Control Rod Assembly, Europium Control Rod Assembly,
  Graphite Moderator, Moderator Tank, Breeder Blanket, Reactor Steam Port, Reactor Control Computer.
- **Steam Turbine:** Turbine Helm, Turbine Shroud, Turbine Spindle, Turbine Stator, Turbine Steam Port.
- **Storage Ring:** SMES Controller, SMES Coil.
- **Beamed power:** Beam Transmitter, Beam Relay, Beam Splitter, Phased Array Emitter, Beam Receiver, Orbital
  Receiver.

A formed multiblock is checked block by block where it stands, and a beam link remembers the position of the
block at its other end. Carrying one of these blocks away on a contraption would break the structure or leave a
link pointing at an empty spot, so Create leaves them where they are.

Battery Banks, Surge Banks, generators and the other machines keep everything they need inside the block, so they
can ride a contraption.

## Recipes

NeroPower has no ores, ingots or plates of its own, so it adds no Create recipes. Its materials come from
NeroTech and Neroland Core, which ship their own Create recipes.

## Changing the tag

The file is `data/create/tags/block/non_movable.json`. A datapack can override it by shipping a file with the
same path and `"replace": true`.
