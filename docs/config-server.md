# server.toml and discord.toml

Both files are in `config/sora/`. They reload as soon as they are saved, except where noted.

## server.toml

### [general]

| Option | Default | What it does |
|---|---|---|
| `language` | `"en_us"` | Language of server-wide messages and of the console, e.g. `en_us` or `fr_fr` |
| `use_client_language` | `true` | Answer each player in the language of their game when Sora has it |

### [stats]

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Track playtime, deaths, advancements and sessions for every player |

### [commands]

Turning a command on or off applies after a restart or `/reload`.

| Option | Default | What it does |
|---|---|---|
| `stats` | `true` | `/stats` |
| `leaderboard` | `true` | `/leaderboard` |
| `seen` | `true` | `/seen <player>` |
| `leaderboard_size` | `5` | Players shown by `/leaderboard`, 1 to 20 |
| `tps` | `true` | `/tps` |
| `map` | `true` | `/map` |
| `map_url` | `""` | Web map address shown by `/map` (BlueMap, Dynmap, squaremap...). Empty: `/map` says there is no map |
| `player_level` | `0` | Operator level needed for player commands when no permission mod is installed. 0 is everyone |
| `admin_level` | `2` | Operator level needed for `/sora` and to receive lag alerts |

### [events]

See [events.md](events.md) for how an event is picked.

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Start events at random. Admins can still start one with `/sora event start` |
| `min_pause_minutes` | `120` | Shortest pause after an event before the next one can start |
| `max_pause_minutes` | `240` | Longest pause. The pause is picked at random between the two |
| `min_online_minutes` | `15` | Someone must have been online this long before an event starts |
| `average_wait_minutes` | `20` | Once everything else is ready, average wait before the event starts |
| `boss_bar` | `true` | Show a boss bar with the time left |
| `sound` | `true` | Play a sound when an event starts |
| `requirements` | `true` | Each event waits for its `min_players`, `min_world_days` and `min_server_level`. Off: any event can happen from the first day, with one player |

### [challenge]

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Daily challenge, list in `challenges.json` |

### [treasure]

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Weekly treasure, settings in `treasure.json` |

### [titles]

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Titles before player names, tiers in `titles.json` |
| `in_chat` | `true` | Show the title in chat, death messages and the like |
| `in_tab_list` | `true` | Show the title in the player list |
| `announce` | `true` | Tell everyone when a player reaches a new title |

### [summary]

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Weekly summary, in game and on Discord |
| `day` | `"SUNDAY"` | `MONDAY` to `SUNDAY` |
| `hour` | `20` | Hour of the day, server time, 0 to 23 |
| `show_on_join` | `true` | Players who missed it see it at their next login, for a week |
| `score_per_hour` | `1.0` | Points per hour played, used to pick the player of the week and the [tournament](community.md#tournament) winners |
| `score_per_quest` | `2.0` | Points per FTB quest completed |
| `score_per_advancement` | `1.0` | Points per advancement |
| `score_per_challenge` | `3.0` | Points per daily challenge done |
| `score_per_treasure` | `5.0` | Points per weekly treasure found |

If the server was down at the time of the summary, it is posted at the next start.

### [welcome]

Texts can be changed in `config/sora/lang/`.

| Option | Default | What it does |
|---|---|---|
| `first_join` | `true` | Private message on a player's very first visit |
| `returning` | `true` | Private message on the following visits |
| `announce_new_players` | `true` | Tell the others when someone joins for the first time |

### [players]

| Option | Default | What it does |
|---|---|---|
| `death_position` | `true` | Send players the position where they died, privately |
| `grave_marker_minutes` | `10` | The player's name floats where they died, for this many minutes or until they come back for their things. 0: never |
| `anniversary` | `true` | Celebrate each year since a player first joined |

### [afk]

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Mark players as AFK |
| `minutes` | `5` | Minutes without looking around, chatting or using a command, 1 to 120 |
| `tab_tag` | `true` | Show `[AFK]` in the player list |
| `pause_playtime` | `true` | AFK time does not count as playtime |
| `announce` | `false` | Tell everyone when a player goes AFK and comes back |

### [chat_commands]

Chat shortcuts like `!stats` for players used to a Discord bot. The message is not shown in
chat and the command runs with the player's own permissions.

| Option | Default | What it does |
|---|---|---|
| `enabled` | `false` | Turn the shortcuts on |
| `aliases` | see below | `"!shortcut=command"`. Whatever the player types after the shortcut is passed on. `@help` as the command lists the shortcuts |

Default aliases: `!help=@help`, `!stats=stats`, `!leaderboard=leaderboard`, `!tps=tps`,
`!map=map`, `!event=event`, `!challenge=challenge`, `!treasure=treasure`, `!rank=rank`,
`!places=places list`.

### [map_markers]

Markers on BlueMap, when it is installed.

| Option | Default | What it does |
|---|---|---|
| `places` | `true` | `/places add\|remove\|list` to mark places on the map |
| `events` | `true` | Show where the current event is (merchant, cursed dungeon...) |

### [goals]

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Community goals, list in `goals.json` |
| `boss_bar` | `true` | Show the progress in a boss bar |

### [boards]

Floating leaderboards placed with `/sora board`.

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Keep the boards updated |
| `update_seconds` | `60` | Time between two updates, 10 to 3600 |
| `size` | `10` | Players shown on each board, 1 to 20 |

### [holidays], [bounties], [hunt], [particles]

Each has one option, `enabled`, `true` by default. Their settings are in `holidays.json`,
`bounties.json`, `hunt.json` and `particles.json`.

### chest_menus

| Option | Default | What it does |
|---|---|---|
| `chest_menus` | `true` | `/particles`, `/leaderboard`, `/bounty` and `/goal` open a chest to click in. Off: a list in chat |

This option is at the top level of the file, outside any section.

### [lag_alert]

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Warn admins in game and on Discord when the server can't keep up |
| `tps_threshold` | `15.0` | An alert is sent below this TPS |
| `recovery_tps` | `18.0` | Back to normal above this TPS |
| `check_interval_seconds` | `60` | Time between two checks, 10 to 3600 |
| `checks_before_alert` | `2` | Low checks in a row before alerting, so a single spike is ignored |

In game, the alert goes to players with the `sora.lag_alerts` permission.

### Example

```toml
[events]
	enabled = true
	min_pause_minutes = 60
	max_pause_minutes = 180
	requirements = true

[afk]
	minutes = 10
	announce = true
```

## discord.toml

Sora talks to Discord through webhooks: no bot to host. In Discord, open the channel settings,
then Integrations, then Webhooks, create one and copy its address.

| Option | Default | What it does |
|---|---|---|
| `enabled` | `false` | Turn the Discord relay on |
| `chat_webhook` | `""` | Webhook for the in-game chat |
| `events_webhook` | `""` | Webhook for everything else (joins, deaths, advancements...). Empty: uses `chat_webhook` |
| `language` | `"en_us"` | Language of the messages sent to Discord |
| `server_name` | `"Minecraft server"` | Name used in the messages |
| `server_address` | `""` | Shown in the start message and the status message. Empty: not shown |
| `avatar_url` | `"https://minotar.net/helm/{uuid}/64.png"` | Player head image for chat messages and player cards. `{uuid}` and `{name}` are replaced |
| `player_heads` | `true` | Show joins, leaves, deaths and advancements in a small card with the player's head |

### [relay]

What is sent. All `true` by default.

| Option | What it sends |
|---|---|
| `chat` | Chat messages |
| `join_leave` | Joins and leaves |
| `deaths` | Deaths |
| `advancements` | Advancements |
| `server_start_stop` | Server start and stop |
| `lag_alerts` | Lag alerts |
| `events` | Events, daily challenge, treasure hunt and anniversaries |
| `titles` | New titles |
| `weekly_summary` | The weekly summary |

### [status_message]

A message kept up to date with the players online and the TPS.

| Option | Default | What it does |
|---|---|---|
| `enabled` | `false` | Turn the status message on |
| `webhook` | `""` | Webhook for it. Empty: uses `events_webhook` |
| `update_interval_seconds` | `60` | Time between two updates, 30 to 3600 |

### Example

```toml
enabled = true
chat_webhook = "https://discord.com/api/webhooks/..."
events_webhook = ""
server_name = "My server"
server_address = "play.example.net"

[relay]
	chat = true
	deaths = false
```
