# Random events

Each built-in event has its own file, `config/sora/events/<id>.json`. Your own events go in
`events/custom/`, see [custom-events.md](custom-events.md).

## How an event starts

Only one event runs at a time. Sora checks every second, when random events are on in
`server.toml` and someone is online:

1. The pause after the last event (`min_pause_minutes` to `max_pause_minutes`) must be over.
2. A player must have been online for `min_online_minutes`.
3. Then the event starts after `average_wait_minutes` on average, at random.

The event is drawn by `weight`. At dusk (the start of the night) only night events are drawn,
the rest of the time only the others. An event that can't start (requirements not met, nobody
in the overworld, no place found) is skipped and the next one is tried.

Night events start at dusk and end at dawn, or at the end of their duration if that comes
first. Silent events (Haunted Night) have no announcement, no boss bar and don't show in
`/event`.

When the last player leaves, the running event ends.

Admins can start one with `/sora event start <id>`. Add `force` to skip the player count, world
age, server level and dusk checks. A night event forced during the day runs its full time.

## Options every event has

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Off: the event never starts, not even with `/sora event start` or a [holiday](community.md#holidays) |
| `weight` | `10` | Chance to be picked compared to the other events. 0: never picked at random |
| `duration_minutes` | `30` | How long the event lasts |
| `min_players` | `1` | Players online needed |
| `min_world_days` | `0` | Age of the world in game days. Uses the game time, which `/time set` does not change |
| `min_server_level` | `0` | [Server level](community.md#server-level) needed |
| `required_mods` | `[]` | Mod ids. Without all of them installed, the event does not exist |
| `start_commands` | `[]` | Run by the console when the event starts |
| `end_commands` | `[]` | Run by the console when the event ends |
| `reward_commands` | `[]` | Run for each rewarded player, `{player}` being their name |

`min_players`, `min_world_days` and `min_server_level` are skipped when `requirements` is off
in `server.toml`.

`reward_commands` is only used by events that reward players: Blood Moon, Fishing Contest,
Haunted Night and World Boss. The others ignore it; use `end_commands` there. See
[commands-in-configs.md](commands-in-configs.md).

Many built-in events change a few of these defaults. They are listed below.

## Blood Moon

`blood_moon.json`. Night only. Monsters near players get stronger. Whoever kills enough of them
is rewarded when it ends.

Changed defaults: `duration_minutes` 9, `min_world_days` 5.

| Option | Default | What it does |
|---|---|---|
| `kills_to_win` | `10` | Monster kills needed for the reward |
| `radius` | `48` | Monsters within this distance of a player get the effects |
| `monster_effects` | strength, speed, resistance, all level I | Effects given to the monsters, renewed every 15 seconds |
| `reward_rolls` | `1` | Items picked from `rewards` |
| `reward_xp_levels` | `5` | Levels given |
| `rewards` | rare pool | List of [items](README.md#shared-formats) |

Only players online at the end are rewarded.

## Traveling Merchant

`traveling_merchant.json`. A trader with rare goods sets up near a random player in the
overworld. He can't be hurt and does not move. He leaves at the end.

Changed defaults: `duration_minutes` 120.

| Option | Default | What it does |
|---|---|---|
| `min_distance` | `80` | Closest distance from the player |
| `max_distance` | `150` | Farthest distance |
| `offers` | `6` | Trades picked from the list for each visit |
| `trades` | 10 trades | See below |

Each trade:

| Option | Default | What it does |
|---|---|---|
| `emeralds` | none | Price, 1 to 64 |
| `item` | none | Item sold |
| `count` | `1` | How many |
| `max_uses` | `1` | Times it can be bought |

Default trades: totem of undying (24 emeralds), enchanted golden apple (32), netherite scrap
(16), 4 diamonds (10), 2 shulker shells (12), elytra (48), 32 bottles o' enchanting (12), name
tag (8), heart of the sea (20), saddle (6).

## Fishing Contest

`fishing_contest.json`. The player who catches the most wins.

Changed defaults: `min_players` 2.

| Option | Default | What it does |
|---|---|---|
| `reward_rolls` | `2` | Items picked from `rewards` |
| `reward_xp_levels` | `5` | Levels given |
| `rewards` | rare pool | List of items |

The winner must be online at the end.

## Star Shower

`star_shower.json`. Night only. Every 15 seconds, experience orbs and sometimes an item fall
around each player in the overworld who is under the open sky.

Changed defaults: `duration_minutes` 8.

| Option | Default | What it does |
|---|---|---|
| `orbs_per_player` | `3` | Orbs each time |
| `orb_min_xp` | `8` | Smallest orb |
| `orb_max_xp` | `20` | Biggest orb |
| `drops` | diamond 0.04, amethyst shard 0.21, glowstone dust 0.20 | List of [drops](README.md#shared-formats), at most one each time |

## Lucky Day

`lucky_day.json`. Everyone online gets the effects while it lasts.

Changed defaults: `duration_minutes` 120.

| Option | Default | What it does |
|---|---|---|
| `effects` | luck II, hero of the village I | List of [effects](README.md#shared-formats) |

## Haunted Night

`haunted_night.json`. Night only, silent. Every 15 seconds one random player hears a sound,
gets a short darkness or reads a whisper. At the end, everyone online gets a few levels without
a word.

Changed defaults: `duration_minutes` 9, `min_world_days` 3, `weight` 6.

| Option | Default | What it does |
|---|---|---|
| `sound_chance` | `0.35` | Chance of a sound |
| `darkness_chance` | `0.20` | Chance of darkness |
| `whisper_chance` | `0.20` | Chance of a whisper |
| `sounds` | cave ambience, enderman stare, ghast scream, wooden door, warden heartbeat | Sound ids, heard only by that player |
| `reward_xp_levels` | `4` | Levels given to everyone at the end |

The three chances add up; what is left is a turn where nothing happens.

## Cursed Dungeon

`cursed_dungeon.json`. A chest with loot appears next to a structure, inside a ruined
tower, guarded by monsters inside and on the roof. The first player who takes something from it ends the event.

Changed defaults: `duration_minutes` 120, `min_world_days` 10.

| Option | Default | What it does |
|---|---|---|
| `structures` | ruined portal, pillager outpost, desert pyramid, jungle pyramid, swamp hut, igloo, trail ruins | Structure ids. Modded ones work, unknown ones are skipped |
| `min_distance` | `150` | Closest distance from a random player |
| `max_distance` | `1500` | Farthest distance |
| `structures_tried` | `3` | Structures searched at each start. Each search can take a moment on big worlds |
| `guardians` | `4` | Monsters around the chest |
| `guardian_types` | zombie, skeleton, husk, stray | Mob ids |
| `guardian_equipment` | iron sword, iron chestplate, iron helmet | Slot to item: `mainhand`, `offhand`, `head`, `chest`, `legs`, `feet`. Never dropped |
| `loot` | 4 rolls from the rare pool, 1 from the legendary pool | List of [rolls](README.md#shared-formats) |
| `tower` | see below | The tower |

Guardians always have strength I and resistance I.

`tower`:

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Off: only the chest, on the ground |
| `radius` | `3` | Half the width: 3 makes a 7 by 7 tower. 2 to 8 |
| `height` | `9` | Height of the walls, 5 to 30 |
| `wall_blocks` | stone bricks (twice), mossy, cracked stone bricks, cobblestone | Picked at random for each block. Repeat one to make it more common |
| `floor_blocks` | cobblestone, mossy cobblestone | Floor, roof and foundation |
| `roof_guardians` | `2` | Monsters on the roof |
| `roof_guardian_types` | skeleton, stray | Mob ids |
| `remove_after` | `true` | False leaves the tower standing for good |

The tower is only built where it fits in air and plants, on ground that does not vary by more
than 4 blocks. If no spot is found, the chest stays on the ground near the structure. When the
tower is removed after the chest was looted, what is left in the chest falls to the ground. An
unlooted chest is removed at the end.

## Meteors

`meteors.json`. Either one big meteor, announced in advance, that leaves a rock with ores in its
core, or a shower of small ones around players under the open sky.

Changed defaults: `duration_minutes` 20, `min_world_days` 7.

| Option | Default | What it does |
|---|---|---|
| `mode` | `"random"` | `big`, `small`, or `random` to pick one each time |
| `break_blocks` | `false` | Off: explosions hurt but break nothing |
| `big` | see below | The big meteor |
| `small` | see below | The shower |

`big`:

| Option | Default | What it does |
|---|---|---|
| `min_distance` | `40` | Closest landing point from a player |
| `max_distance` | `120` | Farthest landing point |
| `fall_seconds` | `30` | Time between the announcement and the impact |
| `explosion_power` | `6` | Size of the explosion. TNT is 4 |
| `rock_radius` | `3` | Size of the rock, 1 to 6. Only the part above ground is placed |
| `rock_blocks` | blackstone (twice), magma block, smooth basalt | Blocks of the rock |
| `core` | raw iron block 4, raw gold block 3, diamond ore 2, ancient debris 1 | Blocks in the middle: `block` and `weight` |
| `remove_after` | `true` | False leaves the rock in the world for good |

`small`:

| Option | Default | What it does |
|---|---|---|
| `every_seconds` | `4` | Time between two volleys |
| `per_player` | `2` | Meteors per player each volley |
| `radius` | `20` | They land up to this far from each player, never closer than 3 blocks |
| `explosion_power` | `1.5` | Size of each explosion |
| `fall_seconds` | `1.5` | Time each one takes to fall |
| `drops` | raw iron 0.15, raw gold 0.08, diamond 0.01 | List of drops, at most one where each meteor lands |

## World Boss

`world_boss.json`. A mob made bigger and tougher, with several lives and a health bar, appears
near a player. Everyone who did enough damage is rewarded when it dies.

Changed defaults: `duration_minutes` 20, `min_world_days` 15, `weight` 6.

| Option | Default | What it does |
|---|---|---|
| `bosses` | 4 bosses, see below | One is picked by weight |
| `min_distance` | `30` | Closest distance from a player |
| `max_distance` | `60` | Farthest distance |
| `health_per_player` | `0.5` | Extra health for each player online after the first: 0.5 is +50 % each |
| `min_damage_share` | `0.05` | Share of the total damage a player must have done to be rewarded |
| `loot` | 2 rolls from the rare pool | List of rolls |
| `reward_xp_levels` | `5` | Levels given |

Each boss:

| Option | Default | What it does |
|---|---|---|
| `mob` | none | Mob id. Any mob works, modded ones and the Ender Dragon included |
| `name` | none | Name above it, in each language |
| `weight` | `1` | Chance to be picked |
| `lives` | `2` | The health bar refills this many times before it really dies |
| `health` | `40` | Health of one life, for one player online |
| `damage` | `1.5` | Attack damage multiplier |
| `scale` | `1.5` | Size multiplier |
| `speed` | `1.0` | Speed multiplier |
| `effects` | `[]` | Effects kept on it |
| `equipment` | `{}` | Slot to item, as for the Cursed Dungeon |
| `minion` | `""` | Mob id of smaller mobs that come along |
| `minions` | `0` | How many |

Default bosses: Rotten Giant (zombie, 3 lives, 40 health, scale 2.2, regeneration and fire
resistance), Bone Archer (skeleton, 2 lives, 50 health, scale 1.6, fire resistance), Spider
Queen (spider, 2 lives, 45 health, scale 2.5, 4 cave spiders), Old Witch (witch, 3 lives, 30
health, scale 1.5, regeneration).

Only players online at the end are rewarded. A boss beaten adds points to the server level.

## Weekend Bonus

`weekend_bonus.json`. Not random: every week, on one day, between two hours of the server's
clock. Levels every few minutes, effects, and more experience from orbs. A heads-up is posted
on Discord earlier that day.

Changed defaults: `duration_minutes` 120, `weight` 0.

| Option | Default | What it does |
|---|---|---|
| `day` | `"SATURDAY"` | `MONDAY` to `SUNDAY` |
| `start_hour` | `20` | Hour it starts |
| `end_hour` | `22` | Hour it ends. This replaces `duration_minutes` |
| `notice_hour` | `12` | Hour of the Discord heads-up. -1: none |
| `xp_levels` | `3` | Levels given to everyone online |
| `xp_every_minutes` | `15` | Time between two gifts of levels |
| `xp_multiplier` | `2.0` | Experience from orbs is multiplied by this. 1: unchanged |
| `effects` | luck I | Effects kept on everyone online |

It starts once that day, as soon as someone is online between `start_hour` and `end_hour` and no
other event is running. It ignores `min_players`, `min_world_days` and `min_server_level`. Set
`enabled` to false to turn it off.

## Example

`config/sora/events/blood_moon.json`, harder and with money for the winners. Options left out
keep their default.

```json
{
  "kills_to_win": 20,
  "radius": 64,
  "monster_effects": [
    { "effect": "minecraft:strength", "amplifier": 1 },
    { "effect": "minecraft:speed", "amplifier": 0 }
  ],
  "reward_rolls": 2,
  "min_players": 2,
  "min_world_days": 10,
  "reward_commands": ["eco give {player} 500"]
}
```

`eco give` stands for the command of your economy mod.
