# Research: 浮动背包搜索的中英文与拼音兼容

核对日期 2026-11-24。对方指 MCFloatingBackpack v0.2.0（公开仓库 `pnnh/MCFloatingBackpack`）。

## R1 怎么在构建里引用对方 jar

**Decision**: 在 `build.gradle` 的 `repositories` 里加一个 Ivy 仓库，把 GitHub Release 当作下载源，并用 `content { includeModule "pnnh", "mcfloatingbackpack" }` 只放行这一个坐标；依赖写 `compileOnly` 与 `localRuntime`；版本号放 `gradle.properties` 的 `mcfloatingbackpack_version=0.2.0`。

```groovy
ivy {
    name = "MCFloatingBackpackReleases"
    url = "https://github.com/pnnh/MCFloatingBackpack/releases/download"
    patternLayout { artifact "v[revision]/[module]-[revision].[ext]" }
    metadataSources { artifact() }
    content { includeModule "pnnh", "mcfloatingbackpack" }
}
```

**Rationale**: 已在隔离的最小 Gradle 工程里验证：该写法能解析 `pnnh:mcfloatingbackpack:0.2.0`，并经 GitHub 的 302 跳转下载到 `mcfloatingbackpack-0.2.0.jar`，落入 Gradle 缓存。仓库是公开的，不需要令牌。Release 附件名 `mcfloatingbackpack-0.2.0.jar` 与 Tag `v0.2.0` 已用 `gh release view` 核对。这样没有手动拷贝，也不依赖兄弟目录，CI 与其它机器都能构建。

**Alternatives considered**:
- 对方 `publishToMavenLocal` 或其 `repo/` 目录：需要先在对方目录跑发布，依赖本机状态。
- `compileOnly files("../MCFloatingBackpack/build/libs/…")`：路径写死在兄弟目录。
- 把 jar 放进本仓库：被 `.gitignore` 忽略，且会版本漂移。

**注意**: 这个写法依赖对方 Release 的命名规则（Tag 带 `v`、附件名固定）。对方改规则时要同步改这里。GitHub 不提供校验和，本仓库也没有依赖校验，所以只在首次下载时信任下载地址，之后用缓存。

## R2 对方 jar 里有什么

**Decision**: 只用 `pnnh.mcfloatingbackpack.api` 里的 `BackpackSearchApi` 与 `SearchTermsProvider`。

**Rationale**: v0.2.0 的 jar 里 `pnnh/mcfloatingbackpack/api/` 下确有这两个类；`apiVersion()` 是静态方法，当前返回 1。它的 `neoforge.mods.toml` 只有 `neoforge` 与 `minecraft` 两个必需依赖，其余全是可选，所以作为 `localRuntime` 放进开发客户端不会拉出别的必需模组。发布版是 NeoForge 21.1 下的 Mojang 名字，开发运行不需要重映射。

## R3 注册放在哪个时机

**Decision**: `FMLClientSetupEvent`（本模组是 `dist = CLIENT`，所以该事件总会触发）。不放构造函数。

**Rationale**: 对方的契约允许构造阶段、`FMLClientSetupEvent` 或之后任意时刻。两个模组的构造顺序不确定，过早触碰对方的 API 类，可能在对方的主类还没构造时就初始化它的搜索注册表。`FMLClientSetupEvent` 时所有模组都已构造完。本模组的 `compatModes` 在配置加载事件里已应用，门禁在注册时就能读到有效值。

## R4 怎么在模组没装时不触发任何对方类

**Decision**: 三个类分工。
- `BackpackSearchEntry`：只引用 `ModList`、JDK 和同包的纯逻辑类。判断 `ModList.get().isLoaded("mcfloatingbackpack")`，为真才调用 `BackpackSearchCompat.register()`，外面套 `catch (Exception | LinkageError)`，失败走 `IntegrationGuard.fail`。
- `BackpackSearchCompat`：唯一出现对方类型的类，缺对方时永远不会被加载。
- `BackpackSearchTerms`：无 Minecraft 与对方类型的纯逻辑，供测试直接加载。

**Rationale**: 与 JEI、Jade 的集成类做法一致。调用静态方法不会让 JVM 为验证提前加载被调用类的签名里的类型；保险起见，`BackpackSearchEntry` 的方法签名与局部变量里不出现对方类型。

## R5 状态变化时怎么让对方丢缓存

**Decision**: 用公开 API 的"同一模组 id 重新注册会替换旧提供者并丢弃旧缓存"。`CompatConfig` 增加一个通用回调列表，在每次 `apply` 更新快照之后依次调用；`BackpackSearchCompat` 注册成功后挂上一个回调，回调里重新计算"接入是否启用"，只在和上次注册时不同才再注册一次。

**Rationale**: 对方的缓存把"空答案"也缓存，且按物品缓存。如果只靠提供者内部的门禁，从 Full 改成 Generic 后旧的非空答案还留在缓存里，从 Generic 改回 Full 后旧的空答案还留着，两个方向都要等资源重载。重新注册是对方契约明说的缓存失效方式，不用访问内部成员。只在状态变化时才重新注册，避免对方日志里每次保存配置都多一条 INFO。

**Alternatives considered**:
- 让用户 F3+T：草稿的做法，体验差。
- 在 `ModConfigEvent.Reloading` 里再注册一个监听：事件监听顺序依赖注册顺序，要保证晚于 `CompatConfig::onReloading`，比直接在 `apply` 末尾回调脆弱。
- 提供者不做门禁，永远返回词，改由对方的 `modLevels` 控制：这就失去了本模组一侧的 `compatModes` 控制，不符合 008。

注意：`IntegrationGuard.fail` 之后门禁变为 false，但对方缓存里已有的答案不会因此丢掉。提供者内部只是查表，实际上几乎不可能失败；这个小缺口接受，重载资源后恢复一致。

## R6 英文多词名要不要拆开

**Decision**: 不拆，原样返回 `ItemSearchIndex` 里的词。

**Rationale**: 已读对方 `SearchContext.matcherFor` 与 `TextMatcher.ofTexts`：把显示名、注册名和各提供者的词放成一个文本列表，匹配是 `text.contains(needle)` 的纯子串包含。查询 `diamond pickaxe` 不加引号时，被拆成 `diamond` 与 `pickaxe` 两个必须同时满足的词，各自都是 `diamond pickaxe` 的子串，命中；加引号时，整段是它的子串，也命中。对方公开文档里"含空格的词只能被整段引号查询命中"实际比实现保守，不影响本功能，我们不必为此拆词或丢掉多词名。

## R7 提供者里取词

**Decision**: `ItemSearchIndex.terms(stack.getItem().getDescriptionId())`，门禁过后原样返回，不再加工，不复制。

**Rationale**: `ItemSearchIndex` 用 `Map.copyOf` 与 `List.copyOf` 建出不可变表，查表就是一次哈希查找，满足"无分配、无锁、无 I/O"。词已经小写、去空白、去重，最多 4 个，远低于对方的上限（64 个、每个 128 字符）。名字表未就绪时 `terms` 返回空列表，不抛异常。本模组的索引按 `Item.getDescriptionId()` 建表，所以药水只有"药水"这一组词，这是已知限制。

## R8 `Off` 的范围

**Decision**: 对 `mcfloatingbackpack`，`Generic` 与 `Off` 都只表示"不提供搜索词"。不隐藏背包面板上的第二语言行。

**Rationale**: 对方面板在 `ScreenEvent.Render.Post` 里叠画在宿主界面上；只有它自己的 `PanelHostScreen`（没有别的界面打开时）是 `Screen`。008 的 `UiOwner` 靠界面类归属判断，且只给 JEI 与 Jade 做了覆盖层的 `push`/`pop`；面板叠在箱子界面上时归属是箱子界面，没有可依附的对象。要做到需要钩进对方内部，违背"只用公开接口"。配置界面的说明文字要补一句话，避免玩家以为 `Off` 会隐藏面板上的提示。

## R9 对方的配置控制与本模组配置的关系

**Decision**: 两侧独立，任一关闭都不提供词。

**Rationale**: 对方的 `[compat] modLevels` 里把 `mcbilingual` 设为 `GENERIC` 或 `OFF`，对方在每次询问时判断，提供者不被调用，本模组不需要知道。本模组一侧的开关是 008 的 `compatModes`。

## R10 门禁与让位

**Decision**: 提供者内用 `CompatGate.dedicatedEnabled("mcfloatingbackpack")`，它已经把 `Full`、`IntegrationGuard.failed`、`RivalMods.isBlocked()` 合并。

**Rationale**: `MCBilingual` 构造函数在 `RivalMods.isBlocked()` 为真时直接返回，监听器不会注册，所以让位时根本不会注册提供者；门禁里再判一次是防御，且与 008 其它集成一致。`CompatList.modeOf` 接受任意 id，`mcfloatingbackpack` 无需改 008 的解析代码，只需要写进文档。

## R11 日志

**Decision**: 版本过旧或接口缺失：INFO 一条，说明跳过的原因，不标记失败。注册或回调抛异常：`IntegrationGuard.fail("mcfloatingbackpack", …)`，经 `LoadReport.integrationFailed` 记 ERROR。对方自己注册时会记一条含 `mcbilingual` 的 INFO。没装对方：不记任何日志。

**Rationale**: "过旧"是环境状态，不是错误；与宪法 VI"接入失败只跳过并记日志"一致，且避免 ERROR 吓到玩家。

## R12 测试策略

**Decision**:
- 纯逻辑单测：`BackpackSearchTerms` 的取词（门禁为 true 返回原词，false 返回空）、版本判断（0、1、2、负数）、状态变化判断；加上用 `ItemSearchTerms.queries` 对 10 种常见物品做词集检查（沿用现有 `ItemSearchTermsTest` 的做法与夹具）。
- 源码文本测试：遍历 `src/main/java`，除 `integration/mcfloatingbackpack/` 以外的 `.java` 都不得含 `pnnh.mcfloatingbackpack`；包内 `BackpackSearchEntry` 与 `BackpackSearchTerms` 也不得含它。
- 游戏内验证放 quickstart。

**Rationale**: 仓库里没有现成的"包隔离"测试，所以新写这一条；它同时守住 FR-009。
