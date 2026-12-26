# CardVault（电子卡包）开发与维护交接文档

> 版本：v1.0.3（versionCode 15） · 包名：`com.cardvault.app` · 归档日期：2026-12-26
> 语言：Kotlin + Jetpack Compose（Material3） · 单模块 Android 工程（`:app`）
> 运行环境：完全离线，**无 INTERNET 权限**，仅 `CAMERA` 权限

---

## 1. 工程速览

| 项 | 值 |
|---|---|
| 包名 / applicationId | `com.cardvault.app` |
| minSdk / targetSdk / compileSdk | 26 / 34 / 34 |
| AGP / Gradle / Kotlin | 8.3.2 / 8.7 / 1.9.23 |
| Compose Compiler | 1.5.11（Compose BOM 2023.10.01） |
| JDK | 17 |
| 第三方依赖 | core-ktx 1.12.0、activity-compose 1.8.2、lifecycle-runtime-ktx 2.7.0、compose ui / material3、coroutines 1.7.3、CameraX 1.3.2 |
| 应用代码量 | 9 个 Kotlin 文件，约 4,800 行（全部英文代码，无注释） |
| OCR 资源 | `app/src/main/assets/digits.bin`（约 20 KB 离线数字模板库） |

## 2. 构建方式

```bat
:: 方式一（推荐，已带 Gradle Wrapper）
cd CardVault
gradlew.bat assembleDebug --offline

:: 方式二（本机装有 Gradle 8.7 时）
gradle assembleDebug --offline
```

- debug 产物：`app/build/outputs/apk/debug/app-debug.apk`（仅开发调试用，不要外发）
- release 产物：`app/build/outputs/apk/release/app-release.apk`（对外发布用）

```bat
:: 正式包（R8 混淆压缩 + 资源裁剪 + release 签名）
gradlew.bat assembleRelease --offline
:: 产物：app/build/outputs/apk/release/app-release.apk
```
- `gradlew` 首次运行需要联网下载 Gradle 8.7 发行包；离线机器或没有 wrapper 缓存时仍用本机 Gradle（见上）。
- `local.properties` 未入包（含本机 SDK 路径）。机器上需有 Android SDK（自行改 `sdk.dir` / 设 `ANDROID_HOME`）。
- `settings.gradle.kts` 仓库已配阿里云镜像 + google/mavenCentral；离线构建靠本机 Gradle 缓存（首次换机联网构建一次即可生成缓存）。
- `gradle.properties` 里 `android.overridePathCheck=true`：工程路径含中文时 AGP 8.3 必需。
- **签名配置**：release 签名从工程根目录 `keystore.properties` 读取（`storeFile` / `storePassword` / `keyAlias` / `keyPassword`；已在 `.gitignore`，**绝不提交 GitHub**；模板见 `keystore.properties.example`）。正式密钥（jks）**不要放进仓库**，请自行放在仓库之外的目录并妥善备份；**jks 文件与 keystore.properties（含密码）必须一起私下备份**，丢了就没法给已安装用户发覆盖升级。
- `keystore.properties` 不存在时（如协作者 clone 后直接构建），release 会自动回退 debug 签名，仅供本地验证，不可作为发布包。
- `app/build.gradle.kts` 的 `lint { checkReleaseBuilds = false }` 是为离线构建关闭 lintVital；联网环境可去掉后单独跑 lint。
- debug 构建仍用本机 debug 签名，开发期可随意覆盖安装。**debug 签名与 release 签名不同，不可互相覆盖升级**：迁移步骤 = 旧版内导出加密备份（设置 → 导出加密备份）→ 卸载旧包 → 安装 release 包 → 导入备份并输入原 PIN。此后一直用同一把 release 签名即可正常覆盖升级。
- GitHub 仓库：`.gitignore` 已排除 `build/`、`.gradle/`、`local.properties`、`keystore.properties`、`*.jks`、`*.apk`、`dist/`；推送前 `git status` 确认密钥文件与密码未入库。`assets/digits.bin` 与源码需入库。`README.md` 为仓库首页项目简介。

## 3. 目录结构

```
CardVault/
├─ settings.gradle.kts / build.gradle.kts / gradle.properties
├─ gradlew / gradlew.bat / gradle/wrapper/
├─ HANDOVER.md                         本文档
├─ app/build.gradle.kts                versionCode / versionName 在此递增
├─ app/src/main/
│  ├─ AndroidManifest.xml              权限、FileProvider、allowBackup=false
│  ├─ assets/digits.bin                OCR 模板库（12 印刷体 × 0-9 = 120 模板）
│  ├─ res/
│  │  ├─ drawable/ic_launcher_foreground.xml / ic_launcher_monochrome.xml
│  │  ├─ mipmap-anydpi-v26/ic_launcher.xml     自适应图标（含 monochrome）
│  │  ├─ values/ic_launcher_colors.xml / strings.xml / themes.xml
│  │  └─ xml/file_paths.xml / data_extraction_rules.xml
│  └─ java/com/cardvault/app/
│     ├─ MainActivity.kt   (1848 行) 入口 + 全部主界面（列表/录入/详情/DIY/设置/弹窗）
│     ├─ CardImage.kt      ( 824 行) OCR 引擎 + 图片存取
│     ├─ VaultCrypto.kt    ( 334 行) 加密、PIN、Keystore、备份、锁计数、root 检测
│     ├─ VaultData.kt      ( 358 行) 数据模型、银行/卡组织表、设置、颜色
│     ├─ Strings.kt        ( 793 行) 中/英/日 三语文案字典
│     ├─ CardArt.kt        ( 275 行) 卡面绘制（DiyCardView / BankCardView）
│     ├─ LockScreens.kt    ( 340 行) PIN 设置页 / 锁屏页 / 数字键盘
│     └─ CameraCapture.kt  ( 206 行) CameraX 拍照取景页
└─ preview/                            早期 H5 视觉参考（非运行所需，可忽略）
```

## 4. 数据与存储布局

全部位于应用私有目录 `context.filesDir`（无外部存储读写）：

| 路径 | 内容 | 加密 |
|---|---|---|
| `auth.json` | salt、PBKDF2 迭代数、`wrappedPin`（KEK 包裹的 DEK）、`keystore`（Keystore 包裹的 DEK） | 元数据 |
| `cards.enc` | `CVLT1` 魔数 + AES-256-GCM(DEK, 卡片列表 JSON) | ✅ |
| `settings.json` | 语言、顶部色块、背景图路径（明文，非敏感） | ❌ |
| `raw/raw_<side>_<ts>.jpg` | 拍摄的原始分辨率照片（临时，保存卡片时改名为 `raw_<cardId>_<side>.jpg`） | 否 |
| `photos/<cardId>_<side>.jpg` | 缩到宽 ≤1400 的识别用照片 | 否 |
| `diy/<cardId>_<ts>.jpg` | 卡面 DIY 自定义图片 | 否 |
| `theme/bg_<ts>.jpg` | 主页/锁屏背景图 | 否 |
| `cacheDir/share/` | 导出照片时供 `ACTION_SEND` 分享的副本 | — |

> 照片文件目前是明文 JPEG（依赖系统 FBE 全盘加密）；若要更强保护，可后续用 DEK 加密存储图片（见 §9）。

## 5. 模块接口清单（供扩展/维护）

### 5.1 `VaultData.kt` — 数据模型与静态表

```kotlin
data class BankArt(val key: String, val name: String, val short: String, val color: Long, val bins: List<String>)
val BANK_ART: List<BankArt>            // ~60 家银行（大中资 15 + 城商农商 22 + 外资 23；后两类 bins 留空，避免错配）
val COLOR_TAGS: List<String>            // 橙 / 红 / 蓝 / 绿 / 炭黑 / 紫
val CARD_TYPES: List<String>            // 借记卡 / 信用卡
val CARD_ORGS: List<String>             // 银联 / 万事达 / Visa / JCB / 美国运通 / 大来 / 发现
val DIY_THEMES: List<Pair<String, Long>> // 深海蓝 / 安全橙 / 墨绿 / 午夜蓝 ...
val DIY_PATTERNS: List<String>          // none / waves / diagonal / grid / dots

data class Card(
    id, bankKey, bank, cardType, org, number, expiry, cvv, colorTag, note,
    createdAt, lastViewedAt,
    diyTheme = "深海蓝", diyPattern = "waves", diyImagePath = "",
    photoFrontPath = "", photoBackPath = "",
    rawFrontPath = "", rawBackPath = ""
) { val last4: String; val diyColor: Long }

fun digitsOnly(s: String): String
fun luhnValid(s: String): Boolean
fun matchBin(number: String): BankArt?
fun cardTypeFor(number: String, art: BankArt?): String   // 号段启发：4/5/2/3 → 信用卡
fun orgFor(number: String): String                      // 号段推断卡组织
fun formatExpiryInput(raw: String): String              // 纯数字 → "MM/YY"
fun normalizeExpiry(s: String): String                  // 统一存成 "MM/YY"
fun colorDistance(a: Int, b: Int): Double
fun dominantColor(bitmap: Bitmap): Int?
fun rankBanksByColor(bitmap: Bitmap, limit: Int = 3): List<Pair<BankArt, Int>>

fun loadCards(dir: File): List<Card>                    // 旧版明文 cards.json
fun saveCards(dir: File, cards: List<Card>)             // 旧版
fun saveEncryptedCards(dir: File, dek: ByteArray, cards: List<Card>)
fun loadEncryptedCards(dir: File, dek: ByteArray): List<Card>?
fun clearAllData(dir: File)

data class TopPreset(val key: String, val color: Long)
val TOP_COLORS: List<TopPreset>                         // black(默认) / navy / gray / green / purple / wine
data class AppSettings(val lang: String = "zh", val topColor: Long = 0xFF000000, val bgImagePath: String = "")
fun loadSettings(dir: File): AppSettings
fun saveSettings(dir: File, s: AppSettings)
fun nowStamp(): String
```

### 5.2 `VaultCrypto.kt` — 加密与安全

```kotlin
data class VaultAuth(val salt: ByteArray, val iterations: Int, val wrappedPin: ByteArray, val wrappedKeystore: ByteArray?)
class BackupFile(val salt: ByteArray, val iterations: Int, val wrappedPin: ByteArray, val payload: ByteArray)

class LockStore(context: Context) {        // SharedPreferences "vault_lock"
    fun failed(): Int; fun lockUntil(): Long; fun markFail(now: Long): Int; fun reset()
}

object VaultCrypto {
    const val CARDS_MAGIC = "CVLT1"
    fun hasAuth(dir): Boolean
    fun canKeystoreUnlock(dir): Boolean
    fun createVault(dir, pin): ByteArray?      // 生成随机 32B DEK；PBKDF2-HMAC-SHA256(150000) 派生 KEK 包裹 DEK；Keystore 再包一份
    fun unwrapWithPin(dir, pin): ByteArray?
    fun unwrapWithKeystore(dir): ByteArray?
    fun changePin(dir, oldPin, newPin): Boolean
    fun encryptWithKey(keyBytes, plain, magic): ByteArray
    fun decryptWithKey(keyBytes, blob, magic): ByteArray?
    fun exportBackup(dir, dek, out): Boolean   // 头部 CVBK1 + salt + iter + wrappedPin，正文为 zip 的 GCM 密文
    fun parseBackup(data): BackupFile?
    fun unlockBackup(file, pin): Pair<ByteArray, ByteArray>?  // (dek, zipBytes)
    fun applyBackup(dir, header, dek, zipBytes): Boolean      // 白名单条目：cards.enc / raw/ / photos/ / diy/
    fun wipeVault(dir): Boolean
    fun isRooted(): Boolean
}
```

算法：`PBKDF2WithHmacSHA256`（150,000 次，16B 盐）→ KEK；`AES/GCM/NoPadding`（12B 随机 IV，128-bit tag）；DEK 为随机 32 字节，同时由 AndroidKeyStore 的 `AES-256-GCM` 密钥（alias `cardvault_dek_v1`）包裹一份用于锁屏/指纹快捷解锁（`KeyguardManager.createConfirmDeviceCredentialIntent`，不新增权限）。
错误限制：连续错 5 次锁 30 秒（计数与锁定时间戳持久化在 SharedPreferences，重启进程不清零）。
**待增强点**：未能校验「用户是否真的设置了锁屏」时拒绝快捷解锁——`VaultApp` 已用 `KeyguardManager.isDeviceSecure` 判断。

### 5.3 `CardImage.kt` — 图片存取 + OCR

```kotlin
fun saveBitmap(dir, sub, name, bitmap): String        // JPEG 96 写入 dir/sub/name.jpg，返回绝对路径
fun saveRawPhoto(dir, side, bitmap): String           // 原始分辨率写入 raw/
fun promoteRawPhoto(dir, tmpPath, id, side): String   // 重命名为 raw_<id>_<side>.jpg
fun deleteQuietly(path: String)
fun loadBitmap(path: String): Bitmap?

data class OcrResult(val number, val expiry, val cvv, val rawText, val debug)   // debug 供界面诊断行显示
class OcrTemplates(val chars: CharArray, val bits: Array<FloatArray>)
fun loadOcrTemplates(assets: AssetManager): OcrTemplates?  // 解析 assets/digits.bin

fun recognizeCardText(bitmap: Bitmap, side: String, assets: AssetManager, onDone: (OcrResult) -> Unit)
```

**`digits.bin` 二进制格式**（改模板库必读）：`'CVT1'`(4B) + `count`(u16 LE，offset 4–5) + 数据从 offset 6 开始；每条记录 = 1 字节字符码 + 24×36 字节灰度（stride 865）。曾因误读 offset 2 导致模板加载失败，勿再犯。

**OCR 流水线**（`recognizeCardText`）：
1. 缩放到长边 ≤1400 → 灰度；5 种预处理变体（Sauvola `k=0.2/0.3` 窗口 `w/8` 与 `w/16` + Otsu）× 双极性 = 10 遍扫描。
2. 连通域（8 邻接）→ 按 y 聚行（`groupLines`，注意首组件必须进入行 items）→ 行内列投影切分（`runsOf` 任何零列即断 + `mergeNarrow`）。
3. `expandLineGlyphs` 处理印刷粘连数字（`09`、`36`）：按 `k=round(w/(0.68h))` clamp 1..3 分段，在等分点 ±0.30 宽内找列投影谷切开。
4. 每 glyph 归一化 24×36 → 与 120 个模板算 NCC → 得字符与置信度。
5. 卡号：滑动窗口挑候选 → `plausiblePan` 只允许 19 位(4/6)、16 位(2–6)、15/14 位(2/3)、13 位(4)；17/18 位直接丢弃 → 同号多窗口投票聚合 → `strongEnough`（conf≥0.84 且 票数≥2 或 conf≥0.86）才出结果。
6. 有效期/CVV：仅 `side == "back"` 执行 `findExpiryAndCvv`（多阈值窗口投票，有效期门槛 0.82/≤6 组件 0.74，输出 `MM/YY`；CVV 3 位强票 ≥0.85、弱票 4–6 组件取 3 个 ≥0.80，排除有效期子串）。
7. **正背面分工**：背面是卡号/有效期/CVV 权威；正面只用于判定卡组织/卡种/银行，冲突时忽略正面结果（`VaultApp.applyPhoto` 中实现）。
8. 调参入口：`LEN_BONUS`、`plausiblePan`、`strongEnough`、`findExpiryAndCvv` 阈值常量均在 `CardImage.kt`。

### 5.4 `CardArt.kt` — 卡面绘制

```kotlin
fun darken(c: Color, factor: Float = 0.52f): Color
fun fmtCardNumber(number: String, masked: Boolean): String
@Composable fun BankCardView(card: Card, modifier: Modifier = Modifier)   // 银行主题渐变卡面（已去 EMV 芯片；目前未被界面调用，保留备用）
@Composable fun DiyCardView(card: Card, diyImage: ImageBitmap?, modifier: Modifier = Modifier)  // 列表页/详情页/DIY 预览统一用这个
```

### 5.5 `LockScreens.kt` — PIN 界面

```kotlin
@Composable fun PinDots(count: Int, error: Boolean)
@Composable fun PinPad(enabled: Boolean, onDigit: (Char) -> Unit, onClear: () -> Unit, onBackspace: () -> Unit)
@Composable fun SetupScreen(bg: ImageBitmap?, onCreate: (String) -> Unit)       // 首次设 PIN（输两遍）+ 后续改 PIN 入口复用
@Composable fun LockScreen(bg: ImageBitmap?, canSystemUnlock: Boolean, store: LockStore,
    onSubmitPin: (String) -> Boolean, onSystemUnlock: () -> Unit, onForgotWipe: () -> Unit)
```
视觉：`PinBackdrop(bg)` 有背景图则铺图 + 56% 白遮罩，否则 `Paper`；按键为半透明白玻璃（数字 α .58 / 清除退格 α .36）；`StepPill`、`GlassAction` 为同风格胶囊。

### 5.6 `Strings.kt` — 三语文案

```kotlin
class Strings(val lang: String, private val m: Map<String, String>) {
    operator fun get(key: String): String
    fun org(v) / type(v) / color(v) / theme(v) / pattern(v): String   // 枚举值动态本地化：查 "org_$v" 等
    fun fill(key: String, vararg args: Pair<String, String>): String   // 占位符 {name}
}
val LocalStrings = staticCompositionLocalOf { stringsFor("zh") }
fun stringsFor(lang: String): Strings   // "zh" / "en" / "ja"
```
**加语言**：在 `Strings.kt` 增加一份 `Map` 并扩 `stringsFor`；设置页语言选项数组在 `MainActivity.SettingsScreen`（`listOf("zh" to ..., "en" to ..., "ja" to ...)`）。

### 5.7 `CameraCapture.kt`

```kotlin
@Composable fun CameraCaptureScreen(side, granted, alias, topColor,
    onRequestPermission, onOpenSettings, onCaptured: (Bitmap) -> Unit, onManual, onCancel)
```
`alias` 为应用名（部分 ROM 权限弹窗以应用名显示）；相机页顶部为用户顶部色块。

### 5.8 `MainActivity.kt` — 入口与各界面

```kotlin
class MainActivity : ComponentActivity    // onCreate: FLAG_SECURE + registerForActivityResult(CAMERA) + setContent { VaultApp(...) }
@Composable internal fun Header(title, subtitle, onBack = null, right = null)   // 顶部色块标题栏
private class LockGate                     // 外部流程（拍照/选图/导出/系统验证）返回 5 秒内不误锁；>60s 后台回来强制锁
@Composable private fun VaultApp(filesDir, cameraGranted, onRequestCamera, onOpenSettings)
    // 单一状态机：mode = "setup" | "locked" | "unlocked"; screen = "list" | "capture" | "camera" | "detail" | "diy" | "settings"
private fun ListScreen(...)               // 卡包列表：搜索（银行/尾号/标签/备注/类型/组织）、DiyCardView、底部添加按钮
private fun CaptureScreen(...)            // 录入页：正/背面切换、拍照或相册选图、卡号/有效期/备注/CVV/颜色/银行/卡种/卡组织、保存校验
private fun DetailScreen(...)             // 详情页：DiyCardView(同步列表)、信息卡（卡号显隐/有效期编辑/CVV 验证查看）、导出原图、复制、DIY、删除、编辑弹窗
private fun DiyScreen(...)                // DIY 卡面：配色/底纹/本地图片/预览/保存
private fun SettingsScreen(...)           // 设置：模块一 外观（顶部色块+背景图导入/替换/移除）
                                          //       模块二 通用与安全（语言、立即锁定、修改 PIN、CVV 说明、加密备份导出/导入、关于、清空卡片、长按紧急清空）
private fun ChangePinDialog / BackupPinDialog / ExpiryFields / BankPickerDialog / ChoiceChip / SectionCard / TagChip / InfoRow
```
- **录入校验门槛**（`CaptureScreen.onSave`）：卡号 16–19 位且 Luhn 通过、有效期 `MM/YY` 合法（月 01–12）、卡种/卡组织/银行必选、颜色必选、CVV 选填手动输入（0 或 3–4 位数字）。
- **返回键层级**：`BackHandler` 仅在 `mode == "unlocked" && screen != "list"` 生效，`parentOf(screen)`：capture→list、camera→capture、detail→list、diy→detail（无卡时回 list）、settings→list。<-- 这是之前用户明确要求「侧键逐层返回而非退出」。
- **有效期输入**：`ExpiryFields` 两框夹常驻 `/`，MM/YY 各最多 2 位数字，MM 满 2 自动跳 YY；不要改回单框自动插斜杠（旧实现会光标跳回导致输错）。
- **原图导出**：`shareCardPhoto` 复制到 `cacheDir/share/` → FileProvider(`com.cardvault.app.provider`) → `ACTION_SEND image/jpeg`；`file_paths.xml` 白名单为 `raw/ photos/ cache/share/`。
- **锁屏门控**：`DisposableEffect` 监听 `ON_STOP/ON_RESUME`；`markExternal()` 在启动外部 Activity 前的 5 秒窗口内豁免自动锁定；从后台超过 60 秒回来自动 `lockNow()`。
- **剪贴板**：复制卡号后 30 秒若剪贴板仍是该卡号则自动清空（`clearClipboardIfMine`）。
- **`CompositionLocalProvider`**：`LocalStrings` / `LocalTopColor` 供全界面取当前语言与顶部色。

## 6. 安全设计说明与已知边界（务必如实了解）

已做：
- 从 v1.0.3 起对外交付的是 **release 构建**（`assembleRelease`：`debuggable=false`、R8 压缩、固定 release 签名）；debug 构建仅作开发用。
- 权限最小化：仅 `CAMERA`（+ AndroidX 自动生成的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`，仅本应用签名可用）；**无 `INTERNET`**、无相册/存储权限。
- 数据只在应用私有目录；`allowBackup=false`、`fullBackupContent=false`、`dataExtractionRules` 全排除云备份/设备迁移。
- 静态数据加密：`cards.enc` 为 AES-256-GCM；密钥链 PBKDF2(150k) + AndroidKeyStore(256-bit, TEE/StrongBox 视机型)。
- 窗口防截屏：`FLAG_SECURE`（含状态栏、最近任务缩略图、录屏）。
- 锁屏：启动即锁、切后台自动锁（外部流程有窗口豁免）、连错 5 次锁 30 秒且重启不清零、忘记 PIN 只能清空。
- 备份文件 `.cvault` 为全量加密 zip（同样由 PIN 派生密钥保护）。
- Root 检测仅做首次警告（无法真正阻止 root 设备）。
- 剪贴板 30s 自动清空；长按 1.5s 紧急清空无需验证。

必须知道的边界：
1. debug 包（`app-debug.apk`）的 `android:debuggable=true`：开启 USB 调试时 `adb run-as` 可读取应用私有文件（`cards.enc` 仍密文，但 `auth.json` 会被拿到）。**只可自用调试、不要分发 debug 包**；对外一律 `assembleRelease`（v1.0.3 起已如此）。
2. 6 位纯数字 PIN 的空间只有 100 万：若攻击者同时拿到 `auth.json` 和足够算力，可离线暴力枚举（PBKDF2 150k 只能拖慢、不能阻止）。安全性依赖「设备锁屏 + 全盘加密 + 非 root + 不丢 `auth.json`」这一前提。要更强：PIN 加长/允许字母数字口令，或把迭代数提到 60 万，或接入硬件 Keystore 内 PBKDF（API 28+ `KeyGenParameterSpec.setUserAuthenticationRequired`）。
3. root/已解锁 Bootloader 设备上的内存提取、hook、FLAG_SECURE 绕过无法防；应用只能提示。
4. `raw/ photos/ diy/ theme/` 中的 JPEG 本身未加密（依赖系统全盘加密）。
5. FLAG_SECURE 只防软件截屏/录屏，不防用另一台设备拍屏幕。**若后续需要截图反馈问题，可临时注释 `MainActivity.onCreate` 的 `window.setFlags(FLAG_SECURE, ...)` 一行**。

## 7. 后期扩展指引

- **加/改银行**：`VaultData.BANK_ART`（`key` 必须唯一；`bins` 为 6 位 BIN 前缀集合，留空表示只能手选；`color` 为渐变基色），并在 `CardArt.decorFor` 里可给新 `key` 指定底纹。
- **加卡组织**：`CARD_ORGS` + `orgFor()` 号段规则 + `Strings.kt` 三语的 `"org_<值>"` 文案 + `CardArt.orgBadge/orgBadgeColor`。
- **加卡面配色/底纹**：`DIY_THEMES` / `DIY_PATTERNS` + `Strings.kt` 的 `"theme_<名>"` / `"pattern_<名>"` + `DiyCardView` 的 `when` 分支。
- **加语言**：见 §5.6。
- **新字段进卡片**：`Card` 加字段 → `parseCards` 用 `optString` 给默认值（兼容旧数据）→ `cardsToJson` 写回 → 相关界面；新增图片目录记得同步 `clearAllData` / `wipeVault` / `buildZip` / `applyBackup` 白名单。
- **改 OCR 阈值**：先在电脑端用 Python 等价实现验证（`cv_pipe*.py` 的逐行等价写法），再改 Kotlin 常量，改完必须回归：
  - 真实银行卡背面照片（卡号 4/4、有效期、CVV）；
  - 合成矩阵（多字体/多噪声），验收标准 28/28；
  - 核对 `loadOcrTemplates` 的偏移（offset 4 读 count、数据自 offset 6）。
- **图片加密存储**（建议的下一步）：`saveBitmap/saveRawPhoto` 改为用 DEK 做 AES-GCM 写盘，`loadBitmap` 改为 `loadBitmap(dir, dek, path)`，配套迁移已有明文文件。

## 8. 交付核验命令（每次出包跑一遍）

```bat
:: 版本/权限/备份标志
aapt2 dump badging app\build\outputs\apk\debug\app-debug.apk | findstr "package:"
aapt2 dump permissions app\build\outputs\apk\debug\app-debug.apk
aapt2 dump xmltree app\build\outputs\apk\debug\app-debug.apk --file AndroidManifest.xml | findstr /i "debuggable allowBackup"
:: 期望：versionCode 递增；permissions 只有 CAMERA（+ DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION）；allowBackup=false
```
```python
# 关键类是否进包（多 dex 工程，应用代码在 classes3.dex，业务类可能在其它 dex，需逐个查）
import zipfile
z = zipfile.ZipFile('app/build/outputs/apk/debug/app-debug.apk')
for n in z.namelist():
    if n.endswith('.dex'):
        b = z.read(n)
        print(n, [k for k in [b'VaultCrypto', b'LockStore', b'DiyCardView', b'PinBackdrop'] if k in b])
```

## 9. 已知待办 / 可继续做

- [ ] 正式发布：release 构建 + 固定 keystore + R8 混淆/资源压缩（当前 debug 包 9,238,774 B / 8.81 MiB；zipalign 由 AGP 自动完成）。
- [ ] 照片/DIY/背景图文件静态加密（目前仅 `cards.enc` 加密）。
- [ ] 正面英文「DEBIT/CREDIT」词识别以自动区分借记/信用（现在是号段启发，银联借记 vs 信用分不出，需手选）。
- [ ] 城商/农商/外资银行补 BIN 表（当前 bins 留空只能手选）。
- [ ] 可选：叠加 ML Kit Text Recognition Bundled 作第二引擎（未落地；会显著增大 APK）。
- [ ] 正则/多语言文案若增条目，需同步 `ZH/EN/JA` 三处并回归 3 语言界面不截断。

## 10. 版本记录

| 版本 | versionCode | 要点 |
|---|---|---|
| v0.7–v0.9 | ≤9 | Sauvola+模板 NCC OCR、多阈值投票、判决层（`plausiblePan`/`strongEnough`）、正背面分工、原图保留 |
| v0.10–v0.11 | 10–11 | 原图导出、UI 重排（黑色标题栏）、设置双模块（外观/通用）、三语、CVV 打码+系统验证、银行检索、侧键返回层级 |
| v1.0.0 | 12 | 安全模块：PIN、PBKDF2+AES-GCM、Keystore 解锁、加密备份、root 警告、剪贴板清理、紧急清空、FLAG_SECURE 恢复；有效期两框常驻斜杠；CVV 手输；极简抽屉图标 |
| v1.0.1 | 13 | clean 构建稳定体积、图标修正 |
| v1.0.2 | 14 | 详情页卡面同步为 `DiyCardView`；去掉芯片；PIN 设置/锁屏页同步主页背景图 + 半透明玻璃按键 |
| v1.0.3 | 15 | release 构建：固定 keystore 签名、R8 压缩 + 资源裁剪（2.09 MiB）、关闭 debuggable；新增 `.gitignore` / `keystore.properties.example` / `README.md` |
