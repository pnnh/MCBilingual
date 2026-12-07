# Contract: 背包搜索词提供者

本文描述本模组对外做什么、依赖对方什么。对方接口以 MCFloatingBackpack 的 `docs/api/search-terms.md`（版本 1）为准，冲突时以对方为准。

## 本模组依赖的对方接口（只用这些）

包 `pnnh.mcfloatingbackpack.api`：

```java
@FunctionalInterface
public interface SearchTermsProvider {
    Collection<String> termsFor(ItemStack stack);
}

public final class BackpackSearchApi {
    public static int apiVersion();
    public static void registerSearchTermsProvider(String modId, SearchTermsProvider provider);
}
```

本模组依赖的对方行为：

- `apiVersion()` 是运行期方法；本模组在注册前检查 `>= 1`。
- 提供者只在客户端渲染线程、搜索框里有非空查询时被调用；入参是数量为 1 的拷贝。
- 答案按"物品 + 数据组件（不含数量）"缓存，空答案也缓存；资源重载与同一模组 id 的重新注册会清空缓存。
- 每个词转小写后做子串包含；个数上限 64，单词上限 128 字符。
- 异常只影响那一个物品；同种异常记一次 WARN，累计 20 次后本会话停用。
- 玩家在对方配置 `[compat] modLevels` 里把 `mcbilingual` 设为 `GENERIC` 或 `OFF` 时，提供者不被调用。

## 本模组提供的行为

### 注册

| 项 | 内容 |
| --- | --- |
| 触发 | `FMLClientSetupEvent`，且 `ModList.isLoaded("mcfloatingbackpack")` |
| 模组 id | `mcbilingual` |
| 前置检查 | `apiVersion() >= 1`，否则不注册，只记一条 INFO |
| 失败 | 任何异常或链接错误：`IntegrationGuard.fail("mcfloatingbackpack", …)`，不影响其它功能 |

### 提供者

对物品 `stack`：

1. 接入状态为 false（008 非 `Full`、接入已失败、有让位模组）：返回空集合。
2. 否则返回 `ItemSearchIndex.terms(stack.getItem().getDescriptionId())`，原样，不复制，不加工，不自己缓存。
3. 提供者内任何异常：`IntegrationGuard.fail("mcfloatingbackpack", …)`，返回空集合，不向对方抛出。

返回的词：中文名、英文名、无声调全拼、首字母；已小写、去重；英文名可含空格；每物品至多 4 个。

### 配置

| `compatModes` 里的写法 | 含义 |
| --- | --- |
| 未列出 / `mcfloatingbackpack=Full` | 提供搜索词 |
| `mcfloatingbackpack=Generic` | 不提供搜索词 |
| `mcfloatingbackpack=Off` | 不提供搜索词；**不**隐藏背包面板上的第二语言行 |

保存配置后，接入状态若变化，本模组用同一模组 id 重新注册一次使对方缓存失效；下一次搜索即按新状态取词。其它四个 id 不受影响。

### 不做什么

- 不改变对方显示的名字、结果顺序、语法含义或高亮方式。
- 不影响对方的 `@模组`、`#标签`、`/hidden` 过滤（这些不使用提供者的词）。
- 不区分药水等按数据组件命名的物品；只给物品本身的名字的词。
- 不提供声母模糊、混输、多音字。
- 不修改对方的任何源码，不访问对方的内部类。
