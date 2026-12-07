# Data Model: 浮动背包搜索的中英文与拼音兼容

本功能不新增持久数据，也不新增配置项。下面是运行期的几个概念。

## 接入 id

- 常量 `mcfloatingbackpack`：008 `compatModes` 里的键，也是 `IntegrationGuard` 与日志里使用的 id。
- 注册给对方时使用的模组 id 是 `mcbilingual`（对方的 `[compat] modLevels` 用它控制本模组）。两者不要混用。

## 接入状态（enabled）

一个布尔值，由下列条件合成，任一不满足即为 false：

| 条件 | 来源 |
| --- | --- |
| 008 状态为 `Full`（未列出也算 `Full`） | `CompatConfig.mode("mcfloatingbackpack")` |
| 接入没有失败过 | `IntegrationGuard.failed("mcfloatingbackpack")` |
| 没有让位的同类模组 | `RivalMods.isBlocked()` |

读取方式：`CompatGate.dedicatedEnabled("mcfloatingbackpack")`；纯值重载 `dedicatedEnabled(CompatMode, boolean failed, boolean rival)` 供单测使用。

## 上次注册时的状态（lastEnabled）

`BackpackSearchCompat` 里的一个 `volatile boolean`，记录最近一次注册（或重新注册）时的接入状态。

| 事件 | 动作 |
| --- | --- |
| 首次注册 | 读取当前接入状态，写入 `lastEnabled`，注册提供者 |
| `CompatConfig` 配置应用后回调，新状态等于 `lastEnabled` | 什么也不做 |
| 回调，新状态不等于 `lastEnabled` | 更新 `lastEnabled`，用同一模组 id 重新注册，使对方丢弃旧缓存 |
| 注册或回调抛异常 | `IntegrationGuard.fail`，之后接入状态恒为 false |

## 搜索词

对给定物品的搜索词就是 `ItemSearchIndex.terms(descriptionId)` 的结果，类型 `List<String>`：

- 来源：中文名、英文名、无声调全拼、首字母（没有中文名时没有拼音）。
- 性质：已小写、去空白、去重、不可变；每物品至多 4 个；英文名可含空格。
- 查不到、名字表未就绪、门禁关闭：空列表（`List.of()`）。

## 状态转移

```text
未加载对方 ──────────────────────────────▶ （什么都不发生）
已加载，apiVersion < 1 ───────────────────▶ INFO 一条，不注册
已加载，apiVersion ≥ 1 ──▶ 已注册(lastEnabled = 当前状态)
                              │  配置应用后状态变化
                              ▼
                          重新注册(lastEnabled = 新状态)
任何异常 ─────────────────────────────────▶ 失败（IntegrationGuard），提供者返回空
```
