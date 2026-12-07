# Feature Specification: 向 MCFloatingBackpack 的背包搜索提供中文、英文与拼音搜索词

> **这是给 MCBilingual 仓库的规格草稿**（由 MCFloatingBackpack 的 043 一并起草，放在这里便于与接口契约对照）。
> 使用时复制到 MCBilingual 的 `specs/009-…/spec.md`（编号以它那边为准，目前最新是 008），按它自己的 Spec Kit 流程 clarify → plan → tasks。
> 本草稿**不修改** MCBilingual 的其它文件；接口以 MCFloatingBackpack 的 `specs/043-search-terms-provider-api/contracts/search-terms-api.md`（公开说明 `docs/api/search-terms.md`）为准，发生冲突时以契约为准。
>
> **2026-11-24 核对更新**（对照 MCBilingual 当前代码与 MCFloatingBackpack 066 之后的实现）：
> ① 接口里的版本不是常量 `API_VERSION` 而是方法 `BackpackSearchApi.apiVersion()`；
> ② 本模组的第三方接入放在 `integration/<模组 id>/`，`compat/` 只放门禁，原稿写的 `compat/mcfloatingbackpack/` 不对；
> ③ 008 已有"按模组 id 的 Full/Generic/Off"，这个接入应当成为它的第五个 id，原稿只提了背包一侧的开关；
> ④ 宪法 VI 不允许"版本不符就阻止启动"，原稿的"mods.toml 里写版本范围"与此冲突，已改；
> ⑤ 原稿"词不含空格"与现有索引不符（英文名多词），且没有必要，已改；
> ⑥ 背包新增了"联合背包·全部"标签（066），一次搜索最多涉及 16 只背包，性能条款与验收已补；
> ⑦ 其余（要做什么、不做什么、让位规则）仍然成立。

**Feature Branch**: `009-floating-backpack-search`（编号待定）

**Created**: 2026-11-12（2026-11-24 核对更新）

**Status**: Draft

**Input**: MCFloatingBackpack（模组 id `mcfloatingbackpack`，同一作者的浮动背包模组，客户端与服务端都要装）在它的背包面板标题栏有一个搜索框，实时过滤背包里的物品。它公开了一个很小的"搜索词提供者"接口：别的模组注册一个函数 `ItemStack → 一组字符串`，背包搜索就把这些字符串当作该物品"也能被搜到的文字"。希望 MCBilingual 作为**可选依赖**主动接入，让背包里也能用中文名、英文名、全拼和首字母搜物品，不论当前主语言是什么。

## 背景

MCFloatingBackpack 自己只按"当前语言的显示名与物品注册名"搜索，**不读 zh_cn/en_us、不做拼音、不打包拼音库**（作者决定把这件事交给 MCBilingual，避免重复建设；背包一侧的规格、README 与测试也不点名任何具体模组）。MCBilingual 已经有：`LanguageTexts`（资源重载时载入 zh_cn/en_us 名字表）、`ItemSearchIndex`（物品描述 id → 中文名、英文名、全拼、首字母，由 `ItemSearchTerms.queries` 生成，每个物品最多 4 个词，重载时重建）、`PinyinTokens`、`CompatConfig`/`CompatGate`/`IntegrationGuard`（008：按模组 id 的 Full/Generic/Off 与初始化失败隔离）、`integration/{jei,jade,ae2,integratedterminals}/`（现有第三方接入）。所以这个 feature 的核心只是**把已有的搜索词包成接口要求的函数并注册**，不新建名字表、不新增依赖库。

## 接口摘要（以契约为准）

- 包：`pnnh.mcfloatingbackpack.api`（在 MCFloatingBackpack 的主 jar 里；只含 JDK 与 Minecraft 类型，专用服务器上加载也安全）。
- 提供者：函数式接口 `SearchTermsProvider`，`Collection<String> termsFor(ItemStack stack)`；返回 `null` 或空表示没有额外词。入参是非空、数量为 1 的拷贝。
- 注册：`BackpackSearchApi.registerSearchTermsProvider(String modId, SearchTermsProvider provider)`，`modId` 是**调用方自己的模组 id**（这里是 `mcbilingual`，须匹配 `[a-z0-9_]+`）；可在模组构造阶段、`FMLClientSetupEvent` 或之后任意时刻、任意线程调用；同一模组 id 再次注册会替换；注册时背包记一条 INFO。
- 版本：**方法** `BackpackSearchApi.apiVersion()`（目前 1）。它是方法而不是常量，调用方必须在运行时检查 `>= 1`，不满足就不注册。
- 调用约定（背包一侧）：只在客户端渲染线程、搜索框里有非空查询时才调用；按"物品 + 数据组件（不含数量）"缓存，**空答案也缓存**，缓存上限 2048 项（最近最少使用淘汰），**资源重载**（F3+T、换资源包、完整重载）与重新注册时清空；统一转小写后做子串匹配；词的个数最多 64、单个词最长 128 字符（超长整词丢弃，不截断），空串/纯空白/重复被丢弃并记 WARN；提供者抛异常只影响那一个物品，同一种异常只记一条 WARN，累计 20 次本会话起被停用。
- 玩家一侧的控制：背包的客户端配置 `config/mcfloatingbackpack-client.toml` 的 `[compat] modLevels` 里把 `mcbilingual` 设为 `GENERIC` 或 `OFF`，提供者**不再被调用**（不需要重启）。
- 提供者**只增加**可被搜到的文字：不能改变显示名、结果顺序、语法含义或高亮方式。`@模组`、`#标签`、`/hidden` 的判断不使用提供者的词（见"已知限制"）。

## 自 2026-11-12 以来背包一侧的变化（对本 feature 的影响）

- **联合背包·"全部"标签（066）**：玩家穿着联合背包时，按 U 打开的面板默认落在"全部"标签，搜索框同时作用于所有成员背包（最多 16 只，每只主区域最多约 423 格，合计约 6700 格）。搜索重算时对每个非空格都会向提供者取词，所以提供者的**单次耗时与分配**比原稿估计的"400 格"重要得多（背包按物品+组件缓存，同一种物品只会真正调用一次，所以只要提供者是 O(1) 查表就没有问题）。提供者本身不需要知道"全部"标签的存在。
- 面板里的工具区（左、右、下）命中高亮同样走提供者；`/hidden` 摘要行的过滤只按类别的本地化名，不走提供者。
- 契约的数值与语义没有变化（`apiVersion()` 仍为 1，上限仍是 64 / 128 / 20 / 2048）。

## User Scenarios & Testing *(mandatory)*

### User Story 1 - 在背包搜索框里用中文、英文、拼音找物品 (Priority: P1)

玩家同时装了 MCBilingual 与 MCFloatingBackpack。打开背包面板，点标题栏的放大镜，无论当前主语言是中文还是英文，都可以用物品的中文名、英文名、无声调全拼、首字母搜到它。背包里显示的名称仍是当前主语言，不出现拼音。在联合背包的"全部"标签里搜索同样有效。

**Why this priority**: 这是整个 feature 的目的；背包搜索本身（MCFloatingBackpack 042）不提供这些。

**Independent Test**: 开发客户端装有本模组与 MCFloatingBackpack。背包里放钻石镐，主语言先设英文再设中文，分别输入 `钻石`、`zsg`、`zuanshigao`、`diamond`，每次钻石镐都命中。

**Acceptance Scenarios**:

1. **Given** 主语言是英文，背包里有钻石镐，**When** 输入 `钻石` 或 `zsg`，**Then** 钻石镐命中。
2. **Given** 主语言是中文，**When** 输入 `diamond`，**Then** 钻石镐命中。
3. **Given** 一个只有英文名没有中文名的物品，**When** 输入它的英文名，**Then** 命中；不生成拼音，不把裸翻译键当名称（与本模组现有搜索一致）。
4. **Given** 玩家用背包搜索的语法（空格表示"并且"、`|` 表示"或"、`-` 开头表示排除、引号括起整段），**When** 输入 `zs gao`，**Then** 每一项都按"中文、英文、全拼、首字母"任一命中来判断，语法含义由背包决定、本模组不处理。
5. **Given** 背包里显示的名称，**Then** 仍是当前主语言，没有被加上拼音；悬停提示里是否有第二语言行是本模组 001 的既有行为，与本 feature 无关，本 feature 不改变它，**拼音不出现在任何显示文字里**（宪法"Pinyin is search text only"）。
6. **Given** 玩家穿着联合背包并在"全部"标签里搜索，**When** 输入 `zsg`，**Then** 所有成员背包里的钻石镐都命中（背包一侧的聚合搜索，本模组无额外工作）。
7. **Given** 玩家用热键（003）在不重载资源的情况下切换主语言，**When** 再搜索，**Then** 命中结果不变——提供者给出的词与当前主语言无关（中英文始终都在），所以背包按物品缓存的答案不会因此失效。

---

### User Story 2 - 药水、附魔书等名字由数据组件决定的物品 (Priority: P2)

接口以 `ItemStack` 为入参，所以对药水、附魔书、旗帜这类名字由数据组件决定的物品，可以按各自的组件返回不同的词；做不到的情形按"只给物品本身的名字"处理。

**Why this priority**: 接口特意用了 `ItemStack`，但不是核心路径；先保证普通物品。

**现状核对（2026-11-24）**：`ItemSearchIndex` 按 `Item.getDescriptionId()` 建表，**不是**按堆叠的组件，所以药水只有"药水"这一组词，区分不了"治疗药水"。要区分需要另外按 `ItemStack.getDescriptionId()`（药水的键形如 `item.minecraft.potion.effect.healing`）建表，那是新增名字表，超出"只把已有词包起来"的范围。本草稿**不要求**，列为已知限制，改进另开 feature。

**Independent Test**: 背包里放一瓶治疗药水，主语言英文，输入 `药水` 或 `yaoshui`，命中；输入 `治疗` 不要求命中。

**Acceptance Scenarios**:

1. **Given** 药水物品，**When** 输入"药水"，**Then** 命中（物品本身的名字）。
2. **Given** 药水物品，**When** 输入效果名（"夜视"），**Then** 不要求命中，已知限制里写明。

---

### User Story 3 - 没装背包模组、同类模组或出错时不添乱 (Priority: P1)

没装 MCFloatingBackpack 时，本模组的行为、日志、性能与现在完全一样；装了 Polyglot Tooltip 或 Language Reload 时，本模组继续让位，不向背包提供搜索词；玩家可以在**两侧**关掉它：本模组配置里 `mcfloatingbackpack=Generic/Off`（008），或背包配置里 `mcbilingual=GENERIC/OFF`。

**Why this priority**: 可选依赖最基本的要求；也要和本模组现有的让位规则、008 的门禁、宪法 VI 保持一致。

**Independent Test**: 一次不装 MCFloatingBackpack 启动客户端；一次装上 Polyglot Tooltip 再装 MCFloatingBackpack；一次把 `mcfloatingbackpack=Generic` 写进本模组的 `compatModes`。

**Acceptance Scenarios**:

1. **Given** 没有 MCFloatingBackpack，**When** 客户端启动并进入世界，**Then** 不崩溃、没有新增日志、没有任何与它有关的类被加载。
2. **Given** Polyglot Tooltip 或 Language Reload 已安装，**Then** 本模组的构造函数在让位判断处就返回（现有行为），根本不会注册提供者，也不报错。
3. **Given** `compatModes` 里 `mcfloatingbackpack=Generic` 或 `Off`（或接入初始化失败过，`IntegrationGuard.failed`），**When** 背包调用提供者，**Then** 提供者返回空集合；改回 `Full` 后从下一次搜索起生效（背包按物品缓存的空答案要等资源重载才会丢，所以验收时改配置后需 F3+T 或重新进世界，已知并写进 README）。
4. **Given** `compatModes` 里 `mcfloatingbackpack=Off`，**Then** 按 008 对 `Off` 的统一含义，本模组也不在背包面板（`mcfloatingbackpack` 自己的界面）上追加第二语言提示行；这一点来自 008 的通用实现（`UiOwner` 按界面类所在的模组 id 判断），**plan 阶段确认并写进 README**，不需要为此另写代码。
5. **Given** 提供者在某次调用里失败，**Then** 本模组自己先把错误兜住（返回空，并通过 `IntegrationGuard.fail("mcfloatingbackpack", …)` 记一条带模组 id 的日志，之后不再执行），不把异常抛给背包；背包一侧也有兜底（同种异常一条 WARN、累计 20 次停用），但这不是借口。
6. **Given** 背包一侧把 `mcbilingual` 设成 `GENERIC`/`OFF`，**Then** 提供者不会被调用，本模组不需要做任何事。

---

### Edge Cases

- **MCFloatingBackpack 版本过旧或没有 API**：接入类先检查 `apiVersion() >= 1`，不满足就不注册并只记一条 INFO，不崩溃（宪法 VI：接入失败只跳过并记日志，不影响构造）。
- **资源重载**：名字表在重载后重建（`LanguageTexts.apply` 在重载的 apply 阶段同步执行，`ItemSearchIndex.rebuild()` 随后同步完成）；背包一侧在资源重载时清它的缓存，下一次搜索重新取词。提供者在名字表未就绪时返回空，会被背包缓存到下次重载——实际上只有进了世界才能搜索，那时名字表早已就绪，不构成问题，但**提供者不应自己再缓存**，以免两层缓存不同步。
- **返回的词**：直接使用 `ItemSearchIndex.terms(…)` 里已经去过空白、转过小写、去过重复的词（中文名、英文名、全拼、首字母，最多 4 个），**不再加工**。英文名多词时词里**有空格**（`diamond pickaxe`），这是允许的：背包把查询按空格拆成多个词分别做子串匹配，`diamond`、`pickaxe` 各自都能命中这个词，整段 `"diamond pickaxe"` 也能命中；原稿"不含空格"是对契约里"含空格的词只能被整段查询命中"的误读，已删。全拼用连续无空格写法（`zuanshigao`），首字母 `zsg`。多音字、声母模糊、拼音与汉字混输等能力**不要求**，现有 `PinyinTokens` 的行为（每字取第一个读音、不做模糊）即为起点，改进另开 feature。
- **词的数量与长度**：每个物品最多 4 个词，远低于契约的 64 个 / 128 字符。
- **性能**：提供者在渲染线程被调用；必须不阻塞、不做 I/O、不分配大对象，直接返回已建好的不可变列表。背包一侧按"物品 + 组件"缓存，缓存上限 2048 项；"全部"标签里大量不同组件的物品（如各种附魔书）可能把缓存挤满，被挤掉的项只是下次再取一次词，代价是一次哈希表查找。
- **已知限制**：拼音与多语言**只**作用于物品名；背包的 `@模组`、`#标签`、`/hidden` 类别过滤不走提供者，所以 `#lj`（"垃圾"标签的首字母）、`@minecraft` 的中文名这类搜索不支持；以后想支持需要背包公开新的接口版本（`apiVersion() >= 2`），不在本 feature。
- **服务端**：本模组是客户端模组，不涉及。

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: 本模组 MUST 把 MCFloatingBackpack 作为**仅编译期依赖**（`compileOnly`，与 JEI、Jade、AE2、Integrated Terminals 的做法一致；开发运行可 `localRuntime`；不打包进发布 jar）。**MUST NOT 在 `neoforge.mods.toml` 里为它写带版本范围的依赖**：宪法 VI 要求"版本不在范围内也不得阻止启动"，而是否可用由运行时的 `ModList` 检查加 `apiVersion() >= 1` 决定（契约建议的 `type="optional"` 声明只影响加载顺序与模组列表显示，不是接入的必要条件；若 plan 阶段仍想声明，必须用开放范围且先验证"缺失与版本不符都不阻止启动"）。没有它时一切行为照旧。
- **FR-002**: 所有引用 MCFloatingBackpack 类型的代码 MUST 放在 `integration/mcfloatingbackpack/` 包内（沿用 `integration/jei/` 等的约定），且只在 `ModList.get().isLoaded("mcfloatingbackpack")` 为真之后才被触达；其它包 MUST NOT 导入这些类型。引用对方 API 的代码放在单独的类里，缺它时不会被提前加载。（它不需要混入，所以不需要 `*MixinPlugin` 与新的 mixin 配置。）
- **FR-003**: MUST 在模组构造函数里（已经过 `RivalMods.isBlocked()` 之后、现有 `try/catch` 之内）或 `FMLClientSetupEvent` 里，用模组 id `mcbilingual` 向背包注册一个搜索词提供者；注册前 MUST 检查 `apiVersion() >= 1`；检查不通过则不注册。任何异常或链接错误 MUST 走 `IntegrationGuard.fail("mcfloatingbackpack", …)` 与 `LoadReport` 记一条带模组 id 的日志，且不得使构造失败。
- **FR-004**: 提供者对给定 `ItemStack` MUST 返回 `ItemSearchIndex.terms(stack.getItem().getDescriptionId())` 的结果（中文名、英文名、无声调全拼、首字母；不新建第二套名字表，不再转换）；没有词时返回空集合（不返回 `null` 也可以，背包两者都接受）；不修改入参。
- **FR-005**: 提供者 MUST 只读现有索引，MUST NOT 做 I/O、阻塞、访问世界、分配大对象、自己再缓存；MUST 内部兜住异常。
- **FR-006**: 提供者每次被调用时 MUST 先过 `CompatGate.dedicatedEnabled("mcfloatingbackpack")`（Full 且接入未失败且没有让位模组），否则返回空集合。
- **FR-007**: 008 的配置 MUST 把 `mcfloatingbackpack` 作为第五个被识别的模组 id：`Full` 提供搜索词；`Generic` 与 `Off` 都不提供（本接口没有"专用兼容"与"整页界面"的区别）；`Off` 同时遵守 008 对该模组自己界面上的统一规则（FR 无需额外代码，见 Story 3 场景 4）。MUST 更新 008 的 `contracts/compat-gates.md` 与 README 里的支持 id 列表。
- **FR-008**: MUST NOT 改变本模组现有的任何行为（提示、JEI/AE2/终端搜索、快捷键、让位规则），除新增上述提供者之外。
- **FR-009**: MUST 增加测试：提供者的词集（中/英/全拼/首字母、去重、小写、英文多词名含空格、无名字表时为空）、版本检查分支、门禁分支（Full/Generic/Off/失败/让位）；以及"没有 MCFloatingBackpack 时没有任何 `integration/mcfloatingbackpack/` 的类被加载"的约束（沿用现有 `integration/` 的检查方式）。纯逻辑部分不得依赖 Minecraft 类型，以便单元测试加载（沿用 `CompatGate` 的"取纯值的重载"做法）。
- **FR-010**: MUST 更新文档：README 说明"装了 MCFloatingBackpack 时，其背包（含联合背包的"全部"标签）搜索支持中文、英文、拼音"，写明配置 id `mcfloatingbackpack`，并在已知限制里写清楚声母模糊、混输、多音字、药水等组件区分的名字、`@`、`#`、`/hidden` 过滤都未覆盖，以及改配置后要 F3+T 才能让背包缓存失效。`neoforge.mods.toml` 的 description 追加一句。

### Key Entities

- **背包搜索词提供者**：由本模组注册给 MCFloatingBackpack 的一个函数，输入 `ItemStack`，输出该物品的搜索词集合。
- **接入层（`integration/mcfloatingbackpack/`）**：唯一引用对方 API 类型的包；负责版本检查、注册、门禁与适配。

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 对 10 种常见物品（钻石镐、金苹果、橡木原木、圆石、面包、铁锭、红石、青金石、鞘翅、下界合金锭）用中文、英文、全拼、首字母四种写法各搜一次，**40 次全部命中**（单元测试覆盖词集；游戏里抽查，含联合背包"全部"标签里的一次）。
- **SC-002**: 不装 MCFloatingBackpack 时，**0 个**与它相关的类被加载，启动日志无新增内容。
- **SC-003**: 提供者每次调用无分配、无锁、无 I/O（直接返回已建好的列表）；在联合背包"全部"标签里 **16 只、约 6700 格**的搜索重算没有可见卡顿（以背包一侧的度量为准；背包按物品缓存，同一种物品只真正调用一次）。
- **SC-004**: 现有 `./gradlew test` **全部通过**；原有 JEI、AE2、集成终端的搜索与提示行为不变。
- **SC-005**: `compatModes` 里 `mcfloatingbackpack=Generic` 或 `Off` 后（F3+T 或重进世界），背包搜索拼音与另一种语言的词不再命中；改回后恢复。

## Assumptions

- MCFloatingBackpack 与 MCBilingual 同一作者。MCFloatingBackpack 是 AGPL-3.0-or-later；MCBilingual 的工作区里已有（未提交的）AGPL-3.0 `LICENSE` 文件，但 `gradle.properties` 的 `mod_license` 仍是 `All Rights Reserved`，宪法允许发布版采用 GPL/AGPL；协议的统一是另一件事，不阻塞本 feature（本 feature 不拷贝对方源码，只 `compileOnly` 引用公开 API）。
- MCFloatingBackpack 已有 `v0.1.0` 标签与发布流水线，但我没有核实它是否已经上架；开发期用本地 jar（如 `compileOnly files(...)` 或本地文件仓库），发布后改用对方发布处的坐标，具体写法在本模组的 plan 里定。
- 接口的签名、版本号、上限、容错行为以 MCFloatingBackpack 的契约文件为准；本规格只描述 MCBilingual 一侧要做什么。
- 声母模糊（z/zh、c/ch、s/sh）、汉字与拼音混输、多音字、按组件区分药水名等能力是**以后可以在 MCBilingual 里单独增加**的改进，不阻塞本 feature；增加后背包一侧自动受益，无需改 MCFloatingBackpack。
- 让 `@模组`、`#标签`、`/hidden` 也支持中文与拼音需要背包公开新的接口版本，是双方以后的议题，本 feature 不涉及。
