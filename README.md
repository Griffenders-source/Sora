# Sora

NeoForge mod for Minecraft 1.21.1. Adds random events, goals, rewards and stats to a small community server.

Only needed on the server, even a vanilla client can join. It doesn't add any blocks or items.

## Features

- Random events: Blood Moon, Meteors, World Boss, Traveling Merchant, Fishing Contest, Cursed Dungeon... ([list](docs/events.md))
- Custom events in JSON ([how to](docs/custom-events.md))
- Daily reward, daily challenge, weekly bounties, community goals, treasure hunts, holidays, weekly tournament, server level
- Wave arena
- Titles, nicknames, roles, particle effects
- Stats, leaderboards, weekly summary
- `/menu` and chest menus
- Holograms, grave markers, tips, AFK, lag alerts
- Discord relay with webhooks, no bot needed

## Documentation

- [Server and Discord config](docs/config-server.md)
- [Events](docs/events.md) and [custom events](docs/custom-events.md)
- [Titles, roles, particles, daily reward](docs/players.md)
- [Challenges, goals, treasure, tournament, server level](docs/community.md)
- [Arena](docs/arena.md)
- [Menus](docs/menus.md)
- [Commands and permissions](docs/commands.md)
- [Running commands from the config](docs/commands-in-configs.md)

## Commands

The most used ones, the rest is in [docs/commands.md](docs/commands.md).

| Command | |
|---|---|
| `/menu` | Everything there is to do |
| `/event`, `/event vote` | Current event, vote for a new one |
| `/challenge`, `/bounty`, `/goal`, `/treasure` | Goals and progress |
| `/arena join` | Join the arena |
| `/stats [player]`, `/leaderboard` | Stats |
| `/particles`, `/nick <name>` | Particle effect, nickname |
| `/sora event start <event>` | Start an event (admin) |
| `/sora arena set` | Place the arena where you stand (admin) |
| `/sora reload` | Reload the JSON files and texts (admin) |

Admin commands need op level 2 by default. Permission mods like LuckPerms work too.

## Config

The files are created in `config/sora/` the first time the server starts. `.toml` files reload when you save them, JSON files with `/sora reload`.

Texts are in English and French, depending on the player's game language. To change one, copy its key to `config/sora/lang/<language>.json`.

## Notes

- Blocks placed by events only replace air and plants, and are removed when the event ends. Meteors don't break blocks unless `break_blocks` is enabled.
- Loot uses vanilla items by default. Items from missing mods are skipped with a warning.
- Optional: FTB Quests (quest stats and titles), BlueMap (`/places` and event marker), LuckPerms.
- Extra events are added when Aether, Iron's Spells 'n Spellbooks, Mowzie's Mobs, Farmer's Delight or L_Ender's Cataclysm is installed.

## Building

`./gradlew build` with Java 21, the jar is in `build/libs`.

## License

LGPL-3.0
