# Wave arena

Players sign up and face waves of mobs in a place set by an admin. Nobody dies in the arena: a
player who falls is sent back where they were before the game, with everything they carry.

## Setting it up

1. Build or pick a flat, closed area. Mobs spawn on its edge, at three quarters of the radius,
   on solid ground near the height of the centre.
2. Stand in the middle and run `/sora arena set`. The arena is saved with the world.
3. `/sora arena remove` deletes it. `/sora arena stop` ends a game.

## A game

1. A player runs `/arena join`. A countdown starts and is announced to everyone.
2. Others join with `/arena join` before the countdown ends. Once the fight has started, nobody
   can join.
3. At the end of the countdown, the players are brought to the centre and the first wave spawns.
4. A wave is cleared when all its mobs are dead, or after `max_wave_seconds`. Each player still
   in gets the levels, the bonus every few waves, and the wave commands.
5. A short break, then the next wave.
6. The game ends when every player is out, or after the last wave when `endless` is off.

A player is out when they:

- would have died: they get full health, lose their effects and are sent back,
- run `/arena leave`: sent back,
- log out: sent back,
- go farther than 1.5 times the radius from the centre, or to another dimension: out, but not
  moved.

`/arena` shows the state of the game and the record. The best wave reached and the players
who reached it are kept as the record.

Mobs that wander too far are brought back to the edge. Mobs with nothing to do go for the
closest player.

## arena.json

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Allow games |
| `radius` | `16` | Size of the arena |
| `countdown_seconds` | `30` | Time to join before the first wave, at least 5 |
| `break_seconds` | `10` | Pause between two waves, at least 3 |
| `max_wave_seconds` | `180` | A wave nobody finishes (a mob stuck in a wall) ends after this |
| `extra_per_player` | `0.5` | More mobs for each player after the first, as a share of the wave: 0.5 is half again |
| `fire_resistant` | `true` | Fire resistance for every mob, so zombies and skeletons don't burn in the sun |
| `waves` | 6 waves | See below |
| `endless` | `true` | After the last wave, it comes back bigger each time. Off: the game is won after the last wave |
| `endless_growth` | `0.25` | How much bigger each extra wave gets: 0.25 is a quarter more |
| `xp_levels_per_wave` | `1` | Levels for each wave cleared |
| `bonus_every_waves` | `5` | A bonus every this many waves. 0: never |
| `bonus` | 1 roll from the good pool | List of [rolls](README.md#shared-formats) |
| `wave_commands` | `[]` | Run for each player after each wave, `{player}` being the name and `{wave}` the wave |

Each wave is a list of groups:

```json
{ "mobs": [ { "mob": "minecraft:zombie", "count": 4, "effects": [] } ] }
```

| Option | Default | What it does |
|---|---|---|
| `mob` | none | Mob id |
| `count` | `1` | How many, for one player |
| `effects` | `[]` | [Effects](README.md#shared-formats) kept on these mobs for the whole wave |

The number of mobs of a group is `count × (1 + extra_per_player × (players − 1))`, rounded,
at least 1. In endless mode, wave number n after the last one repeats the last wave, multiplied
by `1 + endless_growth × n` on top of the player count.

Default waves:

| Wave | Mobs |
|---|---|
| 1 | 4 zombies |
| 2 | 4 zombies, 2 skeletons |
| 3 | 3 spiders, 3 zombies |
| 4 | 3 husks, 3 skeletons |
| 5 | 1 vindicator, 5 zombies |
| 6 | 1 witch, 3 strays, 4 husks |

Each wave cleared also adds points to the [server level](community.md#server-level).

Keep at least one wave in the list.

## Example

Three waves, a ravager to finish, then the game is won. Each cleared wave is shown on screen.

```json
{
  "radius": 20,
  "endless": false,
  "xp_levels_per_wave": 2,
  "bonus_every_waves": 3,
  "bonus": [ { "rolls": 1, "pool": [ { "item": "minecraft:netherite_scrap", "count": 2 } ] } ],
  "waves": [
    { "mobs": [ { "mob": "minecraft:zombie", "count": 5 } ] },
    { "mobs": [ { "mob": "minecraft:skeleton", "count": 4 }, { "mob": "minecraft:spider", "count": 2 } ] },
    { "mobs": [ { "mob": "minecraft:ravager", "count": 1,
                  "effects": [ { "effect": "minecraft:resistance", "amplifier": 1 } ] } ] }
  ],
  "wave_commands": [
    "title {player} actionbar {\"text\":\"Wave {wave} cleared\"}"
  ]
}
```
