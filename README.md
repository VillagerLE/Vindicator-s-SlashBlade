# Vindicator's Slash Blade

让任意生物真正会「用」拔刀剑（SlashBlade: Resharped）。原版里怪物拿刀只会平砍，这个模组把拔刀剑的战斗系统接进怪物 AI——连段、剑技、空中连段、瞬步、以及 6 级解锁的召唤剑（螺旋剑 + 追踪飞剑），同时保证它们不会误伤队友。

## 前置依赖

| 模组 | 版本 |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.228+ |
| SlashBlade: Resharped | 2.2.2-1.21.1+ |
| SBR Core | 1.7.1+ |
| playerAnimator | 2.0.4+1.21.1+ |

客户端和服务端都要装。

## 快速开始

配置文件在 `config/vindicators_slash_blade/vindicators_slash_blade-common.toml`（服务端配置）：

```toml
bladePickupRadius = 10.0  # 主动捡刀半径，0 关闭
pickupBladeEmptyHanded = true  # 空手捡刀
replaceWeaponWithBlade = false  # 丢出原武器换刀
bladeDropChance = 0.0
showEnderParticles = true
usePlayerAnimator = true   # 是否播放刀剑动作动画（低配机器可关）
```

首次进世界后，在 `config/vindicators_slash_blade/` 编辑 `blade_pool.json` 和 `born_with_blade.json`，用 `/reload` 重载。旧 TOML 的出生白名单和概率仅用于初始化。捡到的刀按原版拾取装备处理。

## 等级（1–6）

| 等级 | 大致能力 |
|---|---|
| 1 | 基础连段 |
| 2 | + 强力 |
| 3 | + 迅冲斩、跃升斩跳 |
| 4 | + 剑技、虚无刀界、瞬步三连 |
| 5 | + Just 剑技 |
| 6 | + 幻影刀（螺旋剑环绕 + 飞剑追踪） |

## 主要特性

- 在 `born_with_blade.json` 的每组 `mobs` 下填写 `AI_level`（1–6），卫道士默认 6，警卫默认 4。
- [出生佩刀和地面拾取](出生佩刀配置.md)。支持指定刀、两层权重、原版及模组附魔。默认卫道士用 `rin`，村民守卫用 `ren`。
- 用 `/vsb bladeid`、`/vsb blades` 查刀，`/vsb enchants` 复制附魔配置。
- 友军保护：范围剑气、召唤剑都不会误伤队友；对玩家友好的中立生物也不会打玩家。
- 完整动作动画（playerAnimator），支持人形 / 灾厄村民 / 村民三类原版模型，其他模型自动禁用动画以免冲突。
- 怪物用刀不耗耐久。

完整说明见 [docs/modrinth-description.zh.md](docs/modrinth-description.zh.md)（中文）与 [docs/modrinth-description.en.md](docs/modrinth-description.en.md)（英文）。

## 构建

需要 JDK 21：

```bash
./gradlew build
```

产物在 `build/libs/`。

## 许可

MIT
