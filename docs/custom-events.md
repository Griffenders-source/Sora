# Custom events

A custom event is one JSON file in `config/sora/events/custom/`. The file name is the event id:
`frog_rain.json` is the event `frog_rain`, started with `/sora event start frog_rain`. An id
already used by a built-in event is ignored, with a warning in the log.

A custom event can do any mix of these:

- give effects to players,
- send waves of mobs around players,
- drop items from the sky,
- draw particles around players,
- twist the world: rename, resize or slow mobs, change players' size or gravity, swap mob
  sounds, remove fall damage.

New files are read at the next `/sora reload`.

## Shipped events

Sora writes a few custom events into the folder. The ones for other mods are only written when
that mod is installed.

| Id | Needs | What happens |
|---|---|---|
| `aether_skyfall` | Aether | Zephyrs and cockatrices, slow falling, Aether items falling |
| `rogue_mages` | Iron's Spells 'n Spellbooks | Pyromancers, cryomancers and necromancers, arcane essence falling |
| `grottol_rush` | Mowzie's Mobs | Grottols around players |
| `harvest_festival` | Farmer's Delight | Comfort and nourishment, food falling |
| `deepling_tide` | L_Ender's Cataclysm | Deeplings at night, 2 players needed |
| `upside_down` | | Every mob is flipped over |
| `rainbow_flock` | | Rainbow sheep come around players |
| `cacophony` | | Mobs make the sounds of other mobs |
| `flying_animals` | | Mobs float up, everyone falls slowly and jumps high, no fall damage |
| `size_chaos` | | Every mob gets a random size |
| `too_much_coffee` | | Players and mobs move much faster |
| `shrunk_players` | | Players are small |

The odd ones have a weight of 4, the mod ones 6. To turn one off, set `enabled` to false. A
deleted shipped file comes back at the next start.

To start, copy a shipped file, rename it and change it.

## Options

A custom event has the [options every event has](events.md#options-every-event-has)
(`enabled`, `weight`, `duration_minutes`, `min_players`, `start_commands`...), plus these:

| Option | Default | What it does |
|---|---|---|
| `name` | `{}` | Name in each language. Empty: the id |
| `intro` | `{}` | Text of the announcement |
| `end` | `{}` | Text shown when it ends. Empty: nothing |
| `color` | `"purple"` | Boss bar colour: `pink`, `blue`, `red`, `green`, `yellow`, `purple` or `white` |
| `night_only` | `false` | Starts only at dusk and ends at dawn |
| `outside_only` | `true` | Waves, drops and particles only reach players under the open sky |
| `player_effects` | `[]` | [Effects](README.md#shared-formats) kept on every player online |
| `waves` | `[]` | Mobs that keep coming, see below |
| `drop_every_seconds` | `10` | Time between two drops |
| `drops` | `[]` | [Drops](README.md#shared-formats). At most one item falls near each player each time |
| `particles` | `[]` | Particle layers drawn around each player, see below |
| `twists` | see below | The odd part |

`player_effects` reach every player online, inside or not. They are renewed every 15 seconds.

Custom events give no reward of their own and `reward_commands` is not used. To reward
players, use `end_commands`, for example `give @a minecraft:diamond 1`.

## Waves

Each wave is a group of mobs that spawns around each player, again and again.

| Option | Default | What it does |
|---|---|---|
| `mobs` | `[]` | Mob ids. One is picked at random for each spawn |
| `every_seconds` | `60` | Time between two spawns |
| `per_player` | `1` | Mobs spawned around each player each time |
| `min_distance` | `10` | Closest distance from the player, at least 2 |
| `max_distance` | `24` | Farthest distance |
| `height` | `0` | Blocks above the ground, for flying mobs |
| `max_alive` | `10` | No more mobs of this wave alive at once, for the whole server |
| `effects` | `[]` | Effects kept on the mobs |
| `equipment` | `{}` | Slot to item: `mainhand`, `offhand`, `head`, `chest`, `legs`, `feet`. Never dropped |
| `remove_after` | `true` | False lets the mobs stay once the event is over |

Mobs only spawn on dry ground. Mobs from a mod that is not installed are skipped.

## Drops

Every `drop_every_seconds`, for each player, Sora rolls once against the list. The chances add
up: with `0.2` and `0.1`, one item falls 30 % of the time. Items fall 10 blocks above the
player, a few blocks to the side.

## Particles

Each entry is a layer, written as in [particles.json](players.md#particle-effects): `particle`,
`shape`, `every_ticks`, `count`, `height`, `spread`... The particles follow each player while
the event runs, and the player sees them too.

## Twists

| Option | Default | What it does |
|---|---|---|
| `mobs` | `["all"]` | Which mobs are changed, see below |
| `radius` | `48` | Mobs within this distance of a player are changed |
| `mob_name` | `""` | A hidden name given to the mobs |
| `mob_attributes` | `[]` | Attributes changed on the mobs |
| `player_attributes` | `[]` | Attributes changed on the players |
| `mob_effects` | `[]` | Effects given to the mobs every `effects_every_seconds` |
| `effects_every_seconds` | `15` | Time between two rounds of `mob_effects` |
| `effects_seconds` | `3` | How long each round of `mob_effects` lasts |
| `no_fall_damage` | `false` | Nobody, mob or player, gets hurt by falling |
| `mixed_up_sounds` | `false` | Each species makes the sounds of another one: sheep bark, cows hiss |

Everything goes back to normal when the event ends, including mobs that were unloaded in
between.

### Picking the mobs

`mobs` is a list. A mob is changed if it matches any entry:

- `"all"`: every mob,
- `"animals"`: animals,
- `"monsters"`: monsters,
- a mob id such as `"minecraft:sheep"` or `"minecraft:zombie"`.

An empty list `[]` changes no mob: the twist is for players only. Leave `player_attributes`
empty for a twist on mobs only.

`mobs` and `radius` apply to `mob_name`, `mob_attributes` and `mob_effects`.
`no_fall_damage` and `mixed_up_sounds` apply to everyone.

### Mob name

Some names change how a mob looks in vanilla:

- `Dinnerbone` or `Grumm`: upside down,
- `jeb_`: rainbow wool, on sheep.

The name is not shown above the mob. Names given before the event come back after it.

### Attributes

Each entry of `mob_attributes` and `player_attributes`:

| Option | Default | What it does |
|---|---|---|
| `attribute` | none | Attribute id |
| `min` | `1` | Lowest value |
| `max` | `1` | Highest value |
| `operation` | `"multiply"` | `multiply`: the attribute is multiplied by the value. `add`: the value is added to it |

Each mob, and each player, gets its own random value between `min` and `max`. Set both to the
same number for a fixed change.

Useful attributes in 1.21.1:

| Attribute | Effect |
|---|---|
| `minecraft:generic.scale` | Size. 0.3 is tiny, 2.5 is huge |
| `minecraft:generic.gravity` | Gravity. 0.35 is close to the moon |
| `minecraft:generic.jump_strength` | Jump height |
| `minecraft:generic.movement_speed` | Walking speed |
| `minecraft:generic.attack_damage` | Damage dealt |
| `minecraft:generic.knockback_resistance` | Resistance to knockback |
| `minecraft:generic.step_height` | Blocks walked up without jumping |

Attributes added by other mods work too.

## Writing one from scratch

1. Create `config/sora/events/custom/frog_rain.json`:

```json
{
  "name": { "en_us": "Frog Rain", "fr_fr": "Pluie de grenouilles" },
  "intro": { "en_us": "It is raining frogs. Mind your head." },
  "end": { "en_us": "The sky is clear again." },
  "color": "green",
  "duration_minutes": 10,
  "weight": 5,
  "min_players": 2,
  "waves": [
    {
      "mobs": ["minecraft:frog"],
      "every_seconds": 20,
      "per_player": 2,
      "height": 12,
      "max_alive": 20
    }
  ],
  "drop_every_seconds": 15,
  "drops": [
    { "item": "minecraft:slime_ball", "chance": 0.3 },
    { "item": "minecraft:lily_pad", "chance": 0.2 }
  ],
  "start_commands": ["weather rain 600"],
  "end_commands": ["weather clear"]
}
```

2. Run `/sora reload`. The missing options are written into the file.
3. Try it with `/sora event start frog_rain force`.

## Worked examples

The shipped events show each piece on its own. These are the parts that matter in their files.

**Upside Down**: one hidden name, every mob, inside too.

```json
{
  "outside_only": false,
  "twists": { "mobs": ["all"], "mob_name": "Dinnerbone" }
}
```

**Rainbow Flock**: a wave of sheep, and the name only for sheep.

```json
{
  "color": "pink",
  "waves": [ { "mobs": ["minecraft:sheep"], "every_seconds": 30, "per_player": 2, "max_alive": 12 } ],
  "twists": { "mobs": ["minecraft:sheep"], "mob_name": "jeb_" }
}
```

**Everything Flies**: lighter mobs that keep floating up, lighter players who jump higher, and
no fall damage.

```json
{
  "color": "white",
  "twists": {
    "mobs": ["all"],
    "mob_attributes": [
      { "attribute": "minecraft:generic.gravity", "min": 0.35, "max": 0.35, "operation": "multiply" }
    ],
    "mob_effects": [ { "effect": "minecraft:levitation", "amplifier": 4 } ],
    "effects_every_seconds": 12,
    "effects_seconds": 4,
    "player_attributes": [
      { "attribute": "minecraft:generic.gravity", "min": 0.35, "max": 0.35, "operation": "multiply" },
      { "attribute": "minecraft:generic.jump_strength", "min": 1.4, "max": 1.4, "operation": "multiply" }
    ],
    "no_fall_damage": true
  }
}
```

**Size Chaos**: every mob gets its own size between 0.3 and 2.5.

```json
{
  "outside_only": false,
  "min_world_days": 2,
  "twists": {
    "mob_attributes": [ { "attribute": "minecraft:generic.scale", "min": 0.3, "max": 2.5 } ]
  }
}
```

**Shrunk Players**: players only, so `mobs` is empty.

```json
{
  "outside_only": false,
  "duration_minutes": 10,
  "twists": {
    "mobs": [],
    "player_attributes": [ { "attribute": "minecraft:generic.scale", "min": 0.35, "max": 0.35 } ]
  }
}
```

**Too Much Coffee**: effects on players, an attribute on mobs.

```json
{
  "player_effects": [
    { "effect": "minecraft:speed", "amplifier": 2 },
    { "effect": "minecraft:haste", "amplifier": 1 }
  ],
  "twists": {
    "mob_attributes": [ { "attribute": "minecraft:generic.movement_speed", "min": 1.8, "max": 1.8 } ]
  }
}
```

**Sky Invasion** (Aether): an event that only exists with a mod, flying mobs high up, drops and
particles.

```json
{
  "required_mods": ["aether"],
  "player_effects": [ { "effect": "minecraft:slow_falling", "amplifier": 0 } ],
  "waves": [
    { "mobs": ["aether:zephyr"], "every_seconds": 45, "per_player": 1, "max_alive": 4, "height": 14 },
    { "mobs": ["aether:cockatrice"], "every_seconds": 30, "per_player": 1, "max_alive": 8 }
  ],
  "drop_every_seconds": 12,
  "drops": [
    { "item": "aether:ambrosium_shard", "chance": 0.25 },
    { "item": "aether:zanite_gemstone", "chance": 0.1 }
  ],
  "particles": [
    { "shape": "aura", "particle": "aether:golden_oak_leaves", "every_ticks": 4, "count": 3, "height": 6, "spread": 6, "spread_y": 2 }
  ]
}
```
