# Failure Stages

Every NeroPower reactor owns a **staged failure ladder** driven by its heat. Nothing ever fails
silently: a reactor climbs one rung at a time, each rung is announced with a sound, particles, an
alarm state on the block and (for owned machines) a NeroLink alert, and there is always time to act
before the top. The [Fission Reactor](Fission-Reactor.md) is the main machine on the ladder; since
0.4.0 the steam turbine, the Storage Ring, the Spent Fuel Rack and the Circuit Breaker use it too (see
[Other machines on the ladder](#other-machines-on-the-ladder)).

## How it works

### The four stages

| Stage | Entered at (heat, % of capacity) | Effect |
| --- | --- | --- |
| **Stable** | — | Normal operation |
| **Warning** | 60 % | Alarm state on the block, a bell and smoke; full output |
| **Unstable** | 80 % | Output scaled to **60 %**, heavy smoke, a *warning* alert to the owner |
| **Failure** | 100 % | The failure action runs — the reactor is destroyed; a *critical* alert to the owner |

The thresholds are server config; the defaults are above.

### Rules of the ladder

- **One rung per tick, never skipped.** However fast heat spikes, a reactor passes through every
  stage in order, so each escalation is visible.
- **Minimum dwell.** A reactor stays at least **5 seconds** (100 ticks) in a stage before it may
  climb to the next one.
- **Hysteresis.** A stage is only left downwards once heat has dropped **5 points** below the
  threshold that entered it, so a reactor hovering on a line does not flap between stages.
- **Cooling is immediate.** No dwell applies on the way down — cool it and it recovers rung by
  rung, with a soft chime when it reaches *Stable* again.
- **Saved stages.** A machine's stage is saved with the world. A machine saved at *Failure* loads one
  step back, at *Unstable*, so a world never runs a failure action on its first tick after loading.

### What happens at Failure

The machine's failure action runs once and the reactor block is gone. For the Fission Reactor
that is an **explosion** centred on the shell's interior with a radius of `shell size + 2`, plus an
optional **scorch zone**. The blast is always clamped to the server's `failureRadiusCap`.

Whether the blast **breaks blocks** follows `terrainDamageMode`:

- `auto` (default): terrain damage is **off on a dedicated server** and **on** in singleplayer and
  LAN worlds.
- `off`: the blast still damages and knocks back entities and the reactor is still lost, but no
  block is broken.
- `on`: always breaks blocks.

Even with terrain damage on, the blast respects protection: if any block it could reach is inside
spawn protection or is unbreakable (bedrock and the like), the radius shrinks to the reactor's own
footprint, and if even that is protected the explosion breaks nothing. A reactor built against
spawn cannot be used to crater it.

### Survival-friendly mode

Set `overloadEnabled=false` and the ladder is **pinned at Unstable**: a neglected reactor throttles
to 60 % and alarms forever, but never runs its failure action. A reactor that was already at
*Failure* when the setting changes drops back to *Unstable* at once.

### Other machines on the ladder

| Machine | What drives it | What the top does |
| --- | --- | --- |
| Steam turbine | Overspeed: rotor speed above rated, up to `turbineTripRpm` (2,100) | `turbineFailureAction`: `trip` (default; inlets close, the rotor coasts), `shed_blades` or `blast` |
| Storage Ring | Warming while starved of cryo coolant | A **quench**: `smesQuenchMode=drain` (default) loses half the charge and goes offline; `blast` explodes |
| Spent Fuel Rack | Decay heat of the hot rods it holds | Cooling stops; with [radiation](Radiation.md) on, its chunk is contaminated |
| Circuit Breaker | Load against its limit (warns above 60 %) | It **trips** open; nothing is damaged. Reset from its screen, its front or redstone |

All of them telegraph each rung in the world and in their screens, follow the same dwell and
hysteresis rules, and follow `overloadEnabled`, `failureRadiusCap` and `terrainDamageMode` for any
blast.

### Alerts and the ecosystem bus

Every transition is published on NeroTech's machine-failure event channel, so NeroEvents, NeroLink
and other mods can react (interlocks, sirens, dashboards). If the machine has a recorded owner (only
when the server turned on NeroTech's per-player attribution), that player gets a NeroLink inbox alert
on entering *Unstable* and *Failure*. The alert names the machine type and stage only, never a place.
With a Neroland map mod installed, the same player also gets a located alert on the map at the
machine, cleared once it falls back below *Unstable* (see [Maps](Maps.md#located-alerts)).

NeroLink failure notices go to online players in that dimension within 8 chunks of the machine, and an
owned machine's to its owner only — never to everyone, and never pushed. Only the recorded owner can
get a push. Event bodies name the machine type and stage, never a place or a player. The NeroLink app
lets the owner acknowledge an alarm, [SCRAM](Fission-Reactor.md#scram) a reactor or trip a turbine
remotely; an unowned machine is used in person. See [Link Module](Link-Module.md).

## Recipes

The failure ladder is not an item — it is built into every reactor. There is nothing to craft.

## Config keys

| Key | Default | Range | What it does |
| --- | --- | --- | --- |
| `overloadEnabled` | true | — | false pins the ladder at Unstable (no failure action ever) |
| `terrainDamageMode` | auto | on / off / auto | Whether a failure blast breaks blocks (auto = off on a dedicated server) |
| `failureRadiusCap` | 8 | 1–16 | Hard cap on any failure blast radius |
| `failureWarningPermille` | 600 | 1–1000 | Heat (permille of capacity) that enters Warning |
| `failureUnstablePermille` | 800 | 1–1000 | Heat that enters Unstable (must exceed the warning line) |
| `failureFailurePermille` | 1000 | 1–1000 | Heat that enters Failure (must exceed the unstable line) |
| `failureHysteresisPermille` | 50 | 0–1000 | How far below a threshold heat must fall to leave the stage |
| `failureMinDwellTicks` | 100 | 0–72000 | Minimum ticks in a stage before climbing |
| `unstablePenaltyPermille` | 600 | 0–1000 | Output multiplier while Unstable |
