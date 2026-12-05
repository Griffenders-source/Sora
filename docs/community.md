# Community

Things the server does together or week after week. Each one can be turned off in
`server.toml` (see [config-server.md](config-server.md)) except where noted. Files are in
`config/sora/` and reload with `/sora reload`.

## Statistics

The daily challenge, the bounties and the stat goals read vanilla statistics. Anything the game
counts can be a goal. The name is written as for `/scoreboard objectives add`:

| Statistic | Counts |
|---|---|
| `minecraft.killed:minecraft.zombie` | Zombies killed |
| `minecraft.mined:minecraft.stone` | Stone mined |
| `minecraft.crafted:minecraft.bread` | Bread crafted |
| `minecraft.used:minecraft.bow` | Bow used |
| `minecraft.picked_up:minecraft.emerald` | Emeralds picked up |
| `minecraft.killed_by:minecraft.creeper` | Deaths to creepers |
| `minecraft.custom:minecraft.walk_one_cm` | Distance walked, in centimetres |
| `minecraft.custom:minecraft.fish_caught` | Fish caught |
| `minecraft.custom:minecraft.mob_kills` | Mobs killed |

Modded mobs and blocks work the same way: `minecraft.killed:mowziesmobs.grottol` (a dot, not a colon, inside the second part). An entry with
an unknown statistic is skipped.

Progress counts from the first time Sora sees the player after the challenge, contract or goal
started. What was done before does not count.

## Daily challenge

`challenges.json`. One challenge a day for every player.

| Option | Default | What it does |
|---|---|---|
| `reward_rolls` | `2` | Items picked from `rewards` |
| `reward_xp_levels` | `5` | Levels given |
| `reward_commands` | `[]` | Run for each player who finishes, `{player}` being their name |
| `rewards` | good pool | List of [items](README.md#shared-formats) |
| `challenges` | 13 challenges | See below |

Each challenge:

| Option | What it does |
|---|---|
| `id` | Short name |
| `stat` | [Statistic](#statistics) |
| `goal` | Amount to reach |
| `name` | Text in each language |

A new challenge is drawn on the first check of each calendar day, never the same as the day
before. Each player can finish it once. A finished challenge adds points to the server level
and to the weekly summary. `/sora challenge reroll` draws another one.

## Weekly bounties

`bounties.json`. A few contracts for the whole week, bigger than the daily challenge. Each
player can fill each contract once.

| Option | Default | What it does |
|---|---|---|
| `day` | `"MONDAY"` | Day the new contracts are drawn |
| `contracts` | `3` | Contracts each week |
| `reward_rolls` | `2` | Items picked from `rewards`, for each contract filled |
| `reward_xp_levels` | `10` | Levels given |
| `reward_commands` | `[]` | Run for each contract filled, `{player}` being the name |
| `rewards` | rare pool | List of items |
| `pool` | 14 contracts | Same format as challenges |

Last week's contracts are avoided when the pool is big enough. `/sora bounty reroll` draws a
new set.

## Community goals

`goals.json`. One goal for the whole server at a time. Players bring items with
`/goal deposit`, or a statistic is added up over every player. Progress shows in a boss bar,
and 25, 50 and 75 % are announced.

| Option | Default | What it does |
|---|---|---|
| `pause_hours` | `24` | Pause between two goals |
| `min_contribution` | `1` | Smallest contribution that earns the reward, in the unit shown |
| `rewards` | 2 rolls from the rare pool | List of [rolls](README.md#shared-formats) |
| `reward_xp_levels` | `10` | Levels given |
| `reward_commands` | `[]` | Run for each player rewarded, `{player}` being the name |
| `goals` | 7 goals | See below |

Each goal:

| Option | Default | What it does |
|---|---|---|
| `id` | none | Short name |
| `name` | none | Text in each language |
| `type` | `"deliver"` | `deliver`: items brought with `/goal deposit`. `stat`: a statistic added up |
| `item` | none | Deliver goals: an item id, or a tag such as `#minecraft:logs` |
| `stat` | none | Stat goals: a [statistic](#statistics) |
| `target` | none | Amount to reach, in the statistic's own unit |
| `scale` | `1` | Numbers are divided by this when shown: `100000` turns centimetres into kilometres |
| `duration_days` | `7` | Days before the goal fails |

`/goal deposit` takes every matching item from the inventory, up to what the goal still needs.

When the goal is reached, everyone who gave at least `min_contribution` is rewarded. Players who
are offline get it at their next login. A goal reached adds points to the server level. A goal
that runs out of time is announced as failed, with no reward.

`/sora goal next` drops the current goal without rewards and starts another at once.
`/sora goal stop` ends it without rewards; the next one comes after `pause_hours`.

Default goals: 3000 wheat, 3000 logs (any), 1000 iron ingots, 3000 monsters, 500 fish, 200 km
walked, 300 animals bred.

## Weekly treasure

`treasure.json`. A chest hidden somewhere each week. The clues get more precise every few days:
a direction and a rough distance from spawn, then a zone, then the exact spot.

| Option | Default | What it does |
|---|---|---|
| `new_hunt_day` | `"MONDAY"` | Day a new chest is hidden |
| `min_distance` | `500` | Closest distance from world spawn |
| `max_distance` | `2000` | Farthest distance |
| `days_between_clues` | `2` | Days before the next clue |
| `zone_radius` | `80` | Size of the zone given by the second clue |
| `rough_distance_step` | `100` | The first clue rounds the distance to this |
| `loot` | 2 rolls legendary, 3 rare, 6 diamonds | List of rolls |

The treasure counts as found when a player within 24 blocks takes something from the chest. The
finder is announced and gets points in the weekly summary. A chest nobody found is removed when
the next one is hidden. `/sora treasure reroll` hides a new one now.

## Treasure hunt

`hunt.json`. A hunt in several chests. Each chest holds some loot and a book with the clue to the
next one. The last chest holds the big loot.

| Option | Default | What it does |
|---|---|---|
| `every_days` | `0` | Starts a hunt by itself every this many days. 0: only with `/sora hunt start` |
| `max_days` | `7` | The hunt ends after this |
| `steps` | `4` | Chests in a random route |
| `first_step_min` | `300` | Closest distance of the first chest from world spawn |
| `first_step_max` | `1000` | Farthest distance of the first chest |
| `step_min` | `100` | Closest distance between two chests |
| `step_max` | `300` | Farthest distance between two chests |
| `rough_distance_step` | `25` | Clues round the distance to this |
| `route` | `[]` | A written route. When it is not empty, it replaces the random one |
| `step_loot` | 2 rolls from the good pool | Loot of each chest but the last |
| `final_loot` | 3 rolls legendary, 2 rare | Loot of the last chest |
| `book_author` | "An old explorer" | Author of the clue books, in each language |

Each step of a written route:

| Option | Default | What it does |
|---|---|---|
| `x`, `y`, `z` | `0` | Position of the chest, in the overworld |
| `clue` | `{}` | Riddle leading to this chest, in each language. Empty: a direction and a distance |

A step counts as found when a player within 16 blocks takes something from its chest.
`/hunt` shows the current clue.

## Holidays

`holidays.json`. Dates from the real calendar: an announcement, a gift for each player, effects,
and an event.

| Option | Default | What it does |
|---|---|---|
| `id` | none | Short name |
| `name` | none | Name in each language |
| `from` | none | First day, month and day: `"12-24"` |
| `to` | none | Last day. It can go over the new year: from `"12-31"` to `"01-01"` |
| `message` | none | Shown when players join, and on Discord on the first day |
| `event` | `""` | Event id started once a day while the holiday lasts. Custom events work. Empty: none |
| `gift` | `[]` | Items given once to each player |
| `effects` | `[]` | Effects kept on everyone online while it lasts |

The event follows its usual rules (players, world age, dusk for night events) and is tried
again later the same day if another event is running.

Default holidays:

| Id | Dates | Event | Gift |
|---|---|---|---|
| `halloween` | 10-30 to 11-01 | `haunted_night` | 4 pumpkin pies, 2 jack o'lanterns |
| `christmas` | 12-24 to 12-26 | `star_shower` | cake, 16 cookies, 2 diamonds |
| `new_year` | 12-31 to 01-01 | `lucky_day` | 32 firework rockets |
| `valentines_day` | 02-14 | | 6 poppies, cake |
| `april_fools` | 04-01 | | 1 pufferfish |

## Tournament

`tournament.json`. When the weekly summary goes out, the best players of the week get a prize.
The score is the one of the summary, set in `server.toml` (`score_per_hour` and the others).

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Give the prizes |
| `min_playtime_minutes` | `60` | Players who played less this week can't win |
| `prizes` | 3 prizes | First place, second place... |

Each prize:

| Option | Default | What it does |
|---|---|---|
| `items` | `[]` | Items, all given |
| `random` | `[]` | Rolls given on top |
| `xp_levels` | `0` | Levels |
| `commands` | `[]` | Run by the console, `{player}` being the name |

Default prizes: 10 levels and 2 rolls from the rare pool, 6 levels and 2 rolls from the good
pool, 3 levels and 1 roll from the good pool.

A winner who is offline gets the prize, commands included, at their next login.
`/sora summary post` posts the summary now, which also gives the prizes and starts a new week.

## Server level

`progress.json`. Things players do together give the server points. Each level is announced,
can run commands, and events can wait for a level with `min_server_level`. `/progress` shows
where the server is.

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Count points |
| `points` | see below | Points for each action |
| `levels` | 8 levels | In order: the total points needed for each level |

`points`:

| Option | Default | Given when |
|---|---|---|
| `goal` | `50` | A community goal is reached |
| `boss` | `20` | A world boss is beaten |
| `arena_wave` | `1` | An arena wave is cleared |
| `bounty` | `5` | A player fills a bounty |
| `challenge` | `2` | A player finishes the daily challenge |

Each level:

| Option | Default | What it does |
|---|---|---|
| `points` | `0` | Total points needed |
| `name` | none | Name in each language |
| `commands` | `[]` | Run by the console once, when the server reaches the level |

The first entry of the list is level 1. Default levels:

| Level | Points | Name |
|---|---|---|
| 1 | 25 | Camp |
| 2 | 75 | Hamlet |
| 3 | 150 | Village |
| 4 | 300 | Town |
| 5 | 500 | City |
| 6 | 800 | Kingdom |
| 7 | 1200 | Empire |
| 8 | 2000 | Legend |

## Event vote

`vote.json`. With `/event vote`, players start a random event when enough of them are bored.
This one is turned off here, not in `server.toml`.

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Allow votes |
| `share` | `0.5` | Share of the players online who must vote. 0.5 is half |
| `cooldown_minutes` | `60` | Time between two events started by a vote |
| `votes_last_minutes` | `10` | Votes older than this, counted from the first one, are forgotten |

The event is drawn by weight among enabled events, with their usual requirements. If none can
start, players are told so.

## Floating leaderboards

`/sora board create <ranking>` places a board where you stand. Rankings: `playtime`,
`deaths`, `advancements`, `sessions`, and `quests` with FTB Quests. `/sora board remove`
removes the closest one within 5 blocks. `/sora board list` lists them. Update interval and
size are in the `[boards]` section of `server.toml`.

Boards are vanilla text displays, so players need nothing installed.

## Holograms

Floating text, for the rules at spawn, a shop or a welcome.

- `/sora hologram add <text>` places one at your eye height. `|` starts a new line, colour codes
  work.
- `/sora hologram edit <text>` changes the closest one within 5 blocks.
- `/sora hologram remove` removes the closest one within 5 blocks.

Example: `/sora hologram add &6Welcome!|&7Read the rules before you build.`

## Example

`goals.json` with one deliver goal using a tag and one stat goal in kilometres:

```json
{
  "pause_hours": 12,
  "min_contribution": 10,
  "rewards": [ { "rolls": 2, "pool": [ { "item": "minecraft:diamond", "count": 4 } ] } ],
  "reward_xp_levels": 10,
  "reward_commands": [],
  "goals": [
    {
      "id": "wool",
      "name": { "en_us": "Dye the town: 2000 wool" },
      "type": "deliver",
      "item": "#minecraft:wool",
      "target": 2000,
      "duration_days": 5
    },
    {
      "id": "boats",
      "name": { "en_us": "Sail 100 km together" },
      "type": "stat",
      "stat": "minecraft.custom:minecraft.boat_one_cm",
      "target": 10000000,
      "scale": 100000,
      "duration_days": 7
    }
  ]
}
```

With `scale` 100000 and `min_contribution` 10, a player must sail 10 km to be rewarded.
