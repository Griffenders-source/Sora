# Sora documentation

These pages describe every option of Sora and every command. The short overview is the
[main README](../README.md).

## Pages

| Page | What it covers |
|---|---|
| [config-server.md](config-server.md) | `server.toml` and `discord.toml` |
| [events.md](events.md) | How random events work, the options they share, each built-in event |
| [custom-events.md](custom-events.md) | Writing your own events in JSON: waves, drops, particles, twists |
| [players.md](players.md) | Titles, nicknames, roles, particle effects, daily reward, tips |
| [community.md](community.md) | Challenges, bounties, goals, treasure, hunt, holidays, tournament, server level, votes, boards, holograms |
| [arena.md](arena.md) | The wave arena |
| [menus.md](menus.md) | `/menu` and the chest menus |
| [commands.md](commands.md) | Every command and permission node |
| [commands-in-configs.md](commands-in-configs.md) | Running commands from the config files, and linking other mods |

## Where the files are

Everything is in `config/sora/` on the server:

```
config/sora/
  server.toml          features, timings, AFK, titles, chat shortcuts...
  discord.toml         webhooks
  events/<id>.json     one file per built-in event
  events/custom/       your own events, one file each
  challenges.json  bounties.json  goals.json  treasure.json  hunt.json
  holidays.json  titles.json  particles.json  names.json  roles.json
  login.json  tips.json  tournament.json  arena.json  menu.json
  progress.json  vote.json
  lang/<language>.json texts you changed
```

A missing file is written with its defaults when the server starts. Start the server once,
stop it, then edit.

## Reloading

- `server.toml` and `discord.toml` reload on their own as soon as they are saved. Turning a
  command on or off in `[commands]` needs a restart or `/reload`.
- JSON files and texts reload with `/sora reload`.

If a JSON file has a syntax error, Sora logs an error, leaves the file alone and uses the
defaults until it is fixed. Check the server log after editing.

## New options

When a new version of Sora adds an option, it is written into your existing JSON files at the
next start or `/sora reload`. Values you set are never changed. You can also leave options out
of a file: the missing ones take their default value and are written back in.

## Colour codes

Most texts accept `&` codes, as in old chat plugins:

| Code | Result | Code | Result |
|---|---|---|---|
| `&0` | black | `&8` | dark gray |
| `&1` | dark blue | `&9` | blue |
| `&2` | dark green | `&a` | green |
| `&3` | dark aqua | `&b` | aqua |
| `&4` | dark red | `&c` | red |
| `&5` | dark purple | `&d` | light purple |
| `&6` | gold | `&e` | yellow |
| `&7` | gray | `&f` | white |
| `&l` | bold | `&o` | italic |
| `&n` | underline | `&m` | strikethrough |
| `&k` | obfuscated | `&r` | reset |

A colour code also clears bold, italic and the like, so put the colour first: `&6&lGold`.

## Texts in several languages

Names, messages and descriptions in the JSON files are written for each language:

```json
"name": {
  "en_us": "&6Legend",
  "fr_fr": "&6Légende"
}
```

Each player gets the text in the language of their game when `use_client_language` is on
(see [config-server.md](config-server.md)). Sora looks for the exact language, then another
variant of it (`fr_ca` uses `fr_fr`), then `en_us`. A single language is enough. Texts that
everyone sees at once (title prefixes, boss bars, mob names, boards) use the server language.

Sora's own messages live in language files inside the mod. To change one, create
`config/sora/lang/en_us.json` (or another language code) and copy only the keys you want to
change. Keep the placeholders in braces, such as `{player}`:

```json
{
  "sora.prefix": "&b[MyServer] &r",
  "sora.welcome.back": "&7Good to see you again, &f{player}&7."
}
```

Any language code works, so a server can add a language Sora does not ship.

## Items, mobs and other ids

Items, blocks, mobs, effects, sounds and structures are written with their full id:
`minecraft:diamond`, `minecraft:zombie`, `farmersdelight:tomato`. Tags start with `#`
(`#minecraft:logs`) and are accepted where a page says so (deliver goals in `goals.json`).

An id that does not exist in the game, for example an item from a mod that is not installed,
is skipped. The server log shows one warning for it, the first time. Nothing else breaks, so
one config can hold items from mods you may add later.

## Shared formats

Several files use the same small blocks.

**Item** (loot lists, kits, gifts):

| Option | Default | |
|---|---|---|
| `item` | none | Item id |
| `count` | `1` | Stack size |
| `weight` | `1` | Chance to be picked compared to the other items of the same list |

**Roll** (a few picks from a list):

| Option | Default | |
|---|---|---|
| `rolls` | `1` | How many items are picked, duplicates allowed |
| `pool` | empty | List of items |

`"loot": [ {"rolls": 4, "pool": [...]}, {"rolls": 1, "pool": [...]} ]` gives four items from
the first list and one from the second.

**Effect**:

| Option | Default | |
|---|---|---|
| `effect` | none | Effect id, e.g. `minecraft:speed` |
| `amplifier` | `0` | `0` is level I, `1` is level II |

**Drop** (things falling from the sky):

| Option | Default | |
|---|---|---|
| `item` | none | Item id |
| `chance` | `0` | Between 0 and 1. The chances of a list add up: at most one item of the list falls each time |

**Condition** (titles, particle effects):

| Option | |
|---|---|
| `playtime_hours` | Hours played |
| `advancements` | Advancements completed |
| `quests` | FTB quests completed |
| `quest` | Id of one FTB quest that must be completed |

Write only the options you need. Every option set in one condition must be met. In a list of
conditions, any one condition is enough.

## Example

`config/sora/tips.json` with two tips:

```json
{
  "enabled": true,
  "every_minutes": 10,
  "random": false,
  "tips": [
    { "en_us": "&f/menu &7shows everything there is to do." },
    { "en_us": "Read the rules at spawn.", "fr_fr": "Lisez les règles au spawn." }
  ]
}
```
