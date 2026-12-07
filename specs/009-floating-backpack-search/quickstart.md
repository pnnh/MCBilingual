# Quickstart: 验证浮动背包搜索兼容

契约见 [contracts/backpack-search-provider.md](contracts/backpack-search-provider.md)，状态见 [data-model.md](data-model.md)。

## 前置

- 网络可访问 GitHub（首次构建会下载 `mcfloatingbackpack-0.2.0.jar` 到 Gradle 缓存）。
- `gradle.properties` 里 `mcfloatingbackpack_version=0.2.0`。
- 开发客户端已有中文语言包（沿用现有的 `downloadLanguagePack`），否则中文名和拼音词为空。

## 1. 自动化测试

```bash
./gradlew test
```

预期：全部通过。其中新增的 `BackpackSearchTermsTest` 与 `PackageIsolationTest` 覆盖词集、版本判断、门禁与状态变化、包隔离；原有测试不受影响。

## 2. 构建确认依赖没有进发布 jar

```bash
./gradlew build
unzip -l build/libs/mcbilingual-*.jar | grep -c "pnnh/mcfloatingbackpack"
```

预期：计数为 `0`（对方的类不在发布 jar 里）。

## 3. 开发客户端：装有背包（主路径）

```bash
./gradlew runClient
```

进入创造模式世界，按 `B`（默认）打开背包面板，放入钻石镐、金苹果、橡木原木、圆石、面包、铁锭、红石、青金石、鞘翅、下界合金锭，点放大镜打开搜索。

| 步骤 | 预期 |
| --- | --- |
| 主语言英文，输入 `钻石`、`zsg`、`zuanshigao`、`diamond` | 钻石镐每次都命中 |
| 切到中文（热键），不重载资源，输入 `diamond` | 命中；结果不变 |
| 输入 `diamond pickaxe`（带引号与不带各一次） | 命中 |
| 对 10 种物品各用中文、英文、全拼、首字母搜一次 | 40 次全部命中（SC-001） |
| 背包里显示的名字 | 仍是当前主语言，没有拼音 |
| 药水物品输入 `药水` | 命中；`夜视` 不要求命中 |
| 穿上联合背包，打开"全部"标签，输入 `zsg` | 各成员背包里的钻石镐命中；无可见卡顿（SC-003） |
| 日志 | 有对方的一条"registered … mcbilingual"INFO；没有本模组的 ERROR |

## 4. 改配置立即生效

编辑 `run/config/mcbilingual-client.toml`，把 `compatModes` 写成 `["mcfloatingbackpack=Generic"]` 并保存，**不要**重载资源，也不要重进世界：

| 步骤 | 预期 |
| --- | --- |
| 搜索 `zsg`、`diamond`（主语言中文时） | 不命中；背包自己的当前语言搜索仍可用 |
| 改成 `Off` 保存 | 同上，不命中；背包面板上的第二语言行不受影响（已知限制） |
| 删掉该行或改回 `Full` 保存 | 下一次搜索恢复命中 |
| 同时装有 JEI | `jei` 的搜索不受这一行影响 |

在背包一侧的 `config/mcfloatingbackpack-client.toml` 的 `[compat] modLevels` 里设 `mcbilingual=OFF`：搜索不再命中另一种语言与拼音；改回后恢复。

## 5. 没装背包

临时在开发运行里去掉对方（把 `build.gradle` 里 `localRuntime` 那一行注释掉再 `runClient`）：

| 预期 |
| --- |
| 客户端正常进入世界；日志没有与 `mcfloatingbackpack` 有关的新增内容；其它集成与提示不变（SC-002） |

## 6. 版本过旧或接口缺失（可选）

用一个不含 `pnnh.mcfloatingbackpack.api` 的旧版 jar 当 `localRuntime`：日志里只有一条说明性 INFO，客户端正常进入世界，不出现 ERROR。

## 7. 同类模组让位

装上 Polyglot Tooltip 或 Language Reload：本模组整体让位，不注册提供者，背包搜索回到只按当前语言显示名与注册名。
