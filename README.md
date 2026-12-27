# YinwuFlightBlock · 飞行方块

**v1.0.0** · [下载最新版](https://github.com/YinwuPotato/YinwuFlightBlock/releases/latest) · Java 21 · Paper / Folia · [LGPL-3.0](LICENSE)

放置飞行方块后，生存和冒险模式的玩家进入范围即可飞行，离开后自动收回。默认范围是以方块为中心、每轴向外延伸 32 格的立方体。

移植自 NeoForge 模组 [BBL-Flight-Blocks](https://github.com/benbenlaw/BBL-Flight-Blocks)。

## 安装与使用

将 `YinwuFlightBlock-1.0.0.jar` 放入服务器的 `plugins/` 目录，然后重启服务器。发布包内含 [YinwuPluginLib 1.0.3](https://github.com/YinwuPotato/YinwuPluginLib)，无需单独安装共享库。

管理员可执行 `/fb give <玩家> [数量]` 发放方块。玩家也可按下列配方合成方块，放置后右键可切换范围显示。[默认配置](src/main/resources/config.yml)。

## 功能

- 范围内玩家自动开启/关闭飞行（每 `check-interval` tick 检查一次，换维度/重进服立即重检）
- 右键方块切换「显示范围」：DUST 粒子画出范围立方体轮廓（每 `outline-interval` tick 刷新给所有已启用飞行的玩家）
- 合成配方：铁栏杆 + 烟花火箭 + 铁锭（ABA/CCC）
- 方块位置持久化到 `plugins/YinwuFlightBlock/flightblocks.yml`，重启保留
- 周期验证方块是否仍存在，处理爆炸/活塞等非玩家破坏

## 命令（权限 `yinwu.flightblock.admin`，默认 op）

```
/flightblock give <玩家> [数量]    # 发放飞行方块
/flightblock list                  # 列出所有已放置的飞行方块
/flightblock remove [世界] <x> <y> <z>   # 移除指定位置的飞行方块
/flightblock reload                # 重载配置
```

别名：`/fb`

## 配置（config.yml）

| 项 | 默认 | 说明 |
|---|---|---|
| `enabled` | `true` | 是否启用插件（false 则加载时跳过初始化） |
| `block-material` | `LIGHT_BLUE_STAINED_GLASS` | 飞行方块使用的原版材质（Bukkit 无法注册自定义方块） |
| `range` | `32` | 生效范围（格，以方块为中心的立方体，每轴 ±range） |
| `check-interval` | `20` | 飞行检查间隔（tick，20 = 1 秒） |
| `outline-interval` | `20` | 范围轮廓刷新间隔（tick，≤20 保持连续可见） |
| `outline-step` | `1` | 轮廓描边步长（调大减少粒子量） |
| `outline-particle` | `DUST` | 轮廓粒子类型（DUST 醒目，可换 END_ROD 等） |
| `outline-particle-color` | `87CEFA` | 轮廓粒子颜色（RRGGBB 十六进制，仅 DUST 生效） |
| `outline-particle-size` | `1.5` | 轮廓粒子大小（仅 DUST 生效） |
| `recipe-enabled` | `true` | 是否注册合成配方 |
| `messages.*` | 中文 | 聊天消息 |

## 已知限制

- **飞行能力是单一布尔**：若另一插件也 `setAllowFlight(true)`，本插件回收时会一并关闭（参考 mod 有同样限制）。
- **插件 jar 被永久删除后重启**：当时带飞行标记的玩家会保留飞行（标记存在玩家 NBT 上无人回收）。插件在卸载/热重载时会尽力即时回收；万一被永久删除，重装一次插件触发自愈即可。

## 从源码构建

使用 JDK 21 和 Maven 3.9，按 Paper API 1.21.8 编译。仓库内的 [父 POM](parent/pom.xml) 管理编译和打包配置。

首次构建，请先将 [YinwuPluginLib 1.0.3](https://github.com/YinwuPotato/YinwuPluginLib) 和它的父 POM 安装到本地 Maven 仓库。已有对应版本时可直接执行第二组命令。

```bash
git clone https://github.com/YinwuPotato/YinwuPluginLib.git
cd YinwuPluginLib
mvn -N -f parent/pom.xml install
mvn clean install
cd ..

git clone https://github.com/YinwuPotato/YinwuFlightBlock.git
cd YinwuFlightBlock
mvn clean package
```

生成的文件为 `target/YinwuFlightBlock-1.0.0.jar`。请使用完整 JAR，`original-` 开头的文件不包含运行库。

## 许可证

本项目采用 [GNU LGPL v3](LICENSE)。配套的 GNU GPL v3 全文见 [COPYING](COPYING)。
