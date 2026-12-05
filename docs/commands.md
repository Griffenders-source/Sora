# Commands and permissions

## Player commands

| Command | Node | What it does |
|---|---|---|
| `/stats [player]` | `sora.command.stats` | Playtime, deaths, advancements, sessions and first visit of a player |
| `/seen <player>` | `sora.command.seen` | When a player was last online |
| `/leaderboard [ranking]` | `sora.command.leaderboard` | Top players. Rankings: `playtime`, `deaths`, `advancements`, `sessions`, `quests` (FTB Quests). Without a ranking, opens the chest menu |
| `/rank [player]` | `sora.command.rank` | Current title and what the next one needs |
| `/tps` | `sora.command.tps` | Server TPS and tick time |
| `/map` | `sora.command.map` | Link to the web map set in `map_url` |
| `/event` | `sora.command.event` | The running event, time left and where it is |
| `/event vote` | `sora.command.event` | Vote for a random event now |
| `/challenge` | `sora.command.challenge` | Today's challenge and your progress |
| `/treasure` | `sora.command.treasure` | Clue to this week's treasure |
| `/goal` | `sora.command.goal` | The community goal |
| `/goal deposit` | `sora.command.goal` | Give matching items from your inventory to the goal |
| `/bounty` | `sora.command.bounty` | This week's bounties and your progress |
| `/hunt` | `sora.command.hunt` | Clue to the next chest of the hunt |
| `/summary` | `sora.command.summary` | Last weekly summary |
| `/particles` | `sora.command.particles` | List or chest of particle effects |
| `/particles <effect>` | `sora.command.particles` | Wear an effect |
| `/particles off` | `sora.command.particles` | Take it off |
| `/nick <name>` | `sora.command.nick` | Set a nickname. Colours need `sora.nick.colors` |
| `/nick off` | `sora.command.nick` | Remove it |
| `/menu` | `sora.command.menu` | The main menu. Hidden when `menu.json` has `enabled` false |
| `/progress` | `sora.command.progress` | Level of the server |
| `/arena` | `sora.command.arena` | State of the arena and the record |
| `/arena join` | `sora.command.arena` | Sign up for the next game |
| `/arena leave` | `sora.command.arena` | Leave the game, sent back where you were |
| `/places add <name>` | `sora.command.place` | Mark where you stand on BlueMap, 40 characters at most |
| `/places remove <name>` | `sora.command.place` | Remove a place. Only your own, unless you have `sora.command.admin` |
| `/places list` | `sora.command.place` | List the places |

`/stats`, `/seen`, `/leaderboard`, `/tps` and `/map` can be turned off in the `[commands]`
section of `server.toml`. `/places` only exists when BlueMap is installed.

## Admin commands

All of them need `sora.command.admin`.

| Command | What it does |
|---|---|
| `/sora` | Shows Sora's version |
| `/sora reload` | Reloads the texts and every JSON file |
| `/sora event list` | Lists the events and whether they are on |
| `/sora event start <event>` | Starts an event now, if its requirements are met |
| `/sora event start <event> force` | Starts it without checking players, world age, server level or dusk |
| `/sora event stop` | Ends the running event |
| `/sora challenge reroll` | Draws another daily challenge |
| `/sora bounty reroll` | Draws a new set of bounties |
| `/sora treasure reroll` | Hides a new weekly treasure |
| `/sora goal next` | Drops the current goal without rewards and starts another |
| `/sora goal stop` | Ends the current goal without rewards |
| `/sora hunt start` | Starts a treasure hunt, replacing one already running |
| `/sora hunt stop` | Ends the hunt and removes its chest |
| `/sora board create <ranking>` | Places a floating leaderboard where you stand |
| `/sora board remove` | Removes the closest board within 5 blocks |
| `/sora board list` | Lists the boards |
| `/sora hologram add <text>` | Places floating text at your eye height. `\|` for a new line |
| `/sora hologram edit <text>` | Changes the closest hologram within 5 blocks |
| `/sora hologram remove` | Removes the closest hologram within 5 blocks |
| `/sora summary post` | Posts the weekly summary now, gives the tournament prizes and starts a new week |
| `/sora particles <player> <effect>` | Sets a player's effect, locked or not |
| `/sora particles <player> off` | Takes it off |
| `/sora nick <player> <name>` | Sets a player's nickname, colours allowed |
| `/sora nick <player> off` | Removes it |
| `/sora arena set` | Places the arena where you stand |
| `/sora arena remove` | Removes the arena |
| `/sora arena stop` | Ends the game in progress |
| `/sora role list` | Lists the roles |
| `/sora role give <player> <role>` | Gives a role |
| `/sora role take <player> <role>` | Takes a role away |
| `/sora role show <player>` | Shows a player's roles |

## Permission nodes

| Node | Default |
|---|---|
| `sora.command.stats` | player level |
| `sora.command.seen` | player level |
| `sora.command.leaderboard` | player level |
| `sora.command.rank` | player level |
| `sora.command.tps` | player level |
| `sora.command.map` | player level |
| `sora.command.event` | player level |
| `sora.command.challenge` | player level |
| `sora.command.treasure` | player level |
| `sora.command.goal` | player level |
| `sora.command.bounty` | player level |
| `sora.command.hunt` | player level |
| `sora.command.summary` | player level |
| `sora.command.particles` | player level |
| `sora.command.nick` | player level |
| `sora.command.menu` | player level |
| `sora.command.progress` | player level |
| `sora.command.arena` | player level |
| `sora.command.place` | player level |
| `sora.command.admin` | admin level |
| `sora.nick.colors` | admin level |
| `sora.lag_alerts` | admin level |

`sora.lag_alerts` receives lag alerts in game. `sora.command.admin` also lets a player wear every
particle effect and remove anyone's place.

### Who decides

For each node, in this order:

1. **Roles** from `roles.json`, if one of the player's roles mentions the node. See
   [players.md](players.md#roles).
2. **A permission mod** such as LuckPerms, through the NeoForge permission API. Set the nodes
   there like any other.
3. **Operator levels** from `server.toml`: `player_level` (0, everyone, by default) and
   `admin_level` (2 by default).

The console, command blocks and functions pass every node. Commands that act on the one who
runs them (`/arena join`, `/sora arena set`...) still need a player.

A player's command list is updated as soon as they get or lose a role.

## Example

A helper role in `roles.json` that gets every command except `/sora`, and the lag alerts:

```json
{
  "id": "helper",
  "name": { "en_us": "&2Helper" },
  "prefix": "&2[Helper] ",
  "name_color": "&2",
  "priority": 30,
  "permissions": ["-sora.command.admin", "sora.command.*", "sora.lag_alerts"]
}
```

The `-sora.command.admin` entry comes first: the first entry that matches decides, and
`sora.command.*` would match it too.

With LuckPerms instead: `/lp group helper permission set sora.command.* true`, then
`/lp group helper permission set sora.command.admin false`.
