# Sora

A server-side NeoForge mod for Minecraft 1.21.1 that keeps a small community server lively:
player stats, random events, daily and weekly goals, titles, a weekly summary and a Discord
relay through webhooks.

Players install nothing. Sora adds no blocks, items or registry entries, so even a vanilla
client can join a server running it.

## Features

- **Stats**: playtime, deaths, advancements, sessions, first and last join. `/stats`, `/leaderboard`.
- **Random events**: Blood Moon, Traveling Merchant, Fishing Contest, Star Shower, Lucky Day,
  Haunted Night, Cursed Dungeon, plus a weekend bonus. Each one has its own config file.
- **Daily challenge** and **weekly bounties**, based on vanilla statistics: anything the game
  counts (mobs killed, blocks mined, distance walked...) can be a goal.
- **Community goals**: the whole server works together, by delivering items with `/goal deposit`
  or through a statistic. Boss bar, milestones, a reward for everyone who helped.
- **Treasure hunts**: one chest hidden each week with clues that get more precise, and longer
  hunts where each chest holds a book pointing to the next one.
- **Holidays** from the real calendar (Halloween, Christmas, New Year...): announcement, a gift
  for each player, a themed event. Add your own dates.
- **Titles** shown before the player's name in chat and in the tab list, unlocked by playtime,
  advancements or FTB Quests progress. No scoreboard teams, so no clash with other mods.
- **Weekly summary**: who played most, quests, deaths, challenges, posted on Discord and shown
  to players at their next login.
- **Floating leaderboards** made of vanilla text displays, updated on their own.
- Welcome messages, join anniversaries, private death position, automatic AFK (optionally not
  counted as playtime), `!` chat shortcuts for players used to a Discord bot.
- **Lag alert** for admins when the TPS stays low.
- **Discord through webhooks**: chat with player heads, joins and leaves, deaths, advancements,
  events, titles, summary, lag, and a status message edited every minute. No bot to host.

Everything can be turned off and tuned. Texts follow each player's game language (English and
French included) and any of them can be rewritten.

## Commands

| Command | Who | |
|---|---|---|
| `/stats [player]` | players | Stats of a player |
| `/leaderboard [ranking]` | players | Top players by playtime, deaths, advancements, sessions, quests |
| `/rank [player]` | players | Current title and what the next one needs |
| `/event`, `/challenge`, `/treasure` | players | What is going on right now |
| `/goal`, `/goal deposit` | players | Community goal, give items to it |
| `/bounty` | players | This week's bounties and your progress |
| `/hunt` | players | Clue to the next chest of the hunt |
| `/summary` | players | Last weekly summary |
| `/places add\|remove\|list` | players | Places on the BlueMap web map |
| `/tps`, `/map` | players | Server TPS, link to the web map |
| `/sora reload` | admins | Reloads texts and JSON settings |
| `/sora event start <event> [force]\|stop\|list` | admins | |
| `/sora challenge reroll`, `/sora treasure reroll`, `/sora bounty reroll` | admins | |
| `/sora goal next\|stop`, `/sora hunt start\|stop` | admins | |
| `/sora board create <ranking>\|remove\|list` | admins | Floating leaderboards |
| `/sora summary post` | admins | Posts the weekly summary now |

## Permissions

Each command has a node, `sora.command.<name>` (`sora.command.admin` for `/sora`), and admins
receive lag alerts through `sora.lag_alerts`. With a permission mod such as LuckPerms, set them
there. Without one, `server.toml` sets the operator level needed for player and admin commands
(everyone and level 2 by default).

## Configuration

Everything lives in `config/sora/`:

- `server.toml`: turns each feature on or off, timings, AFK, titles, chat shortcuts...
- `discord.toml`: webhook addresses and what gets sent where.
- `events/*.json`: one file per event (duration, mobs, effects, loot, trades...).
- `challenges.json`, `bounties.json`, `goals.json`, `treasure.json`, `hunt.json`,
  `holidays.json`, `titles.json`: lists of goals, rewards, dates and tiers.
- `lang/<language>.json`: copy a key from the built-in files to change its text.

`.toml` files reload as soon as they are saved. JSON files and texts reload with `/sora reload`.

Loot and trades use vanilla items by default so the mod works in any pack. Items from other mods
can be added to the JSON files; an item that does not exist is skipped with a warning.

## Optional mods

- **FTB Quests**: quest counts in stats, summary and title conditions.
- **BlueMap**: `/places` and a marker for the running event.
- **LuckPerms** or any permission mod using the NeoForge permission API.

## License

LGPL-3.0, see `LICENSE` (and `COPYING` for the GPL it builds on).
