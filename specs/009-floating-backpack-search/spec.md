# Feature Specification: 浮动背包搜索的中英文与拼音兼容

**Feature Branch**: `009-floating-backpack-search`

**Created**: 2026-11-24

**Status**: Draft

**Input**: User description: "为 MCBilingual 增加对 MCFloatingBackpack 背包搜索的主动兼容。装有 MCFloatingBackpack 时，通过其公开接口注册搜索词提供者，让背包搜索框支持中文名、英文名、全拼、首字母。mcfloatingbackpack 成为 008 兼容配置的第五个模组 id，Full 提供搜索词，Generic 与 Off 都不提供。不修改 MCFloatingBackpack，只使用它的公开接口。" 草稿见 `docs/plan/mcbilingual-spec-draft.md`；与草稿冲突处以本仓库实际情况为准（见 Assumptions）。

## Clarifications

### Session 2026-11-24

- Q: 对方依赖怎么引用？ → A: 通过它在 GitHub Release 发布的 v0.2.0，开发期自动下载，不手动拷贝 jar，也不打包进本模组的发布 jar。
- Q: `Off` 要不要同时隐藏背包面板上的第二语言行？ → A: 不要。`Off` 在本接入里只表示"不提供搜索词"。背包面板是叠在其它界面上绘制的，不是它自己独立的界面，008 的"按模组界面判断"在这里没有可依附的对象；写入已知限制。
- Q: 改配置后要不要重载资源才生效？ → A: 不要。本模组 `compatModes` 里该 id 的有效状态变化时，应让背包丢弃它缓存的旧答案，下一次搜索就按新状态取词。
- Q: 英文多词名（`diamond pickaxe`）要不要拆成单词返回？ → A: 不拆。已核对对方的匹配是纯子串包含：不加引号的 `diamond pickaxe` 被拆成 `diamond` 与 `pickaxe` 两个查询词，各自都是整名的子串；加引号的整段也是整名的子串。两种写法都命中。

## User Scenarios & Testing *(mandatory)*

### User Story 1 - 在背包搜索框里用中文、英文、拼音找物品 (Priority: P1)

玩家同时装了 MCBilingual 与 MCFloatingBackpack。打开背包面板，用搜索框，无论当前主语言是中文还是英文，都可以用物品的中文名、英文名、无声调全拼、首字母找到它。背包里显示的名称仍是当前主语言，不出现拼音。穿着联合背包并在"全部"标签里搜索同样有效。

**Why this priority**: 这是本功能的全部目的；背包自己的搜索只按当前语言的显示名和注册名查找。

**Independent Test**: 开发客户端装有两个模组。背包里放一把钻石镐，主语言先设英文再设中文，分别输入 `钻石`、`zsg`、`zuanshigao`、`diamond`，每次钻石镐都被找到。

**Acceptance Scenarios**:

1. **Given** 主语言是英文，背包里有钻石镐，**When** 输入 `钻石` 或 `zsg`，**Then** 钻石镐命中。
2. **Given** 主语言是中文，**When** 输入 `diamond`，**Then** 钻石镐命中。
3. **Given** 一个只有英文名没有中文名的物品，**When** 输入它的英文名，**Then** 命中；不生成拼音，不把裸翻译键当名称（与本模组现有搜索一致）。
4. **Given** 玩家输入 `diamond pickaxe`（带引号或不带），**Then** 钻石镐命中。
5. **Given** 背包里显示的物品名，**Then** 仍是当前主语言，没有被加上拼音；拼音不出现在任何显示文字里。
6. **Given** 玩家穿着联合背包并在"全部"标签里搜索，**When** 输入 `zsg`，**Then** 所有成员背包里的钻石镐都命中。
7. **Given** 玩家用热键在不重载资源的情况下切换主语言，**When** 再搜索，**Then** 命中结果不变（提供的词与当前主语言无关）。
8. **Given** 一瓶药水，**When** 输入"药水"，**Then** 命中；输入具体效果名（如"夜视"）不要求命中（见已知限制）。

---

### User Story 2 - 没装背包模组、同类模组或出错时不添乱 (Priority: P1)

没装 MCFloatingBackpack 时，本模组的行为、日志与性能和现在完全一样。装了 Polyglot Tooltip 或 Language Reload 时，本模组继续让位，不向背包提供搜索词。背包版本过旧或接入初始化失败时，只是不提供搜索词，其它功能不受影响。

**Why this priority**: 第三方模组必须保持可选（宪法 VI），任何一条接入都不能成为新的启动条件。

**Independent Test**: 一次不装 MCFloatingBackpack 启动客户端；一次装上 Polyglot Tooltip 再装 MCFloatingBackpack；一次用不带该接口的旧版背包启动。

**Acceptance Scenarios**:

1. **Given** 没有 MCFloatingBackpack，**When** 客户端启动并进入世界，**Then** 不崩溃，没有与它有关的新增日志，没有任何引用它的类被加载。
2. **Given** Polyglot Tooltip 或 Language Reload 已安装，**Then** 本模组不注册提供者，也不报错。
3. **Given** 背包版本过旧（没有该接口或接口版本低于 1），**Then** 不注册，只记一条说明性日志，客户端正常进入世界。
4. **Given** 注册时或提供者被调用时出现任何异常或链接错误，**Then** 这条接入被标记为失败，日志里有一条带模组 id `mcfloatingbackpack` 和原因的记录，之后不再提供词；原版提示、其它第三方兼容、语言切换继续可用。

---

### User Story 3 - 按模组 id 开关，并立即生效 (Priority: P2)

玩家可以在本模组的客户端配置里，用 008 的 `compatModes` 写 `mcfloatingbackpack=Generic` 或 `mcfloatingbackpack=Off` 关掉这项接入，改回 `Full` 或删掉该行恢复。玩家也可以在背包一侧的配置里把 `mcbilingual` 设为 `GENERIC` 或 `OFF`。两侧任一关闭，背包搜索里都不再出现另一种语言和拼音。

**Why this priority**: 玩家需要和现有四个模组一致的控制方式；立即生效避免"改了配置却要重载资源"的困惑。

**Independent Test**: 背包里放钻石镐，搜索 `zsg` 命中；把 `mcfloatingbackpack=Generic` 写入配置并保存，不重载资源，再搜索 `zsg` 不命中；改回 `Full`，再搜索，命中。

**Acceptance Scenarios**:

1. **Given** `mcfloatingbackpack` 为 `Full`（或未列出），**Then** 提供搜索词。
2. **Given** 为 `Generic` 或 `Off`，**Then** 不提供搜索词；背包自己的当前语言搜索不受影响。
3. **Given** 游戏运行中修改并保存了该 id 的状态，**When** 下一次搜索，**Then** 按新状态生效，不需要 F3+T 或重进世界。
4. **Given** 只改 `mcfloatingbackpack`，**Then** `jei`、`jade`、`ae2`、`integratedterminals` 的状态与行为不变。
5. **Given** 背包一侧把 `mcbilingual` 设为 `GENERIC` 或 `OFF`，**Then** 提供者不被调用，本模组无需任何动作。

---

### Edge Cases

- **资源重载**：重载后名字表重建，背包也会清它的缓存；在名字表尚未就绪时被问到的物品返回空，因为只有进入世界后才能搜索，到那时名字表早已就绪，不构成问题。提供词一侧不自己再缓存。
- **名字表里没有的物品**：返回空，不报错。
- **词的数量与长度**：每个物品最多 4 个词，远低于背包一侧的上限（每次 64 个、每个 128 字符）。
- **性能**：提供词是一次查表，无 I/O、无阻塞、不访问世界；联合背包"全部"标签最多约 6700 格的搜索重算没有可见卡顿（背包按物品缓存，同一种物品只真正取一次）。
- **已知限制**：只覆盖物品名。药水、附魔书等名字由数据组件决定的物品，只提供物品本身的名字（如"药水"），不区分具体效果；背包的 `@模组`、`#标签`、`/hidden` 过滤不使用这些词；声母模糊、汉字与拼音混输、多音字不覆盖；`Off` 不会隐藏背包面板上本模组的第二语言行（面板叠在其它界面上绘制，不是独立界面）。
- **服务端**：本模组是纯客户端模组，不涉及。

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: 装有支持该接口的 MCFloatingBackpack 时，本模组 MUST 向它注册一个搜索词提供者，注册使用本模组自己的模组 id `mcbilingual`。
- **FR-002**: 提供者对每个物品 MUST 返回本模组现有物品搜索索引里的词（中文名、英文名、无声调全拼、首字母），MUST NOT 新建第二套名字表，MUST NOT 修改入参；没有词时返回空集合。
- **FR-003**: 提供者每次被调用时，MUST 先判断该接入是否启用：008 状态为 `Full`、该接入未失败、没有让位的同类模组；否则返回空集合。
- **FR-004**: `mcfloatingbackpack` MUST 成为 008 `compatModes` 识别的第五个模组 id：`Full` 提供搜索词，`Generic` 与 `Off` 都不提供；`Off` 不要求隐藏背包面板上的第二语言行。
- **FR-005**: 本模组里该 id 的有效启用状态发生变化时，MUST 使背包丢弃它为本模组缓存的旧答案，使变化在下一次搜索生效，无需资源重载。
- **FR-006**: 注册前 MUST 确认 MCFloatingBackpack 已加载且其接口版本不低于 1；不满足时 MUST NOT 注册，只记一条说明性日志。
- **FR-007**: 注册或调用中的任何异常与链接错误 MUST 被本模组自行兜住，按 008 的初始化失败规则记一条带模组 id 的日志，之后不再提供词；MUST NOT 使客户端启动失败或影响其它功能。
- **FR-008**: 提供词的代码 MUST NOT 做 I/O、阻塞、访问世界或自己再缓存。
- **FR-009**: 所有引用 MCFloatingBackpack 类型的代码 MUST 集中在一个单独的包内，且只在确认它已加载之后才被触达；其它代码 MUST NOT 引用它。没有 MCFloatingBackpack 时，MUST NOT 有任何引用它的类被加载。
- **FR-010**: MUST 只使用 MCFloatingBackpack 的公开接口，MUST NOT 修改它的源码，MUST NOT 访问它的内部成员。
- **FR-011**: MCFloatingBackpack MUST 作为仅编译与开发运行期依赖：版本来自它的 GitHub Release（v0.2.0），不手动拷贝 jar，不打包进本模组的发布 jar，不成为发布版的必需依赖。若在 `neoforge.mods.toml` 里声明它，MUST 为可选依赖且版本范围开放（`[0,)`），任何版本缺失或不符都不得阻止启动。
- **FR-012**: MUST NOT 改变本模组现有的任何行为（提示、JEI/AE2/终端搜索、快捷键、让位规则），除新增上述提供者之外。
- **FR-013**: MUST 增加自动化测试：提供者的词集（中/英/全拼/首字母、去重、小写、英文多词名含空格、无名字表时为空）、版本检查分支、门禁分支（Full/Generic/Off/失败/让位）、状态变化的判定；以及"MCFloatingBackpack 之外的代码不引用它的包"的源码文本检查。纯逻辑部分不依赖 Minecraft 类型。
- **FR-014**: MUST 更新文档：`docs/MCBilingual.md` 说明装了 MCFloatingBackpack 时背包（含联合背包"全部"标签）搜索支持中文、英文、拼音，写明配置 id `mcfloatingbackpack` 与 `Off` 的含义，列出已知限制；`neoforge.mods.toml` 的描述追加一句；008 的 `contracts/compat-gates.md` 里的支持 id 列表补上第五个 id。

### Key Entities

- **背包搜索词提供者**：本模组注册给 MCFloatingBackpack 的函数，输入一个物品，输出该物品的搜索词集合。
- **接入状态**：`mcfloatingbackpack` 这个 id 当前是否启用（008 状态、是否失败、是否让位的综合结果）；状态变化触发缓存失效。

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 对 10 种常见物品（钻石镐、金苹果、橡木原木、圆石、面包、铁锭、红石、青金石、鞘翅、下界合金锭），用中文、英文、全拼、首字母四种写法各搜一次，40 次全部命中；其中至少一次在联合背包"全部"标签里完成。
- **SC-002**: 不装 MCFloatingBackpack 时，0 个与它相关的类被加载，启动日志没有新增内容。
- **SC-003**: 联合背包"全部"标签里 16 只背包、约 6700 格的搜索没有可见卡顿。
- **SC-004**: 现有自动化测试全部通过；原有 JEI、AE2、集成终端的搜索与提示行为不变。
- **SC-005**: 把 `mcfloatingbackpack` 设为 `Generic` 或 `Off` 并保存后，在不重载资源的情况下，下一次搜索不再命中另一种语言与拼音；改回后下一次搜索恢复。

## Assumptions

- MCFloatingBackpack v0.2.0 已在 GitHub Release 发布，附件名为 `mcfloatingbackpack-0.2.0.jar`，其公开接口包含 `BackpackSearchApi.apiVersion()`、`registerSearchTermsProvider(modId, provider)` 与 `SearchTermsProvider`，接口版本为 1。契约的数值与语义以对方的公开文档为准。
- 对方对每个词做小写化与子串包含匹配；本模组索引里的词已经小写、去空白、去重，不再二次加工。
- 本模组的第三方接入放在 `integration/<模组 id>/`，`compat/` 只放门禁；这与草稿里写的 `compat/mcfloatingbackpack/` 不同，以实际为准。
- 草稿提到的 README 在本仓库不存在，文档写入 `docs/MCBilingual.md`。
- 药水等按组件区分的名字、`@`/`#`/`/hidden` 过滤支持、声母模糊、混输、多音字，都是以后可以单独增加的改进，不阻塞本功能。其中 `@`/`#`/`/hidden` 需要背包公开新的接口版本。
- 两个模组都由同一作者维护；本功能不拷贝对方源码，不统一许可协议。
- 与本模组 001（物品提示）、002（JEI 搜索）、003（语言热键）、005（集成终端搜索）、008（兼容模式）的现有行为保持一致。
