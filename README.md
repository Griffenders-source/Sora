# Sora

A server-side NeoForge mod for Minecraft 1.21.1 that keeps a small community server lively:
player stats, random events, daily and weekly goals, titles, a weekly summary and a Discord
relay through webhooks.

Players install nothing. Sora adds no blocks, items or registry entries, so even a vanilla
client can join a server running it.

## Features

- **Stats**: playtime, deaths, advancements, sessions, first and last join. `/stats`, `/leaderboard`.
- **Random events**: Blood Moon, Traveling Merchant, Fishing Contest, Star Shower, Lucky Day,
  Haunted Night, Cursed Dungeon (a ruined tower guarded by monsters, or just the chest),
  Meteors (one big meteor with ores in its core, or a shower of small ones), World Boss, plus a
  weekend bonus (levels, luck and double experience). Each one has its own config file, with the players online and the age of the
  world it needs, so hard events don't show up on a fresh server.
- **World Boss**: a mob made bigger and tougher, with several lives and a health bar, that grows
  with the number of players. Everyone who hit it is rewarded. Small and friendly by default;
  any mob can be a boss, modded ones or the Ender Dragon included.
- **Odd events**: upside-down mobs, sheep that bark, floating animals, giant chickens and tiny
  zombies, everything flying with moon gravity (players, animals, monsters or any mob you pick), shrunk players, a rainbow flock, too much coffee. All of them are
  plain custom events, so their pieces can be mixed into new ones.
- **Your own events**, written in JSON without code: waves of mobs, effects on players, items
  falling from the sky, particles, renamed or resized mobs, other attributes for players and
  mobs, swapped sounds, no fall damage. Any event, built-in or not, can require mods and stays off
  when one is missing.
- **Events for other mods**, written to the config only when the mod is installed: Sky Invasion
  (Aether), Rogue Mages (Iron's Spells 'n Spellbooks), Grottol Rush (Mowzie's Mobs), Harvest
  Festival (Farmer's Delight), Deepling Tide (L_Ender's Cataclysm).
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
- **Particle effects** players wear with `/particles`: trails, auras, rings, spirals. Each effect
  is a list of layers in `particles.json`, using any particle the `/particle` command knows, so
  new ones need no code. Effects can be unlocked like titles.
- **Event vote**: `/event vote`. When half of the players online are bored, a random event
  starts right away (share, cooldown in `vote.json`).
- **Server level**: goals reached, bosses beaten, arena waves, bounties and challenges give the
  server points. Each level is announced and can run commands, and events can wait for a level
  (`min_server_level`), so the server grows with its players. `/progress` shows where it is.
- **`/menu`**: one chest with everything there is to do (challenge, bounties, goal, arena,
  treasure, particles, leaderboard, title). Each button runs a command as the player, so
  `menu.json` can also point to other mods' commands.
- **Chest menus**: `/particles`, `/leaderboard`, `/bounty` and `/goal` open a chest to click in
  (effects with their icon, heads of the best players, progress bars, a button to deliver). `chest_menus = false` brings back the lists in chat.
- **Daily reward**: a gift on the first login of each day, better for every day in a row (a
  week by default, then it starts over), plus a small kit on a player's very first visit.
- **Tips**: a short line in chat every 15 minutes pointing to a command. Your own tips in
  `tips.json`.
- **Wave arena**: an admin places it with `/sora arena set`, players sign up with `/arena join`
  and face waves of mobs that grow with the number of fighters. Levels after each wave, a bonus
  every five. Nobody dies in the arena: a player who falls is sent back where they were, with
  everything they carry. Waves, mobs, effects and rewards in `arena.json`.
- **Weekly tournament**: the best three of the week, by the score of the weekly summary, win a
  prize. Players who are offline get it at their next login.
- **Grave marker**: the player's name floats where they died, until they come back for their
  things or ten minutes pass.
- **Holograms**: floating text for the rules at spawn, a shop, a welcome.
- **Commands everywhere**: every event (start, end, rewards), daily reward, bounty, challenge,
  goal, arena wave and tournament prize can also run commands as the console, `{player}` being
  the player's name. That is how Sora hands out money, quests or kits from any other mod.
- **Nicknames and roles**: `/nick` shows another name in chat and in the player list (the real
  one on hover). Roles (Admin, Moderator, VIP... all editable) add a prefix and a colour, and can
  grant or take away Sora permissions. The order of role, title and name is up to you.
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
| `/particles [effect\|off]` | players | Wear a particle effect |
| `/nick <name>\|off` | players | Nickname |
| `/menu` | players | Everything there is to do |
| `/progress` | players | Level of the server |
| `/seen <player>` | players | When a player was last online |
| `/arena`, `/arena join\|leave` | players | Wave arena |
| `/tps`, `/map` | players | Server TPS, link to the web map |
| `/sora reload` | admins | Reloads texts and JSON settings |
| `/sora event start <event> [force]\|stop\|list` | admins | |
| `/sora challenge reroll`, `/sora treasure reroll`, `/sora bounty reroll` | admins | |
| `/sora goal next\|stop`, `/sora hunt start\|stop` | admins | |
| `/sora board create <ranking>\|remove\|list` | admins | Floating leaderboards |
| `/sora summary post` | admins | Posts the weekly summary now |
| `/sora particles <player> <effect>\|off` | admins | Sets a player's effect, locked or not |
| `/sora nick <player> <name>\|off` | admins | Sets a player's nickname |
| `/sora arena set\|remove\|stop` | admins | Places the arena where you stand, removes it, ends a game |
| `/sora hologram add\|edit <text>`, `/sora hologram remove` | admins | Floating text where you stand, `\|` for a new line |
| `/sora role give\|take <player> <role>`, `/sora role list\|show` | admins | Roles |

## Permissions

Each command has a node, `sora.command.<name>` (`sora.command.place` for `/places`, `sora.command.admin` for `/sora`), and admins
receive lag alerts through `sora.lag_alerts`. `sora.nick.colors` allows colours in nicknames.
Roles in `roles.json` can grant nodes (`sora.command.*`, `*`) or take them away (`-sora.command.tps`);
whatever no role mentions is left to the permission mod or the operator levels. With a permission mod such as LuckPerms, set them
there. Without one, `server.toml` sets the operator level needed for player and admin commands
(everyone and level 2 by default).

## Configuration

Every option and command is described in [docs/README.md](docs/README.md).

Everything lives in `config/sora/`:

- `server.toml`: turns each feature on or off, timings, AFK, titles, chat shortcuts...
- `discord.toml`: webhook addresses and what gets sent where.
- `events/*.json`: one file per event (duration, mobs, effects, loot, trades...).
- `events/custom/*.json`: your own events, one file each. Copy one of the shipped ones to start.
  Set `enabled` to false rather than deleting a shipped one, or it comes back at the next start.
- `challenges.json`, `bounties.json`, `goals.json`, `treasure.json`, `hunt.json`,
  `holidays.json`, `titles.json`, `particles.json`: lists of goals, rewards, dates, tiers and
  effects.
- `names.json`, `roles.json`: how names look, nickname rules, roles.
- `login.json`, `tips.json`, `tournament.json`: daily rewards, first join kit, tips, tournament prizes.
- `arena.json`, `menu.json`: arena size, waves, rewards; the buttons of /menu.
- `progress.json`, `vote.json`: points and levels of the server; event votes.
- `lang/<language>.json`: copy a key from the built-in files to change its text.

`.toml` files reload as soon as they are saved. JSON files and texts reload with `/sora reload`.
Options added by a new version of Sora are written into your existing JSON files on their own,
without changing the values you set.

Blocks placed by events (the Cursed Dungeon tower, the meteorite) only ever replace air and
plants, and are taken away when the event ends, even after a crash, unless told to stay. The
meteors break nothing unless `break_blocks` is turned on.

Loot and trades use vanilla items by default so the mod works in any pack. Items from other mods
can be added to the JSON files; an item that does not exist is skipped with a warning.

## Optional mods

Sora needs none of them. Every mod-related event, effect or item is skipped when its mod is
missing.

- **FTB Quests**: quest counts in stats, summary and title conditions.
- **BlueMap**: `/places` and a marker for the running event.
- **LuckPerms** or any permission mod using the NeoForge permission API.

## License

LGPL-3.0, see `LICENSE` (and `COPYING` for the GPL it builds on).
