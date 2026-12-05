# Commands in config files

Many config files can run commands. This is how Sora hands out money, quests, kits or ranks from
any other mod: write that mod's command in the right list.

## How they run

- They run as the console, with full permission. Their output is hidden.
- Write them without the leading slash. A leading slash is removed if you put one.
- `{player}` is replaced by the player's real name (never the nickname), `{uuid}` by their UUID.
- When the command is run for a player, it also runs at their position, in their dimension, as
  if they were the one running it: `@s` is the player, `~ ~ ~` is where they stand, and
  `execute` works from there.
- When it is not run for a player (start of an event, server level), `{player}` and `{uuid}`
  stay as they are and `@s` matches nobody. Use `@a` there.
- A command that fails is skipped with a warning in the server log. The next ones still run.

## Where commands can be set

| File | Option | For a player | When |
|---|---|---|---|
| `events/<id>.json`, `events/custom/<id>.json` | `start_commands` | no | The event starts |
| same | `end_commands` | no | The event ends |
| `events/blood_moon.json`, `fishing_contest.json`, `world_boss.json` | `reward_commands` | yes | For each rewarded player |
| `challenges.json` | `reward_commands` | yes | A player finishes the daily challenge |
| `bounties.json` | `reward_commands` | yes | A player fills a contract |
| `goals.json` | `reward_commands` | yes | A goal is reached, for each helper. Offline helpers at their next login |
| `login.json` | `days[].commands` | yes | Daily reward of that day |
| `tournament.json` | `prizes[].commands` | yes | Weekly prize. Offline winners at their next login |
| `arena.json` | `wave_commands` | yes | After each wave, for each player still in. `{wave}` is the wave number |
| `progress.json` | `levels[].commands` | no | The server reaches that level, once |

`reward_commands` exists in every event file, but the other built-in events and custom events
don't reward anyone, so it is not used there.

Two other places run commands as the player, not as the console, with the player's own
permissions:

- `menu.json`: the `command` of each button.
- `server.toml`: the chat shortcuts in `[chat_commands]`.

## Examples

Money from an economy mod, in `challenges.json`:

```json
"reward_commands": ["eco give {player} 100"]
```

A LuckPerms group for the winner of the week, in `tournament.json`:

```json
"prizes": [
  { "xp_levels": 10, "commands": ["lp user {player} parent add champion"] }
]
```

A Sora role and a particle effect on the seventh day in a row, in `login.json`:

```json
"days": [
  {}, {}, {}, {}, {}, {},
  { "xp_levels": 5, "commands": ["sora role give {player} vip", "sora particles {player} totem"] }
]
```

Days written as `{}` give nothing. Keep your own days there.

Fireworks where the player stands, in `arena.json`:

```json
"wave_commands": ["execute at @s run summon minecraft:firework_rocket ~ ~1 ~"]
```

Everyone online, at the end of an event:

```json
"end_commands": ["give @a minecraft:cake 1", "title @a title {\"text\":\"Well done\"}"]
```

A whole-server bonus when the server levels up, in `progress.json`:

```json
"levels": [
  { "points": 300, "name": { "en_us": "&eTown" }, "commands": ["effect give @a minecraft:hero_of_the_village 3600"] }
]
```

The exact syntax of another mod's command is in that mod's documentation. Test a command in the
server console first, with a real name in place of `{player}`.
