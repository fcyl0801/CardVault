# CardVault · 电子卡包

> 离线 Android 电子银行卡包：拍照 OCR 录入卡号 / 有效期 / CVV，本地 AES-256-GCM 加密保存，支持自定义卡面、三语界面、加密备份。
> **完全离线**——不申请 `INTERNET` 权限，仅申请 `CAMERA`，所有数据只保存在本机应用私有目录。

**状态 / Status**：目前仅支持 **Android**（Android 8.0 / API 26 及以上）；iOS / 桌面端暂不支持。
**Android only for now** (Android 8.0+, API 26+). iOS / desktop are not supported yet.

---

## 中文

### 功能

- **离线 OCR**：Sauvola 局部二值化 + 20×36 模板匹配（`assets/digits.bin`，12 体数字模板）+ 多阈值投票；候选合法性判决层拒绝 17/18 位截断假号；背面为卡号 / 有效期 / CVV 权威，正面只判卡组织 / 卡种。
- **卡包管理**：搜索、按银行分组、60+ 家银行库、7 种卡组织、Luhn 校验、颜色标签、备注。
- **卡面 DIY**：4 套配色、5 种底纹、本地图片自定义；列表、详情、预览三处同步。
- **原图保留与导出**：保留拍摄的原始高清照片，详情页可一键导出 / 分享。
- **外观与语言**：6 种顶部色块（默认纯黑）、主页背景图（同步应用到 PIN 界面）、简体中文 / English / 日本語。
- **安全**：6 位 PIN；PBKDF2-HMAC-SHA256(150k) → AES-256-GCM 加密卡片数据，AndroidKeyStore 快捷解锁；切后台自动锁定、5 次错误锁定 30 秒；CVV 默认打码、查看需系统锁屏验证；FLAG_SECURE 防截屏；剪贴板 30 秒自动清空；长按 1.5 秒紧急清空；`.cvault` 加密备份导出 / 导入；root 警告。

### 权限与隐私

| 项 | 值 |
|---|---|
| 权限 | 仅 `android.permission.CAMERA` |
| 网络 | 无 `INTERNET` 权限（Manifest 显式 `tools:node="remove"`），无任何网络访问代码 |
| 备份 | `allowBackup=false`，排除云备份与设备迁移 |
| 数据 | 全部在应用私有 `filesDir`；`cards.enc` 为 AES-256-GCM 加密 |

安全边界与已知限制见 [`HANDOVER.md`](HANDOVER.md) 第 6 节。

### 下载

- 从 **GitHub Releases** 下载 `CardVault-v1.0.3.apk`（Android 8.0+）。
- 或自行构建（见下）。

> ⚠️ 这是个人项目，不是银行官方应用；OCR 结果仅供参考，请以人工核对为准。

### 构建

环境：JDK 17、Android SDK（compileSdk 34，build-tools 34.0.0）。工程路径含中文时 `gradle.properties` 里的 `android.overridePathCheck=true` 已处理。

```bat
:: 调试包（debug 签名，可随意覆盖安装）
gradlew.bat assembleDebug --offline

:: 正式包（R8 压缩 + 资源裁剪 + release 签名）
gradlew.bat assembleRelease --offline
```

- `local.properties` 需自行创建并写入 `sdk.dir=...`（不入库）。
- release 签名读取根目录 `keystore.properties`（模板见 `keystore.properties.example`，**不入库**）；缺失时会回退 debug 签名。
- 产物：`app/build/outputs/apk/release/app-release.apk`（v1.0.3 约 2.1 MB）。
- `gradlew` 首次运行需联网下载 Gradle 8.7 发行包。

### 目录

```
app/src/main/java/com/cardvault/app/
  MainActivity.kt    入口与全部界面（列表/录入/详情/DIY/设置/弹窗）
  CardImage.kt       OCR 引擎与图片存取
  VaultCrypto.kt     加密 / PIN / Keystore / 加密备份 / root 检测
  VaultData.kt       数据模型 / 银行与卡组织表 / 设置
  CardArt.kt         卡面绘制
  LockScreens.kt     PIN 设置页 / 锁屏页 / 数字键盘
  CameraCapture.kt   CameraX 拍照页
  Strings.kt         中/英/日 文案
app/src/main/assets/digits.bin   OCR 数字模板库
HANDOVER.md          维护交接文档（模块接口清单 / 数据布局 / 扩展指引）
```

### 开发约定

- 源码只写英文、不加注释。
- 无 `INTERNET`、仅 `CAMERA`、`allowBackup=false`、`FLAG_SECURE` 为硬约束，改动需保持。
- 发布签名必须沿用同一把 release key，否则无法覆盖升级；密钥不提交仓库。

### 许可

[PolyForm Noncommercial License 1.0.0](LICENSE) —— 个人 / 非商业用途可自由使用、修改、分享；**禁止任何商业使用**（商用请先联系作者）。

> 如果这个项目对你有用，点个 ⭐ 就是最好的支持。

### 免责声明

本项目为个人离线工具，OCR 结果仅供参考，请以人工核对为准；请勿用于任何违法违规用途。

---

## English

### What is it

CardVault is an **offline Android bank-card vault**: photograph a card, let on-device OCR fill in the number / expiry / CVV, and keep everything encrypted on your phone. It ships with no `INTERNET` permission and no network code.

**Android only for now** (Android 8.0 / API 26+); iOS and desktop are not supported yet.

### Features

- **Offline OCR** — Sauvola local thresholding + 20×36 digit template matching (`assets/digits.bin`) + multi-threshold voting; rejects truncated 17/18-digit false hits; the card back is the source of truth for number / expiry / CVV, while the front only identifies network / type.
- **Card management** — search, group by bank, 60+ banks, 7 card networks, Luhn check, color labels, notes.
- **Custom card faces** — 4 color schemes, 5 patterns, or your own local image; synced across list, detail and preview.
- **Original photo kept** — original full-resolution photo retained; export / share from the detail page.
- **Look & languages** — 6 top accent colors (black by default), home background image, Simplified Chinese / English / Japanese.
- **Security** — 6-digit PIN; PBKDF2-HMAC-SHA256 (150k) → AES-256-GCM; AndroidKeyStore quick unlock; auto-lock on background, 5 wrong attempts → 30 s lockout; CVV masked by default and shown only after system lock-screen auth; FLAG_SECURE; clipboard cleared after 30 s; long-press 1.5 s emergency wipe; `.cvault` encrypted backup export / import; root warning.

### Permissions & privacy

| Item | Value |
|---|---|
| Permission | `android.permission.CAMERA` only |
| Network | No `INTERNET` permission (explicitly removed with `tools:node="remove"`), no networking code |
| Backup | `allowBackup=false`, cloud backup & device transfer excluded |
| Data | All inside the app-private `filesDir`; `cards.enc` is AES-256-GCM encrypted |

See section 6 of [`HANDOVER.md`](HANDOVER.md) for the security boundary and known limitations.

### Download

- Grab `CardVault-v1.0.3.apk` from **GitHub Releases** (Android 8.0+).
- Or build it yourself (below).

> ⚠️ Personal project, not an official banking app; OCR results are for reference only — always verify by hand.

### Build

Requirements: JDK 17, Android SDK (compileSdk 34, build-tools 34.0.0).

```bat
gradlew.bat assembleDebug --offline
gradlew.bat assembleRelease --offline
```

- Create `local.properties` with `sdk.dir=...` (not committed).
- Release signing reads `keystore.properties` (see `keystore.properties.example`, **not committed**); falls back to debug signing if absent.
- Output: `app/build/outputs/apk/release/app-release.apk` (~2.1 MB for v1.0.3).

### Development notes

- Source code is English-only with no comments.
- Hard constraints: no `INTERNET`, only `CAMERA`, `allowBackup=false`, `FLAG_SECURE` — keep them in every change.
- Release builds must keep using the same release key or users can't upgrade in place; never commit keys.

### License

[PolyForm Noncommercial License 1.0.0](LICENSE) — free to use, modify and share for **noncommercial** purposes only. **Commercial use is not allowed** (contact the author first).

> If this project helps you, a ⭐ is the best way to say thanks.

### Disclaimer

Personal offline tool; OCR results are reference only — verify by hand. Do not use for any illegal purposes.
