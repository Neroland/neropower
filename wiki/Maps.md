# Maps

With a Neroland map mod (NeroMaps) installed, NeroPower adds layers, lines, a heat-map field and
located alerts to the map. NeroPower draws nothing itself: it answers Neroland Core's map API, and the
map mod decides how to show the answer. Without a map mod none of this does anything.

## How it works

### Layers

| Layer | What it shows | Who sees it |
| --- | --- | --- |
| **Power** | Your own fission reactors, [Stellarators](Stellarator.md), [Substations](Power-Grids.md) and beam endpoints, loaded and within 128 blocks of you | Only the recorded owner |
| **Scorch zones** | Live scorched ground left by a failed reactor | Anyone within 128 blocks (a hazard with no owner) |

Other players' machines and machines with no recorded owner are never on the map.

### Beam links

Since 0.9.0 the **Power** layer also draws your beam links as lines, from a
[Beam Transmitter or Beam Relay](Beamed-Power.md) to its target, pointing the way the energy goes. A
line is drawn only for the player who made the link (the link owner) and only when both ends are in the
same dimension; an orbital link is not drawn. Beam Splitters and Phased Array Emitters record no owner,
so their links are not drawn.

| Line | When |
| --- | --- |
| **Flowing** | The beam moved energy on its last pass |
| **Idle** | Linked, but nothing to send, or the target's chunk is not loaded |
| **Stalled** | The beam is blocked, out of range, refused, loops, or the target is full or gone |

Hover a line for the transmitter's status, the same words its screen shows.

### Contamination field

When [radiation](Radiation.md) can run on the server, NeroPower offers a **Contamination** field in pall
(pl), 0 to 1,000, on the radiation colour ramp. Each chunk is one cell; clean chunks read 0. It is
world data: every player gets the same values.

It is a **measured-only** field: the map shows it only where you have taken a reading. Hold a
[Geiger Counter](Tools.md#geiger-counter) and, once a second, the map learns that you measured your
chunk and the eight around it (the same area the counter reads). NeroMaps' own Survey Kit also
measures it.

The field is offered when `radiationMode` lets radiation run (on, or auto in single-player and LAN).
It is decided when the game starts, so a server that changes `radiationMode` offers or drops the field
after a restart. While radiation is off the field has no values.

### Located alerts

When a machine you own (by NeroTech's per-player attribution) becomes *Unstable* or *Fails*, you get a
located alert on the map at the machine: a warning while unstable, critical once it fails. It goes to
the same player who gets the NeroLink inbox alert (see [Failure Stages](Failure-Stages.md)), and to
nobody else. It is cleared when the machine falls back below *Unstable*, and lasts at most ten minutes
on the map.

### Marker cards

NeroPower's markers have no cards. The link module's plant sections list your nearby machines by
short-lived handle and never by place, so a card cannot point at one machine. Use the NeroLink app's
plant pages instead (see [Link Module](Link-Module.md)).

## Privacy

NeroPower stores nothing for the map. Owners are compared, never shown; no id, label or detail carries
a player's name or UUID. A reading tells only the map mod, and only about the player holding the
counter. See [Privacy](Privacy.md).

## Recipes

There is nothing to craft: the map features come with the mod.
