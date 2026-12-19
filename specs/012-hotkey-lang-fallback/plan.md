# Implementation Plan: 热键主语言回退链

**Branch**: `012-hotkey-lang-fallback` | **Date**: 2026-12-06 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/012-hotkey-lang-fallback/spec.md`

## Summary

热键切到简体时，当前注入的是**纯** `zh_cn` 表，缺少原版「先叠 `en_us`」回退，导致词缀等缺简体键露出 raw key。本功能在资源加载阶段额外预建一份**注入用**简体表：`en_us` → `zh_tw` → `zh_cn`（后者覆盖前者）。`LanguageSwitch` 切到简体时注入该表；切到英文仍注入纯 `en_us`。副行查找继续只用纯 `zh_cn` / 纯 `en_us`，避免英文冒充中文副行。热键路径不重读语言文件、不完整资源重载。

## Technical Context

**Language/Version**: Java 21，Minecraft 1.21.1，NeoForge 21.1.251

**Primary Dependencies**: `003-language-hotkey`（`LanguageSwitch` / `LanguageCycle`），`001` 的 `LanguageTexts`。不新增模组依赖；不依赖 Language Reload。

**Storage**: 无新持久化。主语言仍写原版 `options.languageCode`。

**Testing**: 加载顺序与「纯表 vs 注入表」分流用 JUnit（可对 `ClientLanguage` 合并语义做轻量夹具，或测包装 API）。端到端见 [quickstart.md](quickstart.md) + `./gradlew runClient`。

**Target Platform**: Minecraft 1.21.1 客户端

**Project Type**: 客户端模组

**Performance Goals**: 热键仍满足 003 的一秒内刷新；回退合并只发生在 `LanguageTexts` 的 prepare/apply（资源重载），按键仅换引用。

**Constraints**: 热键循环仍只有 `zh_cn` / `en_us`。`zh_tw` 仅作注入回退层，不进循环。缺 `zh_tw` 时降级为 `en_us` → `zh_cn`。缺 `en_us` 时行为与 003 缺包一致。

**Scale/Scope**: 改动集中在 `language` 包表加载与 `LanguageSwitch` 取表；不改热键绑定、刷新列表或双语副行策略本身。

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原则 | 结果 |
| --- | --- |
| I. Client Only | 通过。只改客户端语言表组装与注入。 |
| II. Game Language Packs Outside | 通过。仍从已加载资源读 `zh_cn` / `zh_tw` / `en_us`，不打包译文。 |
| III. Own the Behavior | 通过。沿用现有热键注入；对齐原版 `LanguageManager` 叠表思路，不引入 Language Reload。 |
| IV. Two Languages Until Expanded | 通过。可切换主语言仍仅 `zh_cn` / `en_us`。`zh_tw` 仅是简体注入表的缺键回退层，规格已写明不进热键循环。 |
| V. Verify in a Client Session | 通过。分流与缺包降级可单测；露键修复与副行不污染由 quickstart 客户端验证。 |

Phase 1 之后复检：仍通过。多持有一份合并 `ClientLanguage` 是实现手段，不扩大用户可选语言集合。

## Project Structure

### Documentation (this feature)

```text
specs/012-hotkey-lang-fallback/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── hotkey-lang-fallback.md
└── tasks.md                 # /speckit-tasks（本命令不创建）
```

### Source Code (repository root)

```text
src/main/java/pnnh/mcbilingual/
├── language/
│   ├── LanguageCodes.java      # 可增加 ZH_TW 常量；isChinese 仍只认 zh_cn
│   └── LanguageTexts.java      # 纯表 + 注入用简体合并表；clientLanguageForInject
└── switchlang/
    └── LanguageSwitch.java     # 切简体时取注入表，切英文仍取纯 en_us

src/test/java/pnnh/mcbilingual/language/
└── (unit tests for load chain / inject vs secondary table selection)
```

**Structure Decision**: 合并逻辑放在 `LanguageTexts`（资源监听已在此）。`LanguageSwitch` 只改「取哪一张表注入」，不在按键路径 `loadFrom`。

## Complexity Tracking

无。
