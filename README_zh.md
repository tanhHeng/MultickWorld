# MultickWorld

[![License](https://img.shields.io/badge/license-LGPL--3.0-blue?style=flat-square)](LICENSE)
![Minecraft](https://img.shields.io/badge/minecraft-1.17.x%20%7C%201.18.2%20%7C%201.19.4%20%7C%201.20.1%20%7C%201.20.4%20%7C%201.20.6%20%7C%201.21.1%20%7C%201.21.11-brightgreen?style=flat-square)
![Loader](https://img.shields.io/badge/loader-Fabric-dbd0b4?style=flat-square)
![Environment](https://img.shields.io/badge/environment-server-orange?style=flat-square)

[English](README.md) | **中文**

在同一个服务器 JVM 中同时运行多个互相独立的世界！

## 功能

- **相互独立的维度：** 每个世界都有自己的主世界、下界和末地。
- **相互独立的 tick 循环：** 每个世界的 tick 循环互不影响——你可以在一个世界中`/tick freeze`，而另一个世界照常运行；并且世界与世界之间线程独立，MSPT 独立计算！
- **不修改原版的刻内行为：** 多线程世界计算不会影响刻内的任何事件，几乎所有生电、红石机制都与原版一致。
- **仅服务端安装即可：** 原版客户端即可加入。

## 支持的版本

### tick 循环依赖

| Minecraft | Java | `/tick` 指令来自 |
|---|---|---|
| 1.17.x | 17+ | Carpet |
| 1.18.2 | 17+ | Carpet |
| 1.19.4 | 17+ | Carpet |
| 1.20、1.20.1 | 17+ | Carpet |
| 1.20.3、1.20.4 | 17+ | 原版 |
| 1.20.5、1.20.6 | 21+ | 原版 |
| 1.21、1.21.1 | 21+ | 原版 |
| 1.21.11 | 21+ | 原版 |

### 依赖说明

所有版本都需要 Fabric Loader 0.20.1 或更新版本，及 Fabric API。1.20.3 以下的原版没有 `/tick` 命令，需要安装 [Carpet](https://modrinth.com/mod/carpet) 才能按世界使用 `/tick`。

### 模组兼容性

以下模组已与 MultickWorld 一起测试：

| 模组 | 说明 |
|---|---|
| Carpet、Carpet TIS Addition、Carpet Extra | 见 [Carpet 兼容性](#carpet-兼容性)。 |
| ViaFabric（ViaVersion、ViaBackwards） | 其他版本的客户端也可以切换世界。 |
| FabricProxy-Lite（1.17.1 和 1.18.2 上为 FabricProxy） | 配合 Velocity 的 modern 转发使用。 |
| Lithium、MagicLib | 没有已知问题。 |
| LuckPerms | 权限在所有世界都有效。LuckPerms 始终绑定在 `main` 上；`/lp verbose` 不会跟随玩家进入其他世界。 |
| WorldEdit | 在所有世界都可以使用。 |

### Carpet 兼容性

- `/log` 订阅和 Tab 列表上的 HUD 显示你所在世界的数据。
- `/player` 召唤的假人留在召唤它的那个世界。
- Carpet 规则是全局的：在任何世界执行 `/carpet` 都会改变所有世界的值，`setDefault` 写入 `main` 的 `carpet.conf`。Carpet TIS Addition 和 Carpet Extra 的规则也一样。
- Scarpet 只在 `main` 中运行。

## 命令

| 命令 | 权限 | 作用 |
|---|---|---|
| `/world create <名称> [种子]` | OP（2 级） | 创建世界。不填种子时随机生成；世界生成设置与 `main` 一致。 |
| `/world delete <名称>` | OP（2 级） | 把该世界里的玩家送回 `main`，停止并保存该世界，并删除该世界的目录。`main` 不能删除。 |
| `/world tp <名称>` | 所有人 | 前往该世界。世界未运行时会先启动，启动完成前你将留在原地。 |
| `/wtp <名称>` | 所有人 | 同 `/world tp <名称>`。 |
| `/world list` | 所有人 | 列出所有世界、是否在运行，以及各有多少玩家。 |
| `/tp [目标] <玩家>` | OP（2 级） | 原版 `/tp`（及 `/teleport`），玩家在其他世界时也可以使用。见[跨世界传送](#跨世界传送)。 |

世界名只能使用 `a-z`、`0-9`、`_` 和 `-`，最长 32 个字符。`main` 为保留名称。

### 跨世界传送

- `/tp <玩家>` 和 `/tp <目标> <玩家>` 会在所有正在运行的世界中按名字查找目的地玩家，并把目标传送到该玩家所在的世界、维度和位置。你所在的世界里有这个名字的玩家时，`/tp` 与原版完全一致。
- 目标玩家在其他世界时，也可以直接写名字：无论两人在哪个世界，`/tp Alex Steve` 都有效。此时目的地必须是玩家；`/tp Alex 0 64 0` 只能找到你所在世界的玩家。
- `@A` 表示所有正在运行的世界中的全部玩家，不含 Carpet 假人，例如 `/tp @A Steve`。它不支持选项，只能作为 `/tp` 的目标使用，且目的地必须是玩家。原版选择器（`@a`、`@p`、`@e` 等）仍然只作用于你所在的世界。
- 只有玩家才能切换世界。目标中包含其他实体或 Carpet 假人时，所有目标都不会移动。假人可以作为目的地。
- 如果目的地玩家在目标到达前离开了那个世界，目标会停留在自己上次在那里的位置。

## 世界的行为

**世界之间独立的：**

- tick 状态：`/tick` 的速率、冻结、步进和加速（旧版 Carpet 中为 `warp`）；
- 玩家数据：物品栏、位置、生命值、进度和统计信息；
- 存档目录：`<level-name>/worlds/<名称>/` 是一份完整的原版存档，可直接作为独立的世界读取。

**世界之间共享的：**

- OP、白名单和封禁列表（都使用 `main` 的）；在任何世界都可以执行 `/op`、`/ban` 等命令；
- 数据包：所有世界都使用 `main` 启用的数据包，在任何世界执行 `/reload` 都会重载所有正在运行的世界；
- 服务器资源包；
- 聊天：消息会发给所有世界的玩家。来自其他世界的消息以系统消息显示，因此不带签名；
- Tab 列表：显示所有世界的玩家。

**启动与停止：**

- 第一个玩家进入时，世界才会启动；世界里没有玩家 5 分钟后自动停止。
- 玩家登录时，回到上次离开时所在的世界。
- 在任何世界执行 `/stop` 都会停止整个服务器，停止前所有世界都会保存。

## 消息与语言

- MultickWorld 的消息跟随每个玩家的客户端语言。内置英文（`en_us`）和简体中文（`zh_cn`），其他语言显示英文。控制台始终使用英文。
- 点击消息中的世界名，可以把 `/world tp <名称>` 填入聊天框。
- 修改消息内容：编辑 `config/multickworld/lang/` 中的文件。首次启动时，内置的 `en_us.json` 和 `zh_cn.json` 会复制到这里；放入新文件（如 `ja_jp.json`）即可添加一种语言。文件中没有的键使用内置文本。修改后执行 `/reload` 生效。
- 值为空字符串时，不发送这条消息。错误提示不能关闭：值为空时恢复为内置文本。
- 更新模组不会覆盖这些文件。新版本增加的键使用内置文本，但内置文本的措辞修改不会同步到你的文件中。
- 成功提示与原版命令的反馈一样，受原版游戏规则 `sendCommandFeedback` 控制。
- 在 1.17–1.20.1 中，上次所在世界不可用时登录显示的提示始终为英文，因为客户端在登录之后才发送语言设置。

## 构建

```bash
./gradlew build
```

## ToDo

- [ ] 世界之间的 Carpet 设置相互独立
- [ ] 玩家离开后“冻结”世界状态，而不是直接停止