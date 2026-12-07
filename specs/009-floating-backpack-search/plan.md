# Implementation Plan: 浮动背包搜索的中英文与拼音兼容

**Branch**: `009-floating-backpack-search` | **Date**: 2026-11-24 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/009-floating-backpack-search/spec.md`

## Summary

装有 MCFloatingBackpack（v0.2.0 起，接口版本 1）时，本模组在 `FMLClientSetupEvent` 里用模组 id `mcbilingual` 向它注册一个搜索词提供者。提供者每次被问到一个物品，先过 008 的门禁（`mcfloatingbackpack` 为 Full、未失败、没有让位模组），再直接返回 `ItemSearchIndex` 里已有的词（中文名、英文名、全拼、首字母）。不新建名字表，不自己缓存。

对方按"物品 + 组件"缓存答案，所以本模组的 `compatModes` 里该 id 的有效状态变化时，用同一模组 id 重新注册一次，使对方丢弃旧缓存，改配置无需 F3+T。为此给 `CompatConfig` 加一个很小的"配置已应用"监听点。

对方模组通过它在 GitHub Release 发布的 jar 引用：Gradle 里一个只放行该坐标的 Ivy 仓库，`compileOnly` 加 `localRuntime`，版本号放 `gradle.properties`。不改 MCFloatingBackpack 一行代码。

## Technical Context

**Language/Version**: Java 21，Minecraft 1.21.1，NeoForge 21.1.251。发布范围保持 `[21.1.251,)`。

**Primary Dependencies**: 已有的 `ItemSearchIndex`、`CompatConfig`、`CompatGate`、`IntegrationGuard`、`LoadReport`、`RivalMods`。新增一个**仅编译与开发运行期**依赖：`pnnh:mcfloatingbackpack:0.2.0`（GitHub Release 附件 `mcfloatingbackpack-0.2.0.jar`）。不新增运行期依赖，不打包进发布 jar。

**Storage**: 无。内存里多一个 `volatile boolean`：上一次注册时接入是否启用。

**Testing**: JUnit 5，不启动游戏。纯逻辑（取词、版本判断、状态变化判断）与源码文本检查（包隔离）。玩家可见的部分用 `./gradlew runClient` 验证，见 [quickstart.md](quickstart.md)。

**Target Platform**: Minecraft 1.21.1 客户端。专用服务器不加载本模组。

**Project Type**: 客户端模组

**Performance Goals**: 提供者每次调用只做一次门禁判断（读 volatile 快照）和一次哈希表查找，直接返回已建好的不可变列表，无分配、无锁、无 I/O。联合背包"全部"标签约 6700 格的搜索由对方按物品缓存，同一种物品只真正调用一次。

**Constraints**: 宪法 VI：第三方模组不得成为启动条件；接入失败只跳过并记日志。引用对方类型的代码只在 `integration/mcfloatingbackpack/` 内，且只在 `ModList` 确认已加载后才被触达。不访问对方内部成员，只用 `BackpackSearchApi` 与 `SearchTermsProvider`。

**Scale/Scope**: 一个新集成包（3 个类）、对 `CompatConfig` 与 `MCBilingual` 各一处小改、构建与文档更新。

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原则 | 结果 |
| --- | --- |
| I. Client Only | 通过。提供者只在客户端注册；不改协议、世界数据或服务端规则。 |
| II. Game Language Packs Outside | 通过。不新增语言包，不拷贝对方源码；对方 jar 只在开发期出现，不进发布包。 |
| III. Own the Behavior | 通过。与 PolyglotTooltip、Language Reload 无关；它们存在时本模组整体让位，构造函数在注册监听前就返回，不会注册提供者。 |
| IV. Two Languages Until Expanded | 通过。只提供 `zh_cn` 与 `en_us` 的名字和拼音。新增 `mcfloatingbackpack` 这个集成由本 spec 明确授权。 |
| V. Verify in a Client Session | 通过（待做）。拼音取词有不启动游戏的单测；玩家可见的搜索、联合背包"全部"标签、改配置立即生效，在 `runClient` 里验证后才算完成。 |
| VI. Vanilla First, Third-Party Optional | 通过。对方只是 `compileOnly`/`localRuntime`；`neoforge.mods.toml` 里若声明，写可选且 `[0,)`；缺失、版本过旧、注册异常都只跳过并记带模组 id 的日志。 |
| Additional Constraints: Pinyin is search text only | 通过。拼音只经由背包的搜索词出现，不进入任何显示文字。 |

设计完成后复核（Phase 1 之后）：无变化，全部通过。无需 Complexity Tracking。

## Project Structure

### Documentation (this feature)

```text
specs/009-floating-backpack-search/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── backpack-search-provider.md
├── checklists/
│   └── requirements.md
└── tasks.md             # /speckit-tasks 生成，本命令不创建
```

### Source Code (repository root)

```text
build.gradle                         # + Ivy 仓库（只放行该坐标）、compileOnly / localRuntime
gradle.properties                    # + mcfloatingbackpack_version=0.2.0

src/main/java/pnnh/mcbilingual/
├── MCBilingual.java                 # 改：非让位时监听 FMLClientSetupEvent
├── compat/CompatConfig.java         # 改：+ 配置应用后的监听点（不引用对方类型）
├── diagnostics/LoadReport.java      # 改：+ 一条"接入不可用，已跳过"的 INFO
└── integration/mcfloatingbackpack/
    ├── BackpackSearchEntry.java     # 新：只用 ModList 与 JDK；缺对方时不会触发链接错误
    ├── BackpackSearchCompat.java    # 新：唯一引用对方 API 类型的类
    └── BackpackSearchTerms.java     # 新：纯逻辑，无 Minecraft 与对方类型

src/main/templates/META-INF/neoforge.mods.toml     # 改：description + 可选依赖（[0,)）
src/main/resources/assets/mcbilingual/lang/{zh_cn,en_us}.json   # 改：配置说明补一句
docs/MCBilingual.md                  # 改：兼容性范围里补一条与已知限制
specs/008-compat-mode-config/contracts/compat-gates.md          # 改：支持 id 列表补第五个

src/test/java/pnnh/mcbilingual/integration/mcfloatingbackpack/
├── BackpackSearchTermsTest.java     # 新：词集、版本分支、门禁分支、状态变化
└── PackageIsolationTest.java        # 新：源码文本检查
```

**Structure Decision**: 沿用 `integration/<模组 id>/` 的约定。对方 API 类型只出现在 `BackpackSearchCompat`；`BackpackSearchEntry` 不引用它们，只在 `ModList` 确认已加载后调用 `BackpackSearchCompat`，并兜住 `LinkageError`。门禁与取词的判断放进无依赖的 `BackpackSearchTerms`，单测不需要 Minecraft 或对方的类。`CompatConfig` 只多一个通用的"应用完成"回调列表，不知道背包的存在。

## Complexity Tracking

无。
