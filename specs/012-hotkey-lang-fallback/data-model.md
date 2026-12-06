# Data Model: 热键主语言回退链

## Entities

### 纯简体表（Pure Zh）

| 字段 | 说明 |
|------|------|
| code | 固定 `zh_cn` |
| storage | 仅从 `lang/zh_cn.json`（及同码侧车）加载的键值 |
| 用途 | `translation(zh_cn, …)`、副行、搜索索引、`hasUsableText(zh_cn)` |

### 纯英文表（Pure En）

| 字段 | 说明 |
|------|------|
| code | 固定 `en_us` |
| storage | 仅从 `lang/en_us.json` 加载 |
| 用途 | `translation(en_us, …)`、副行、搜索索引、热键注入英文、`hasUsableText(en_us)` |

### 注入用简体表（Zh Inject）

| 字段 | 说明 |
|------|------|
| merge order | `en_us` → `zh_tw` → `zh_cn`（后者覆盖前者） |
| 有效查找 | 简体有则简体；否则繁体；否则英文；否则缺译（露键） |
| 用途 | **仅** `LanguageSwitch` 在目标为 `zh_cn` 时 `Language.inject` |
| 非用途 | 不得被副行 / `translation(zh_cn)` / 搜索索引读取 |

### 回退链（Fallback Chain）

概念实体，不是独立存储。

| 优先级（高→低） | 语言码 | 何时参与 |
|-----------------|--------|----------|
| 1 | `zh_cn` | 注入用简体表 |
| 2 | `zh_tw` | 同左；包缺失则该层为空 |
| 3 | `en_us` | 同左 |

热键目标为 `en_us` 时不使用此链。

## Relationships

```text
Resource reload
    ├── Pure Zh  ──► secondaryLines / search / hasUsableText(zh)
    ├── Pure En  ──► secondaryLines / search / hasUsableText(en) / inject(en)
    └── Zh Inject ──► inject(zh) only

LanguageSwitch.trySwitch
    ├── next == zh_cn → Zh Inject
    └── next == en_us → Pure En
```

## Validation Rules

1. `Zh Inject` 在 `ready == true` 且纯简体可用时必须非 null；若合并失败，切简体应失败或降级策略在实现任务中写明并保持「不崩溃」。
2. `clientLanguage(zh_cn)`（若保留）与副行路径必须仍返回 **Pure Zh**，不得返回 `Zh Inject`。
3. `LanguageCycle` 输出集合仍仅为 `{zh_cn, en_us}`。
4. 资源重载后三张表一起替换；热键不得持有过期表引用（与现网 `volatile` 表字段一致）。

## State Transitions

| 事件 | 表状态 | 界面 Language |
|------|--------|----------------|
| 资源加载完成 | Pure Zh / Pure En / Zh Inject 就绪 | 仍为 options 当前语言（可能尚未 inject 本模组表） |
| 热键 → zh_cn | 表不变 | inject(Zh Inject)，options=`zh_cn` |
| 热键 → en_us | 表不变 | inject(Pure En)，options=`en_us` |
| 资源包重载 | 三表重建 | 由原版/现有逻辑处理；本功能不另开重载 |
