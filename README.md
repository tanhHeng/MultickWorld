# MultickWorld

[![License](https://img.shields.io/badge/license-LGPL--3.0-blue?style=flat-square)](LICENSE)
![Minecraft](https://img.shields.io/badge/minecraft-1.17.x%20%7C%201.18.2%20%7C%201.19.4%20%7C%201.20.1%20%7C%201.20.4%20%7C%201.20.6%20%7C%201.21.1%20%7C%201.21.11-brightgreen?style=flat-square)
![Loader](https://img.shields.io/badge/loader-Fabric-dbd0b4?style=flat-square)
![Environment](https://img.shields.io/badge/environment-server-orange?style=flat-square)

**English** | [中文](README_zh.md)

Run several independent worlds side by side in one server JVM!

## Features

- **Independent dimensions:** every world has its own overworld, nether and end.
- **Independent tick loops:** worlds never touch each other's tick loop. Run `/tick freeze` in one world while another keeps going. Each world runs on its own thread, so MSPT is measured per world!
- **Vanilla behaviour inside a tick:** running worlds on separate threads changes nothing that happens within a tick; almost all technical and redstone mechanics work exactly as in vanilla.
- **Server-side only:** vanilla clients can join.

## Supported versions

### Tick loop provider

| Minecraft | Java | `/tick` command from |
|---|---|---|
| 1.17.x | 17+ | Carpet |
| 1.18.2 | 17+ | Carpet |
| 1.19.4 | 17+ | Carpet |
| 1.20, 1.20.1 | 17+ | Carpet |
| 1.20.3, 1.20.4 | 17+ | vanilla |
| 1.20.5, 1.20.6 | 21+ | vanilla |
| 1.21, 1.21.1 | 21+ | vanilla |
| 1.21.11 | 21+ | vanilla |

### Dependencies

All versions need Fabric Loader 0.20.1 or newer and Fabric API. Below 1.20.3, vanilla has no `/tick` command: install [Carpet](https://modrinth.com/mod/carpet) to get per-world `/tick`.

### Mod compatibility

Tested together with MultickWorld:

| Mod | Notes |
|---|---|
| Carpet, Carpet TIS Addition, Carpet Extra | See [Carpet compatibility](#carpet-compatibility). |
| ViaFabric (ViaVersion, ViaBackwards) | Players on other client versions can switch worlds. |
| FabricProxy-Lite (FabricProxy on 1.17.1 and 1.18.2) | Behind Velocity with modern forwarding. |
| Lithium, MagicLib | No known issues. |
| LuckPerms | Permissions work in every world. LuckPerms stays bound to `main`; `/lp verbose` does not follow a player into another world. |
| WorldEdit | Works in every world. |

### Carpet compatibility

- `/log` subscriptions and the tab-list HUD show the world you are in.
- `/player` fake players stay in the world where they were spawned.
- Carpet rules are global: `/carpet` in any world changes the value for all worlds, and `setDefault` writes `main`'s `carpet.conf`. The same holds for Carpet TIS Addition and Carpet Extra rules.
- Scarpet runs only in `main`.

## Commands

| Command | Permission | What it does |
|---|---|---|
| `/world create <name> [seed]` | op (level 2) | Creates a world. Without a seed, a random one is used; generator settings match `main`. |
| `/world delete <name>` | op (level 2) | Sends the players in that world back to `main`, stops and saves the world, and deletes its folder. `main` cannot be deleted. |
| `/world tp <name>` | everyone | Takes you to that world. If it is not running, it starts first; you stay where you are until it is ready. |
| `/wtp <name>` | everyone | Same as `/world tp <name>`. |
| `/world list` | everyone | Lists all worlds, whether each is running, and how many players each has. |
| `/tp [targets] <player>` | op (level 2) | Vanilla `/tp` (and `/teleport`), also when the player is in another world. See [Teleporting between worlds](#teleporting-between-worlds). |

World names use `a-z`, `0-9`, `_` and `-`, up to 32 characters. `main` is reserved.

### Teleporting between worlds

- `/tp <player>` and `/tp <targets> <player>` find the destination by name in every running world and take the targets to that player's world, dimension and position. If the name exists in your own world, `/tp` works exactly as in vanilla.
- A target can also be named while in another world: `/tp Alex Steve` works wherever the two are. This needs a player as the destination; `/tp Alex 0 64 0` only finds players in your world.
- `@A` stands for all players in all running worlds, without Carpet fake players: `/tp @A Steve`. It takes no options and works only as the targets of `/tp` with a player destination. The vanilla selectors (`@a`, `@p`, `@e`, ...) still cover only your own world.
- Only players can change worlds. If the targets include another entity or a Carpet fake player, nobody is moved. Fake players can be the destination.
- If the destination player leaves that world before a target arrives, the target stays at its last position there.

Vanilla clients do not know `@A`: the chat box shows it in red, but the command still runs. On 1.21.x, clicking a message that runs a command containing `@A` fails the client's own check; type the command instead.

## How worlds behave

**Independent between worlds:**

- tick state: `/tick` rate, freeze, step and sprint (`warp` in older Carpet);
- player data: inventory, position, health, advancements and statistics;
- save folder: `<level-name>/worlds/<name>/` is a complete vanilla save and can be opened on its own as a separate world.

**Shared between worlds:**

- ops, whitelist and bans (those of `main`); `/op`, `/ban` and similar commands work from any world;
- datapacks: every world uses the packs enabled in `main`, and `/reload` in any world reloads every running world;
- the server resource pack;
- chat: messages reach players in every world. Messages from another world arrive as system messages, so they are not signed;
- the tab list: it shows the players of all worlds.

**Starting and stopping:**

- A world starts when the first player enters it, and stops after it has been empty for 5 minutes.
- Players log in to the world they were in when they left.
- `/stop` in any world stops the whole server; every world is saved first.

## Messages and languages

- MultickWorld's messages follow each player's client language. English (`en_us`) and Simplified Chinese (`zh_cn`) are built in; other languages fall back to English. The console always uses English.
- Click a world name in a message to fill in `/world tp <name>`.
- To change the messages, edit the files in `config/multickworld/lang/`. On first start the built-in `en_us.json` and `zh_cn.json` are copied there; adding a file such as `ja_jp.json` adds a language. Keys missing from a file use the built-in text. Run `/reload` to apply your changes.
- An empty value turns that message off. Error messages cannot be turned off: an empty value there restores the built-in text.
- Updating the mod never overwrites these files. Keys added in a new version use the built-in text, but changed built-in wording does not replace your copy.
- Success messages follow the vanilla `sendCommandFeedback` gamerule, like the replies of vanilla commands.
- On 1.17–1.20.1, the notice shown at login when your last world is unavailable is always in English, because the client sends its language only after login.

## Building

```bash
./gradlew build
```

## ToDo

- [ ] Independent Carpet settings per world
- [ ] "Freeze" a world's state after its players leave, instead of stopping it
