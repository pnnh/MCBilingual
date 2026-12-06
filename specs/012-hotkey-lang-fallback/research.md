# Research: 热键主语言回退链

## 注入表如何叠回退

- **Decision**: 资源加载时用 `ClientLanguage.loadFrom(resourceManager, List.of("en_us", "zh_tw", "zh_cn"), false)` 预建**注入用简体表**。列表从前到后合并、后者覆盖前者，因此查找效果为简体 → 繁体 → 英文。
- **Rationale**: 与原版 `LanguageManager.onResourceManagerReload`「先 `en_us` 再选中语言」同一 API；在中间插入 `zh_tw` 即可满足规格，无需自写 Map 合并或按键时读盘。
- **Alternatives considered**: 按键时 `onResourceManagerReload`——会重新解析 JSON，违背「热键仍快」。运行时 `putAll` 合并已加载的纯表——可行，但 `loadFrom` 三码一次更贴近原版并带上 NeoForge `I18nManager` 侧车译文。只叠 `en_us` 不叠 `zh_tw`——不满足用户选定的繁体优先。

## 纯表与注入表分流

- **Decision**: `LanguageTexts` 继续持有纯 `zh_cn`、纯 `en_us`（各 `List.of(code)`），供 `translation` / 副行 / 搜索索引。另持有 `chineseForInject`（三码合并）。新增明确 API（例如 `clientLanguageForInject(code)`）：`zh_cn` → 注入表；`en_us` → 纯英文表。`LanguageSwitch.install` 只通过该 API 取表。现有 `clientLanguage` / `translation` 行为不变，仍指向纯表。
- **Rationale**: 规格 FR-002 / FR-009 要求副行不被回退污染。若 `translation(zh_cn, key)` 读到合并表，英文缺译键会以英文冒充「中文副行」。
- **Alternatives considered**: 所有调用方都改成带 flag 的查找——面大、易漏。注入时现场合并两份纯表——按键多一次大 Map 拷贝，且繁体仍要第三份源。

## 缺繁体 / 缺英文

- **Decision**: `prepare` 中若 `zh_tw` 无任何条目可视为空层：仍调用三码 `loadFrom`（原版对缺失 lang 文件是跳过/警告），结果等价于 `en_us` → `zh_cn`。若英文也不可用，注入表可能几乎只有简体或为空；`hasUsableText(zh_cn)` 继续以**纯简体表**是否有可用文案为准（与 003 一致），不因缺繁体拒绝切换。
- **Rationale**: FR-005 要求无繁体时仍回退英文且热键可用。不把 `zh_tw` 列入 `hasUsableText` 判定。
- **Alternatives considered**: 缺 `zh_tw` 时改走两码 `loadFrom(en_us, zh_cn)`——可选优化，但三码路径已处理缺失文件，优先实现简单。缺英文则禁止切简体——过严，违背 003 缺包可进世界。

## 英文注入是否叠中文

- **Decision**: 不。热键切 `en_us` 仍注入纯英文表。
- **Rationale**: FR-006；英文已是原版底表，叠中文会污染英文主界面。
- **Alternatives considered**: 对称地为英文建 `zh_cn` 回退——规格明确排除。

## 宪法「仅中英」与 zh_tw

- **Decision**: `zh_tw` 不进入 `LanguageCycle`，不作为 `options.languageCode` 的目标值（热键仍只写 `zh_cn` / `en_us`）。`LanguageCodes.isChinese` 继续只认 `zh_cn`。
- **Rationale**: 宪法 IV 限制的是**可切换主语言集合**；本规格把繁体限定为缺键回退层，并由 feature spec 显式批准。
- **Alternatives considered**: 把繁体加入热键三态循环——超出本功能范围。

## 组件型语言条目

- **Decision**: 继续依赖 `ClientLanguage.loadFrom` 的合并结果（含 NeoForge component storage）。不在本功能单独重写 `getComponent` 回退。
- **Rationale**: 注入整张表后，原版 `Language` / `I18n` 解析嵌套 `TranslatableContents`（词缀 + 物品名）时自然走合并后的 `getOrDefault`。
- **Alternatives considered**: 在副行 `SentenceResolver` 里补词缀——修不到主标题（主标题不由本模组重写）。
