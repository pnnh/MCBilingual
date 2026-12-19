## 安装与使用 / Installation

| File | Environment | Description |
| ---- | ----------- | ----------- |
| `mcbilingual-{{version}}.jar` | Minecraft 1.21.1 / NeoForge 21.1.251+ | 仅客户端 / Client only |

请只将本模组放进**客户端**的 `mods/` 文件夹。专用服务器不需要安装。推荐同时安装中文语言资源包，以便第二语言行和搜索词有完整译名。
Install this mod only in the **client** `mods/` directory. A dedicated server does not need it. A Chinese language pack is recommended so secondary lines and search terms have complete names.

Jade、JEI、AE2、Integrated Terminals、MCFloatingBackpack、JourneyMap 以及本机 Ollama 都是可选的。未安装时，原版提示框、搜索和语言切换仍可使用。
Jade, JEI, AE2, Integrated Terminals, MCFloatingBackpack, JourneyMap, and a local Ollama install are optional. Vanilla tooltips, search, and language switching still work when they are absent.

## 构建溯源 / Build provenance

所有 Release 附件均包含官方 GitHub Artifact Attestation（基于 Sigstore OIDC 的可信来源证明）。
可在终端中使用官方 GitHub CLI 验证构建产物的真实性与未经篡改：
Every release asset ships with a GitHub Artifact Attestation, verifiable with the GitHub CLI:

```bash
gh attestation verify mcbilingual-{{version}}.jar --repo {{repository}}
```
