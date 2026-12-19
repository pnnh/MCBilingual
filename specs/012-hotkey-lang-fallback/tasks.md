# Tasks: 热键主语言回退链

**Input**: Design documents from `/specs/012-hotkey-lang-fallback/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Tests**: 规格未强制 TDD；plan 要求对「纯表 vs 注入表」分流做轻量 JUnit。客户端露键/副行用手测（quickstart）。

**Organization**: 按用户故事分组；MVP = US1（热键简体注入带回退）。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 可并行（不同文件、无未完成依赖）
- **[Story]**: US1 / US2 / US3
- 描述含确切路径

---

## Phase 1: Setup

**Purpose**: 对齐现有热键与语言表代码，确认改动面

- [x] T001 通读 `src/main/java/pnnh/mcbilingual/language/LanguageTexts.java`、`LanguageCodes.java`、`switchlang/LanguageSwitch.java`，对照 `specs/012-hotkey-lang-fallback/data-model.md` 标出注入 API 插入点

---

## Phase 2: Foundational (Blocking)

**Purpose**: 三表模型与分流 API；完成前不得改热键行为

**⚠️ CRITICAL**: 阻塞全部用户故事

- [x] T002 [P] 在 `src/main/java/pnnh/mcbilingual/language/LanguageCodes.java` 增加 `ZH_TW = "zh_tw"`；`isChinese` 仍只认 `zh_cn`
- [x] T003 扩展 `LanguageTexts.Loaded` 与实例字段，增加 `chineseForInject`（`ClientLanguage`），`prepare`/`apply` 写入；`ready` 语义不变
- [x] T004 在 `LanguageTexts.load` 旁增加合并加载：`ClientLanguage.loadFrom(resourceManager, List.of(LanguageCodes.EN_US, LanguageCodes.ZH_TW, LanguageCodes.ZH_CN), false)` 赋给注入表；纯表仍各 `List.of(单码)`
- [x] T005 新增 `LanguageTexts.clientLanguageForInject(String languageCode)`：`zh_cn` → `chineseForInject`，`en_us` → 纯英文；其它/`!ready` → null。既有 `clientLanguage` / `translation` / `hasUsableText` MUST 仍只读纯表
- [x] T006 `apply` 日志区分纯简体与注入表（例如各打一条 apple 或表非空标志），便于确认重载时合并成功

**Checkpoint**: 资源重载后内存中同时有 Pure Zh、Pure En、Zh Inject；副行 API 未改行为

---

## Phase 3: User Story 1 - 热键切中文不再露键 (Priority: P1) 🎯 MVP

**Goal**: 热键切到简体时注入带回退的简体表，缺简体键回退繁体再英文

**Independent Test**: 热键英→简后，仅有英文的词缀主标题显示英文名而非 raw key（quickstart A）

- [x] T007 [US1] 修改 `src/main/java/pnnh/mcbilingual/switchlang/LanguageSwitch.java`：`trySwitch` 用 `clientLanguageForInject(next)` 取表再 `install`，不再用 `clientLanguage(next)` 注入
- [x] T008 [US1] 确认 `hasUsableText(next)` 仍基于纯表（003 缺包规则）；缺 `zh_tw` 不阻止切到 `zh_cn`
- [ ] T009 [US1] 按 `specs/012-hotkey-lang-fallback/quickstart.md` 检查 A（及可选 E）：热键回简体后词缀不露键；无完整资源重载 — **待本机 `runClient`（Gradle SSL 阻塞 CI 式构建时需本地再跑）**

**Checkpoint**: US1 可独立验收；MVP 可停于此

---

## Phase 4: User Story 2 - 双语副行不被污染 (Priority: P2)

**Goal**: 副行/搜索仍只读纯简体与纯英文

**Independent Test**: 主语言英文时中文副行正确；仅有英文的键不冒充中文副行（quickstart C）

- [x] T010 [P] [US2] 审计 `LanguageTexts.secondaryLines*`、`ItemSearchIndex`、`FluidSearchIndex`、`ComponentSentences`：确认只经 `clientLanguage`/`translation`，无调用 `clientLanguageForInject`
- [x] T011 [US2] 在 `src/test/java/pnnh/mcbilingual/language/` 增加分流单测（或纯函数测注入码列表顺序 / mock 表选择）：断言「副行用码」与「注入用码」分离；`LanguageCycle` 仍不含 `zh_tw`
- [ ] T012 [US2] 按 quickstart C 手测：英文主语言下 10 个中英不同物品副行为中文；无简体键不出现英文冒充中文副行 — **待本机 `runClient`**

**Checkpoint**: US1+US2 同时成立

---

## Phase 5: User Story 3 - 热键仍然即时 (Priority: P3)

**Goal**: 回退只在资源加载合并；按键不扫语言 JSON、不完整重载

**Independent Test**: 打开背包热键中英往返，≤1s 更新且无重载画面（quickstart D）

- [x] T013 [US3] 复查 `LanguageSwitch.install` / `trySwitch`：无 `loadFrom`、无 `reloadResourcePacks`、无 `onResourceManagerReload`
- [ ] T014 [US3] 按 quickstart D 手测；可选 quickstart B（有 `zh_tw` 时繁体优先于英文） — **待本机 `runClient`**

**Checkpoint**: 全部用户故事可独立说明通过

---

## Phase 6: Polish & Cross-Cutting

- [x] T015 [P] 若 `docs/MCBilingual.md` 或 `docs/plan/languagereload.md` 提及热键语言表，补一句「简体注入含 zh_tw→en_us 回退；副行仍用纯表」
- [x] T016 将 `specs/012-hotkey-lang-fallback/spec.md` Status 更新为与实现一致（实现并手测通过后）
- [ ] T017 跑 `./gradlew test`（含 T011）与 `./gradlew runClient` 对照 quickstart 总表勾选 — **本环境 Gradle wrapper SSL 失败；请本地执行 `./gradlew test` 与 quickstart**

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (T001)** → **Foundational (T002–T006)** → **US1 (T007–T009)** → **US2 (T010–T012)** / **US3 (T013–T014)** → **Polish (T015–T017)**
- US2 依赖 Foundational 的分流 API；建议在 US1 接线后再审计，避免误用旧注入路径
- US3 可与 US2 并行（不同关注点），但都依赖 T007 已改 Switch

### User Story Dependencies

| Story | 依赖 | 独立验收 |
|-------|------|----------|
| US1 | Foundational | 热键简体注入回退、不露键 |
| US2 | Foundational + 建议 US1 已接线 | 副行纯表、单测分流 |
| US3 | US1 接线 | 热键无重载、≤1s |

### Parallel Opportunities

- T002 可与 T001 后立刻做；T003–T005 同文件宜串行
- T010 [P] 与 T013 可并行（审计不同文件）
- T015 [P] 文档与 T011 测试可并行

### Parallel Example: After Foundational

```text
# 接线 MVP
T007 LanguageSwitch → clientLanguageForInject

# 随后可并行
T010 审计副行调用方
T013 复查 Switch 无 loadFrom
T015 文档一句
```

---

## Implementation Strategy

### MVP First (US1 only)

1. T001–T006 建好三表与 `clientLanguageForInject`
2. T007–T009 热键注入 + quickstart A
3. **STOP**：演示热键回简体后词缀不露键

### Incremental

1. US2：锁住副行纯表 + 单测  
2. US3：性能/无重载手测  
3. Polish：文档与 Status

---

## Notes

- 契约：`specs/012-hotkey-lang-fallback/contracts/hotkey-lang-fallback.md`
- 不把 `zh_tw` 加入 `LanguageCycle`；不改热键绑定
- 缺 `zh_tw` 时三码 `loadFrom` 自然降级为 en→zh，无需单独分支除非日志需要
