# Tasks: 浮动背包搜索的中英文与拼音兼容

**Input**: Design documents from `/specs/009-floating-backpack-search/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/backpack-search-provider.md, quickstart.md

**Tests**: 规格 FR-013 明确要求自动化测试，因此包含测试任务（JUnit 5，不启动游戏）。玩家可见行为在 `./gradlew runClient` 里验证（quickstart.md）。

**Organization**: 按用户故事分组。US1 = 搜索命中（P1，MVP），US2 = 缺失或出错时不添乱（P1），US3 = 按 id 开关并立即生效（P2）。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 可并行（不同文件，无未完成依赖）
- **[Story]**: 所属用户故事
- 路径以仓库根 `/Users/Larry/Projects/pnnh/MCBilingual` 为准；Java 源码根 `src/main/java/pnnh/mcbilingual/`

## Path Conventions

- 集成包：`src/main/java/pnnh/mcbilingual/integration/mcfloatingbackpack/`（唯一允许出现 `pnnh.mcfloatingbackpack` 的目录）
- 测试：`src/test/java/pnnh/mcbilingual/integration/mcfloatingbackpack/`

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: 把 MCFloatingBackpack v0.2.0 作为仅编译与开发运行期依赖接进构建

- [X] T001 在 `gradle.properties` 增加 `mcfloatingbackpack_version=0.2.0`，位置与注释风格沿用其它第三方模组版本号
- [X] T002 在 `build.gradle` 的 `repositories` 里加 Ivy 仓库 `MCFloatingBackpackReleases`（`https://github.com/pnnh/MCFloatingBackpack/releases/download`，`patternLayout { artifact "v[revision]/[module]-[revision].[ext]" }`，`metadataSources { artifact() }`，`content { includeModule "pnnh", "mcfloatingbackpack" }`），见 research.md R1；在 `dependencies` 里加 `compileOnly "pnnh:mcfloatingbackpack:${mcfloatingbackpack_version}"` 与 `localRuntime "pnnh:mcfloatingbackpack:${mcfloatingbackpack_version}"`，不使用 `jarJar`、不打包进发布 jar
- [X] T003 运行 `./gradlew compileJava` 确认依赖能下载解析；再用 `unzip -l` 或 `./gradlew dependencies --configuration compileClasspath` 确认 `pnnh.mcfloatingbackpack.api.BackpackSearchApi` 与 `SearchTermsProvider` 存在（依赖 T001、T002）

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: 所有故事共用的无依赖纯逻辑、门禁常量、配置回调点与日志

**⚠️ CRITICAL**: 本阶段完成前不开始任何用户故事

- [X] T004 [P] 新建 `src/main/java/pnnh/mcbilingual/integration/mcfloatingbackpack/BackpackSearchTerms.java`：纯逻辑，不引用 Minecraft 与对方类型。包含常量 `INTEGRATION_ID = "mcfloatingbackpack"`、`REGISTRANT_ID = "mcbilingual"`、`MIN_API_VERSION = 1`；`static boolean apiSupported(int version)`（`>= 1`）；`static List<String> termsFor(boolean enabled, List<String> indexed)`（未启用返回 `List.of()`，否则原样返回 `indexed`，不复制、不加工）；`static boolean stateChanged(boolean lastEnabled, boolean nowEnabled)`
- [X] T005 [P] 在 `src/main/java/pnnh/mcbilingual/compat/CompatConfig.java` 增加通用的“配置已应用”监听点：`CopyOnWriteArrayList<Runnable>` 加 `public static void addAppliedListener(Runnable)`，在 `apply` 里 `snapshot = parsed.modes()` 与告警记录之后依次调用，单个监听抛异常要兜住并走 `LoadReport.compatReloadFailed`，不影响其它监听与快照；不引用任何背包类型
- [X] T006 [P] 在 `src/main/java/pnnh/mcbilingual/diagnostics/LoadReport.java` 增加 `integrationSkipped(String modId, String reason)`：记一条 INFO，说明接入不可用已跳过（用于 API 版本过旧或接口缺失，research.md R11），不标记失败

**Checkpoint**: 纯逻辑、回调点与日志就绪，可以开始用户故事

---

## Phase 3: User Story 1 - 在背包搜索框里用中文、英文、拼音找物品 (Priority: P1) 🎯 MVP

**Goal**: 装有 MCFloatingBackpack 时，背包搜索框用中文名、英文名、全拼、首字母都能命中物品，显示文字不变。

**Independent Test**: 开发客户端放入钻石镐，主语言英文再中文，分别输入 `钻石`、`zsg`、`zuanshigao`、`diamond`、`diamond pickaxe`，每次都命中；背包里显示名仍是当前主语言（quickstart.md 第 3 节）。

### Tests for User Story 1

- [X] T007 [P] [US1] 新建 `src/test/java/pnnh/mcbilingual/integration/mcfloatingbackpack/BackpackSearchTermsTest.java`：沿用 `src/test/java/pnnh/mcbilingual/search/ItemSearchTermsTest.java` 的夹具，覆盖词集——中文名、英文名、全拼、首字母齐全，已小写去重，英文多词名（`diamond pickaxe`）保留空格不拆分，只有英文名时不生成拼音，名字表缺失或查不到时为空；启用时 `termsFor` 原样返回同一个列表对象；入参不被修改；用 10 种常见物品（钻石镐、金苹果、橡木原木、圆石、面包、铁锭、红石、青金石、鞘翅、下界合金锭）检查四种写法的词都在集合里（SC-001 的自动化部分）

### Implementation for User Story 1

- [X] T008 [US1] 新建 `src/main/java/pnnh/mcbilingual/integration/mcfloatingbackpack/BackpackSearchCompat.java`：**唯一**引用 `pnnh.mcfloatingbackpack.api.*` 的类。`static void register()`：先 `BackpackSearchApi.apiVersion()`，不满足 `BackpackSearchTerms.apiSupported` 则调用 `LoadReport.integrationSkipped` 后返回；否则用 `BackpackSearchApi.registerSearchTermsProvider(REGISTRANT_ID, stack -> …)` 注册。提供者 lambda：`CompatGate.dedicatedEnabled("mcfloatingbackpack")` 为 false 返回空；否则 `BackpackSearchTerms.termsFor(true, ItemSearchIndex.terms(stack.getItem().getDescriptionId()))`；不做 I/O、不阻塞、不访问世界、不自己缓存、不修改入参；lambda 内 `catch (Exception | LinkageError)` 走 `IntegrationGuard.fail("mcfloatingbackpack", e)` 并返回 `List.of()`，不向对方抛出（依赖 T004、T006）
- [X] T009 [US1] 新建 `src/main/java/pnnh/mcbilingual/integration/mcfloatingbackpack/BackpackSearchEntry.java`：只引用 `ModList`、JDK、`LoadReport`、`IntegrationGuard` 与同包纯逻辑类，方法签名与局部变量里不出现对方类型。`public static void onClientSetup(FMLClientSetupEvent event)`：若 `!ModList.get().isLoaded("mcfloatingbackpack")` 直接返回且不记任何日志；否则 `try { BackpackSearchCompat.register(); } catch (Exception | LinkageError e) { IntegrationGuard.fail("mcfloatingbackpack", e); }`（依赖 T008）
- [X] T010 [US1] 在 `src/main/java/pnnh/mcbilingual/MCBilingual.java` 的 `RivalMods.isBlocked()` 提前返回**之后**、与其它监听并列处加 `modEventBus.addListener(BackpackSearchEntry::onClientSetup);`（依赖 T009）
- [ ] T011 [US1] 运行 `./gradlew test` 通过后，按 quickstart.md 第 3 节用 `./gradlew runClient` 验证：中文/英文/全拼/首字母、`diamond pickaxe`、药水搜“药水”、热键切换语言后结果不变、显示名无拼音、联合背包“全部”标签搜 `zsg`、日志有对方的 registered 一条且无本模组 ERROR（SC-001、SC-003）

**Checkpoint**: US1 可独立工作并测试，是 MVP

---

## Phase 4: User Story 2 - 没装背包模组、同类模组或出错时不添乱 (Priority: P1)

**Goal**: 缺失、版本过旧、同类模组让位或出错时，本模组行为与日志不变，只是不提供搜索词。

**Independent Test**: 不装背包启动；装 Polyglot Tooltip 再装背包启动；用不含该接口的旧版背包启动（quickstart.md 第 5–7 节）。

### Tests for User Story 2

- [X] T012 [P] [US2] 在 `BackpackSearchTermsTest.java` 增加版本检查分支：`apiSupported` 对 `0`、`1`、`2`、负数的结果；门禁分支：用 `CompatGate.dedicatedEnabled(CompatMode, boolean failed, boolean rival)` 的纯值重载，检查 `Full`/`Generic`/`Off`、失败、让位的组合下启用状态，以及启用为 false 时 `termsFor` 返回空
- [X] T013 [P] [US2] 新建 `src/test/java/pnnh/mcbilingual/integration/mcfloatingbackpack/PackageIsolationTest.java`：遍历 `src/main/java` 下所有 `.java` 的文本，除 `integration/mcfloatingbackpack/BackpackSearchCompat.java` 外都不得含 `pnnh.mcfloatingbackpack`；同时断言 `BackpackSearchEntry.java` 与 `BackpackSearchTerms.java` 不含它；`BackpackSearchCompat.java` 确实含它（守住 FR-009）。用 `Path.of("src/main/java")` 相对路径读取

### Implementation for User Story 2

- [X] T014 [US2] 复核 `BackpackSearchEntry.java` 与 `BackpackSearchCompat.java` 的失败路径：版本过旧只记 INFO 不标记失败；注册异常与链接错误走 `IntegrationGuard.fail` 并由 `LoadReport.integrationFailed` 记带 `mcfloatingbackpack` 的 ERROR；失败后 `CompatGate.dedicatedEnabled("mcfloatingbackpack")` 为 false；没装背包时没有任何日志（依赖 T009）
- [ ] T015 [US2] 按 quickstart.md 第 5、6、7 节验证：去掉 `localRuntime` 行后 `runClient` 正常进世界且无新增日志，`jar` 内无对方类；旧版背包只有一条 INFO；装 Polyglot Tooltip 时不注册（SC-002）；运行 `./gradlew build` 后 `unzip -l build/libs/mcbilingual-*.jar | grep -c "pnnh/mcfloatingbackpack"` 为 `0`

**Checkpoint**: US1 与 US2 都可独立工作

---

## Phase 5: User Story 3 - 按模组 id 开关，并立即生效 (Priority: P2)

**Goal**: `compatModes` 里 `mcfloatingbackpack=Generic/Off` 关闭接入，改回 `Full` 或删除恢复；变化在下一次搜索生效，无需资源重载。

**Independent Test**: 放钻石镐，`zsg` 命中；写入 `mcfloatingbackpack=Generic` 并保存，不重载，`zsg` 不命中；改回 `Full`，命中（quickstart.md 第 4 节）。

### Tests for User Story 3

- [X] T016 [P] [US3] 在 `BackpackSearchTermsTest.java` 增加状态变化判断：`stateChanged` 在 false→true、true→false 时为真，相同时为假；并在 `src/test/java/pnnh/mcbilingual/compat/CompatGateTest.java` 或 `CompatListTest.java` 补一条断言：`mcfloatingbackpack` 作为 id 经 `CompatList.modeOf` 解析出 `Full`（未列出）、`Generic`、`Off`，且不影响 `jei`、`jade`、`ae2`、`integratedterminals`

### Implementation for User Story 3

- [X] T017 [US3] 在 `BackpackSearchCompat.java` 增加 `private static volatile boolean lastEnabled`：首次注册成功后写入当前 `CompatGate.dedicatedEnabled("mcfloatingbackpack")` 并调用 `CompatConfig.addAppliedListener(BackpackSearchCompat::onConfigApplied)`；`onConfigApplied` 重新计算启用状态，仅当 `BackpackSearchTerms.stateChanged(lastEnabled, now)` 为真时更新 `lastEnabled` 并用同一模组 id `mcbilingual` 重新注册（使对方丢弃缓存），不重复挂监听；回调内异常走 `IntegrationGuard.fail`。接入已失败则不再重新注册（依赖 T005、T008）
- [ ] T018 [US3] 按 quickstart.md 第 4 节验证：`Generic`、`Off` 保存后不重载即不命中，改回 `Full` 或删行恢复，`jei` 等其它 id 不受影响；对方一侧 `[compat] modLevels` 里 `mcbilingual=OFF` 时也不命中（SC-005）

**Checkpoint**: 三个故事都独立可用

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: 文档、描述与最终验证（FR-014）

- [X] T019 [P] 更新 `docs/MCBilingual.md` 的“4.4 兼容性范围”：说明装了 MCFloatingBackpack 时背包（含联合背包“全部”标签）搜索支持中文、英文、拼音；写明配置 id `mcfloatingbackpack`、`Full` 提供词、`Generic` 与 `Off` 都不提供；`Off` 不隐藏背包面板上的第二语言行；列出已知限制（只覆盖物品名，药水等按组件命名的物品只有物品本身名；`@模组`/`#标签`/`/hidden` 不使用这些词；声母模糊、混输、多音字）
- [X] T020 [P] 更新 `specs/008-compat-mode-config/contracts/compat-gates.md` 里的支持 id 列表，补上第五个 id `mcfloatingbackpack`，并注明 `Generic` 与 `Off` 同为不提供搜索词
- [X] T021 [P] 在 `src/main/templates/META-INF/neoforge.mods.toml` 的 `description` 追加一句背包搜索兼容的说明；如声明依赖，必须是 `type="optional"`、`versionRange="[0,)"`，`mandatory` 绝不能为 true
- [X] T022 [P] 在 `src/main/resources/assets/mcbilingual/lang/zh_cn.json` 与 `en_us.json` 的 `config.mcbilingual.compat_modes` 各补一句：`mcfloatingbackpack` 的 `Generic` 与 `Off` 只表示不提供背包搜索词，不隐藏背包面板上的第二语言行；保持 JSON 合法
- [X] T023 运行 `./gradlew test` 与 `./gradlew build`，确认现有测试全部通过（SC-004）且发布 jar 不含对方类；清理临时改动（如 T015 里注释掉的 `localRuntime`）
- [ ] T024 按 quickstart.md 完整走一遍第 1–7 节，确认 SC-001 至 SC-005

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: 无依赖，立即开始；T001 → T002 → T003
- **Foundational (Phase 2)**: 依赖 T002/T003；阻塞所有用户故事。T004、T005、T006 互相独立
- **US1 (Phase 3)**: 依赖 Phase 2。T007 可与 T008 并行（测试只用 T004）；T008 → T009 → T010 → T011
- **US2 (Phase 4)**: 依赖 US1 的 T009；T012、T013 可在 Phase 2 之后随时写
- **US3 (Phase 5)**: 依赖 T005、T008；T017 与 T008 同文件，需在其后
- **Polish (Phase 6)**: 依赖想交付的故事完成；T019–T022 互相独立

### User Story Dependencies

- **US1 (P1)**: Phase 2 后即可开始，无其它故事依赖
- **US2 (P1)**: 验证部分需要 US1 的代码存在；测试任务独立
- **US3 (P2)**: 在 US1 的 `BackpackSearchCompat` 之上扩展，但可独立验证

### Within Each User Story

- 测试先写、先确认失败再实现
- 纯逻辑 → 引用对方类型的类 → 入口 → 接入 `MCBilingual`
- 完成故事后立即做该故事的游戏内验证

### Parallel Opportunities

- Phase 2：T004、T005、T006 并行
- T007、T012、T013、T016 同属测试，涉及不同文件的可并行（T007/T012/T016 同在 `BackpackSearchTermsTest.java`，需串行写入）
- Phase 6：T019、T020、T021、T022 并行

---

## Parallel Example: Phase 2

```text
Task: "T004 新建 BackpackSearchTerms.java（纯逻辑）"
Task: "T005 在 CompatConfig.java 增加配置应用监听点"
Task: "T006 在 LoadReport.java 增加 integrationSkipped"
```

## Parallel Example: Polish

```text
Task: "T019 更新 docs/MCBilingual.md"
Task: "T020 更新 specs/008-compat-mode-config/contracts/compat-gates.md"
Task: "T021 更新 neoforge.mods.toml 描述"
Task: "T022 更新 lang/zh_cn.json 与 en_us.json 的配置说明"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. 完成 Phase 1 Setup
2. 完成 Phase 2 Foundational
3. 完成 Phase 3 US1
4. **停下验证**：`./gradlew test` 与 `runClient` 里搜索钻石镐
5. 可演示

### Incremental Delivery

1. Setup + Foundational → 依赖与纯逻辑就绪
2. US1 → 搜索命中（MVP）
3. US2 → 缺失与出错保护、包隔离测试
4. US3 → 配置开关并立即生效
5. Polish → 文档与最终验证

---

## Notes

- 只使用 MCFloatingBackpack 的公开接口 `BackpackSearchApi` 与 `SearchTermsProvider`；不修改其源码，不访问其内部成员
- 注册用的模组 id 是 `mcbilingual`，门禁与日志里的接入 id 是 `mcfloatingbackpack`，两者不要混用
- 提供者里不做 I/O、不阻塞、不访问世界、不自己缓存
- 拼音只通过搜索词出现，不进入任何显示文字
- 每完成一个任务或逻辑组就提交
