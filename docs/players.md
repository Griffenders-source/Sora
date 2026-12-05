# Players

Titles, names, roles, particle effects, the daily reward and tips. All files are in
`config/sora/` and reload with `/sora reload`.

## Titles

`titles.json`. A title is shown before the player's name in chat and in the player list. It
goes through NeoForge's name events, not scoreboard teams, so it does not clash with other
mods. `server.toml` decides where it shows, see [config-server.md](config-server.md#titles).

| Option | Default | What it does |
|---|---|---|
| `prefix` | `"&8[{title}&8] "` | What is put before the name. `{title}` is the tier name |
| `tiers` | 7 tiers, see below | From the lowest to the highest |

Each tier:

| Option | Default | What it does |
|---|---|---|
| `id` | none | Short name used in the save. Don't change it once players have the title |
| `name` | none | Name in each language, colour codes allowed |
| `unlock` | `[]` | List of [conditions](README.md#shared-formats). Any one is enough. Empty: everyone gets it |

A player gets the highest tier whose conditions they meet. Titles only go up: once earned, a
title stays even if you make the conditions harder later. The first title a player gets is
given quietly; the next ones are announced when `announce` is on. Titles are checked at login
and every 30 seconds. `/rank` shows a player's title and what the next one needs.

Default tiers:

| Id | Name | Unlocked by |
|---|---|---|
| `newcomer` | Newcomer | everyone |
| `adventurer` | Adventurer | 5 h played or 15 advancements |
| `explorer` | Explorer | 15 h or 35 advancements |
| `veteran` | Veteran | 40 h or 60 advancements |
| `hero` | Hero | 80 h or 85 advancements |
| `champion` | Champion | 150 h or 110 advancements |
| `legend` | Legend | 300 h |

`quests` and `quest` conditions need FTB Quests.

Everyone sees the same name, so the title is always in the server language.

## Names and nicknames

`names.json`. How names are built, and the rules for `/nick`.

| Option | Default | What it does |
|---|---|---|
| `chat_format` | `"{role}{title}{name}"` | Name in chat. `{role}` is the role prefix, `{title}` the title, `{name}` the name. Colour codes allowed |
| `tab_format` | `"{role}{title}{name}"` | Name in the player list |
| `nicknames` | `true` | Allow `/nick` |
| `min_length` | `3` | Shortest nickname |
| `max_length` | `16` | Longest nickname, not counting colour codes |
| `allowed` | `"[\\p{L}\\p{N}_ .'-]+"` | Characters allowed, as a regular expression. The default allows letters, digits, `_`, space, `.`, `'` and `-` |
| `real_name_on_hover` | `true` | Hovering a nickname shows the real name |
| `nicknames_everywhere` | `true` | Sora's own messages (announcements, Discord) use the nickname too |

Nickname rules:

- Colour codes in a nickname need the `sora.nick.colors` permission.
- Nobody can take the real name or the nickname of another player.
- `/sora nick <player> <name>` lets an admin set one, colours allowed.

Commands in config files always get the real name in `{player}`, never the nickname.

## Roles

`roles.json`. Roles such as Admin, Moderator or VIP add a prefix and a colour to the name, and
can grant or take away Sora permissions. Give them with `/sora role give <player> <role>`.

| Option | Default | What it does |
|---|---|---|
| `default_role` | `""` | Role id every player has on top of their own. Empty: none |
| `roles` | admin, moderator, vip | List of roles |

Each role:

| Option | Default | What it does |
|---|---|---|
| `id` | none | Used in `/sora role give` |
| `name` | none | Name in each language |
| `prefix` | `""` | Put before the name, e.g. `"&c[Admin] "` |
| `name_color` | `""` | Colour codes for the name itself, e.g. `"&c"` |
| `priority` | `0` | When a player has several roles, the highest one is shown and decides first |
| `permissions` | `[]` | Permission nodes, see below |

Default roles:

| Id | Prefix | Priority | Permissions |
|---|---|---|---|
| `admin` | `&c[Admin] ` | 100 | `*` |
| `moderator` | `&9[Modo] ` | 50 | `sora.command.*`, `sora.lag_alerts`, `sora.nick.colors` |
| `vip` | `&6[VIP] ` | 10 | `sora.command.nick`, `sora.nick.colors` |

### Permission syntax

| Entry | Meaning |
|---|---|
| `sora.command.nick` | Grants this node |
| `sora.command.*` | Grants every node that starts with `sora.command.` |
| `*` | Grants every Sora node |
| `-sora.command.tps` | Takes this node away. `-` works with `*` patterns too |

How a node is decided:

1. The player's roles are read from the highest priority to the lowest.
2. In each role, entries are read in order. The first entry that matches decides.
3. If no role mentions the node, the permission mod (LuckPerms...) decides, or the operator
   levels from `server.toml` when there is none.

Roles only cover Sora's own nodes, listed in [commands.md](commands.md#permission-nodes). They
don't give access to vanilla or other mods' commands.

## Particle effects

`particles.json`. Effects players wear with `/particles`.

| Option | Default | What it does |
|---|---|---|
| `show_to_self` | `true` | Off: only the others see your effect, your view stays clear |
| `hide_when_sneaking` | `false` | No particles while sneaking |
| `effects` | 12 effects | Effect id to effect |

Each effect:

| Option | Default | What it does |
|---|---|---|
| `name` | none | Name in each language |
| `unlock` | `[]` | List of [conditions](README.md#shared-formats), as for titles. Empty: everyone |
| `admin_only` | `false` | Only for those who can use `/sora` |
| `required_mods` | `[]` | Mod ids. The effect is hidden unless all are installed |
| `layers` | `[]` | What is drawn, see below |
| `icon` | `""` | Item shown in the `/particles` menu. Empty: the usual one for shipped effects, a firework star otherwise |

Admins can wear every effect. Nobody sees particles on spectators or invisible players.

Each layer:

| Option | Default | What it does |
|---|---|---|
| `particle` | `"minecraft:flame"` | Same syntax as the `/particle` command, e.g. `minecraft:dust{color:[1.0,0.2,0.2],scale:1.0}` |
| `shape` | `"aura"` | `aura`: a cloud at one point. `trail`: the same, only while moving. `ring`: a circle. `helix`: a spiral |
| `every_ticks` | `2` | Drawn every this many ticks (20 ticks is one second) |
| `count` | `1` | Particles at each point |
| `height` | `1.0` | Height above the feet |
| `spread` | `0` | Random offset sideways |
| `spread_y` | `0` | Random offset upwards |
| `speed` | `0` | Speed of the particles |
| `radius` | `0.6` | Ring and helix: radius |
| `points` | `8` | Ring and helix: points around |
| `spin` | `6` | Ring and helix: degrees turned each tick |
| `rise` | `2.0` | Helix: how high it climbs |
| `turns` | `1.5` | Helix: how many times it goes around |

Default effects:

| Id | Shape | Unlocked by |
|---|---|---|
| `flames` | trail | everyone |
| `cherry` | trail | everyone |
| `hearts` | aura | everyone |
| `music` | aura | everyone |
| `snow` | aura | everyone |
| `enchanted` | aura | 10 h played |
| `halo` | ring | 25 h |
| `souls` | helix | 50 h |
| `witchcraft` | helix and aura | 60 advancements |
| `totem` | ring and aura | 150 h |
| `golden_leaves` | trail | everyone, needs the Aether |
| `aether_portal` | helix | 20 h, needs the Aether |

## Daily reward and first join kit

`login.json`.

| Option | Default | What it does |
|---|---|---|
| `daily_reward` | `true` | A gift on the first login of each day |
| `days` | 7 days, see below | Day 1, day 2... of a streak |
| `loop` | `true` | After the last day: true starts the list over, false gives the last day again and again |
| `grace_days` | `0` | Days a player can miss without losing the streak |
| `first_join_kit` | `true` | A kit on a player's very first visit |
| `kit` | 16 bread, 16 torches, 8 oak logs | List of [items](README.md#shared-formats) |

Each day:

| Option | Default | What it does |
|---|---|---|
| `items` | `[]` | Items, all given |
| `random` | `[]` | [Rolls](README.md#shared-formats) given on top |
| `xp_levels` | `0` | Levels |
| `commands` | `[]` | Run by the console, `{player}` being their name |

Default days: 8 bread and 1 level, 4 iron ingots and 1 level, 8 bottles o' enchanting and 2
levels, 8 golden carrots and 2 levels, 6 emeralds and 2 levels, 1 diamond and 3 levels, then 5
levels and one roll from the good pool.

Days follow the server's calendar date.

## Tips

`tips.json`. A short line in chat now and then, when someone is online.

| Option | Default | What it does |
|---|---|---|
| `enabled` | `true` | Send tips |
| `every_minutes` | `15` | Time between two tips |
| `random` | `false` | Off: in the order of the list |
| `tips` | 8 tips | Each tip is a text in each language |

The line around the tip is the text key `sora.tip`.

## Example

`roles.json` with a builder role that may use colours but not `/tps`:

```json
{
  "default_role": "",
  "roles": [
    {
      "id": "admin",
      "name": { "en_us": "&cAdmin" },
      "prefix": "&c[Admin] ",
      "name_color": "&c",
      "priority": 100,
      "permissions": ["*"]
    },
    {
      "id": "builder",
      "name": { "en_us": "&aBuilder" },
      "prefix": "&a[Builder] ",
      "name_color": "&a",
      "priority": 20,
      "permissions": ["sora.nick.colors", "-sora.command.tps"]
    }
  ]
}
```
