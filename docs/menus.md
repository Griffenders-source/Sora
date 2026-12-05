# Menus

Sora's menus are vanilla chests, so players need nothing installed. Items in them can't be
taken: a click runs the button.

## /menu

`menu.json`. One chest with everything there is to do. Each button runs a command as the player
who clicks, so a button can open another Sora menu or run a command from another mod.

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Off: `/menu` is hidden |
| `title` | "What to do?" | Title of the chest, in each language |
| `rows` | `3` | Rows of the chest, 1 to 6 |
| `buttons` | 9 buttons, see below | The buttons |

Each button:

| Option | Default | What it does |
|---|---|---|
| `slot` | `0` | Place in the chest, see below |
| `icon` | `"minecraft:paper"` | Item shown. An unknown item shows as paper |
| `name` | none | Name in each language, colour codes allowed |
| `description` | `{}` | Grey line under the name, in each language |
| `command` | none | Command without the slash, run as the player who clicks |

Slots are counted from 0, left to right, top to bottom. The first row is 0 to 8, the second 9
to 17, the third 18 to 26, and so on. A slot outside the chest is ignored.

The command runs with the player's own permissions, like if they had typed it. A player who
can't use the command gets the usual error. The chest closes first, so a command that answers
in chat can be read; a command that opens another menu replaces it.

Default buttons:

| Slot | Icon | Command |
|---|---|---|
| 10 | clock | `challenge` |
| 11 | paper | `bounty` |
| 12 | beacon | `goal` |
| 13 | iron sword | `arena join` |
| 14 | map | `treasure` |
| 15 | firework star | `particles` |
| 16 | player head | `leaderboard` |
| 21 | name tag | `rank` |
| 23 | bottle o' enchanting | `progress` |

`/menu` needs the `sora.command.menu` permission.

## Chest menus

With `chest_menus = true` in `server.toml` (the default), these commands open a chest instead of
writing a list in chat:

| Command | What the chest shows |
|---|---|
| `/particles` | Every effect with its icon. Click to wear it, the barrier to take it off. Locked effects say what unlocks them. Arrows turn the page when there are many |
| `/leaderboard` | The heads of the best players, and one button per ranking on the bottom row. `/leaderboard <ranking>` still writes the list in chat |
| `/bounty` | One sheet per contract of the week, with a progress bar. With no contract this week, the answer comes in chat |
| `/goal` | The current goal with its progress, and a hopper button to deliver items for deliver goals |

With `chest_menus = false`, the same commands write their list in chat. The console always gets
the list.

## Example

`menu.json` with two rows, a button for another mod's command and one for the hunt:

```json
{
  "enabled": true,
  "title": { "en_us": "&8Server menu" },
  "rows": 2,
  "buttons": [
    {
      "slot": 0,
      "icon": "minecraft:clock",
      "name": { "en_us": "&eChallenge of the day" },
      "description": { "en_us": "A new one every day" },
      "command": "challenge"
    },
    {
      "slot": 1,
      "icon": "minecraft:compass",
      "name": { "en_us": "&eTreasure hunt" },
      "command": "hunt"
    },
    {
      "slot": 8,
      "icon": "minecraft:ender_pearl",
      "name": { "en_us": "&bSpawn" },
      "description": { "en_us": "Back to spawn" },
      "command": "spawn"
    }
  ]
}
```

`spawn` stands for the command of the mod that handles it on your server.
