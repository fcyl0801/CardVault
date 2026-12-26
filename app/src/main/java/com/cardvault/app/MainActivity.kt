package com.cardvault.app

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val Orange = Color(0xFFFF8A2B)
internal val Navy = Color(0xFF0E2A47)
internal val Paper = Color(0xFFF4F6F8)
internal val Ink = Color(0xFF1B2A3A)
internal val Muted = Color(0xFF6B7C8D)
internal val CardWhite = Color(0xFFFFFFFF)
internal val SoftBlue = Color(0xFFE8F0F7)
internal val Divider = Color(0xFFEDF1F5)
internal val Danger = Color(0xFFD94B3D)
internal val OkGreen = Color(0xFF1E8E5A)
internal val FieldBorder = Color(0xFFD5DEE8)

val LocalTopColor = staticCompositionLocalOf { Color(0xFF000000) }

private fun tagColor(tag: String): Color = when (tag) {
    "橙" -> Color(0xFFFF8A2B)
    "红" -> Color(0xFFD94B3D)
    "蓝" -> Color(0xFF2E7DD1)
    "绿" -> Color(0xFF1E8E5A)
    "炭黑" -> Color(0xFF3A4452)
    "紫" -> Color(0xFF7B5BB5)
    else -> Color(0xFF2E7DD1)
}

class MainActivity : ComponentActivity() {
    private val cameraGranted = mutableStateOf(false)
    private lateinit var requestCameraLauncher: ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        requestCameraLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            cameraGranted.value = it
        }
        cameraGranted.value = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        setContent { MaterialTheme { VaultApp(filesDir, cameraGranted, ::requestCamera, ::openSettings) } }
    }

    override fun onResume() {
        super.onResume()
        cameraGranted.value = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun requestCamera() {
        if (cameraGranted.value) return
        requestCameraLauncher.launch(Manifest.permission.CAMERA)
    }

    private fun openSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        startActivity(intent)
    }
}

private fun decodeUri(context: android.content.Context, uri: Uri): Bitmap? = try {
    val src = ImageDecoder.createSource(context.contentResolver, uri)
    ImageDecoder.decodeBitmap(src) { decoder, _, _ ->
        if (Build.VERSION.SDK_INT >= 28) decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE)
    }
} catch (_: Exception) { null }

private fun fitWidth(bitmap: Bitmap, maxW: Int = 1400): Bitmap {
    if (bitmap.width <= maxW) return bitmap
    val h = (bitmap.height.toFloat() * maxW / bitmap.width).toInt()
    return Bitmap.createScaledBitmap(bitmap, maxW, h, true)
}

private fun cardPhotoName(card: Card, sideName: String): String {
    val tail = if (card.number.length >= 4) "尾号" + card.number.takeLast(4) else "卡"
    return "${card.bank}_${tail}_${sideName}.jpg"
}

private fun shareCardPhoto(context: android.content.Context, path: String, fileName: String): Boolean {
    if (path.isBlank()) return false
    val src = File(path)
    if (!src.exists()) return false
    return try {
        val dir = File(context.cacheDir, "share")
        if (!dir.exists()) dir.mkdirs()
        val safe = fileName.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
        val out = File(dir, safe)
        src.copyTo(out, overwrite = true)
        val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".provider", out)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, fileName))
        true
    } catch (_: Exception) {
        false
    }
}

private fun parentOf(screen: String): String = when (screen) {
    "capture" -> "list"
    "camera" -> "capture"
    "detail" -> "list"
    "diy" -> "detail"
    "settings" -> "list"
    else -> "list"
}

private class LockGate {
    var allowUntil: Long = 0L
    var stopAt: Long = 0L
}

@Composable
private fun VaultApp(
    filesDir: File,
    cameraGranted: State<Boolean>,
    onRequestCamera: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val lockStore = remember { LockStore(context) }
    var settings by remember { mutableStateOf(loadSettings(filesDir)) }
    val S = stringsFor(settings.lang)
    val topColor = Color(settings.topColor)
    val bgBitmap = remember(settings.bgImagePath) { loadBitmap(settings.bgImagePath)?.asImageBitmap() }
    val hasBg = bgBitmap != null
    val pageBg = if (hasBg) Color.Transparent else Paper

    SideEffect {
        try { activity?.window?.statusBarColor = settings.topColor.toInt() } catch (_: Exception) { }
    }

    fun applySettings(next: AppSettings) {
        settings = next
        saveSettings(filesDir, next)
    }

    fun toast(msg: String) {
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    var mode by remember { mutableStateOf(if (VaultCrypto.hasAuth(filesDir)) "locked" else "setup") }
    var dek by remember { mutableStateOf<ByteArray?>(null) }
    var cards by remember { mutableStateOf(emptyList<Card>()) }
    var rootWarned by remember { mutableStateOf(false) }
    val rooted = remember { VaultCrypto.isRooted() }
    val lockGate = remember { LockGate() }
    var pendingVerify by remember { mutableStateOf<(() -> Unit)?>(null) }
    var pendingImport by remember { mutableStateOf<BackupFile?>(null) }
    var screen by remember { mutableStateOf("list") }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var diyTargetId by remember { mutableStateOf<String?>(null) }
    var diyDraftImagePath by remember { mutableStateOf("") }
    val alias = try {
        context.packageManager.getApplicationLabel(context.applicationInfo).toString()
    } catch (_: Exception) { S["app_name"] }

    fun finishUnlock(d: ByteArray): Boolean {
        val list = loadEncryptedCards(filesDir, d) ?: return false
        dek = d
        cards = list
        mode = "unlocked"
        return true
    }

    fun unlockPin(pin: String): Boolean {
        val d = VaultCrypto.unwrapWithPin(filesDir, pin) ?: return false
        val ok = finishUnlock(d)
        if (!ok) toast(S["backup_bad_file"])
        return ok
    }

    fun createPin(pin: String) {
        val legacy = if (File(filesDir, "cards.json").exists()) loadCards(filesDir) else null
        val d = VaultCrypto.createVault(filesDir, pin)
        if (d == null) {
            toast(S["backup_bad_file"])
            return
        }
        if (legacy != null) {
            saveEncryptedCards(filesDir, d, legacy)
            if (!File(filesDir, "cards.enc").exists()) {
                toast(S["backup_export_fail"])
                return
            }
            File(filesDir, "cards.json").delete()
            cards = legacy
        } else {
            cards = loadEncryptedCards(filesDir, d) ?: emptyList()
        }
        dek = d
        mode = "unlocked"
    }

    val verifyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val cb = pendingVerify
        pendingVerify = null
        if (res.resultCode == Activity.RESULT_OK) cb?.invoke() else toast(S["verify_failed"])
    }

    fun markExternal() {
        lockGate.allowUntil = System.currentTimeMillis() + 5000L
    }

    fun requireVerify(reason: String, onOk: () -> Unit) {
        val km = context.getSystemService(KeyguardManager::class.java)
        if (km == null || !km.isDeviceSecure) {
            toast(S["verify_no_lock"])
            return
        }
        val intent = km.createConfirmDeviceCredentialIntent(S["verify_title"], reason)
        if (intent == null) {
            toast(S["verify_no_lock"])
            return
        }
        pendingVerify = onOk
        markExternal()
        verifyLauncher.launch(intent)
    }

    fun trySystemUnlock() {
        val km = context.getSystemService(KeyguardManager::class.java)
        if (km == null || !km.isDeviceSecure) {
            toast(S["verify_no_lock"])
            return
        }
        val intent = km.createConfirmDeviceCredentialIntent(S["verify_title"], S["lock_system_reason"])
        if (intent == null) {
            toast(S["verify_no_lock"])
            return
        }
        pendingVerify = {
            val d = VaultCrypto.unwrapWithKeystore(filesDir)
            if (d == null || !finishUnlock(d)) toast(S["lock_system_fail"])
        }
        markExternal()
        verifyLauncher.launch(intent)
    }

    var side by remember { mutableStateOf("front") }
    var frontPhoto by remember { mutableStateOf<Bitmap?>(null) }
    var backPhoto by remember { mutableStateOf<Bitmap?>(null) }
    var frontRawPath by remember { mutableStateOf("") }
    var backRawPath by remember { mutableStateOf("") }
    var frontStatus by remember { mutableStateOf("") }
    var backStatus by remember { mutableStateOf("") }
    var ocrRaw by remember { mutableStateOf("") }
    var ocrDebug by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("") }
    var expiry by remember { mutableStateOf("") }
    var cvv by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var colorTag by remember { mutableStateOf("蓝") }
    var bankKey by remember { mutableStateOf("") }
    var bankAuto by remember { mutableStateOf(false) }
    var cardType by remember { mutableStateOf("借记卡") }
    var cardOrg by remember { mutableStateOf("银联") }
    var showBankPicker by remember { mutableStateOf(false) }
    var ocrSeq by remember { mutableStateOf(0) }
    var lastCopied by remember { mutableStateOf<String?>(null) }

    fun persist(list: List<Card>) {
        cards = list
        val d = dek
        if (d != null) saveEncryptedCards(filesDir, d, list) else saveCards(filesDir, list)
    }

    fun applyPhoto(bmp: Bitmap?, targetSide: String) {
        if (bmp == null) {
            toast(S["read_photo_fail"])
            return
        }
        val seq = ocrSeq + 1
        ocrSeq = seq
        val rawPath = saveRawPhoto(filesDir, targetSide, bmp)
        if (targetSide == "front") {
            deleteQuietly(frontRawPath)
            frontRawPath = rawPath
        } else {
            deleteQuietly(backRawPath)
            backRawPath = rawPath
        }
        val square = fitWidth(bmp)
        if (targetSide == "front") {
            frontPhoto = square
            frontStatus = S["recognizing"]
        } else {
            backPhoto = square
            backStatus = S["recognizing"]
        }
        recognizeCardText(square, targetSide, context.assets) { r ->
            if (seq != ocrSeq) return@recognizeCardText
            if (r.rawText.isNotBlank()) ocrRaw = r.rawText
            if (r.debug.isNotBlank()) ocrDebug = r.debug
            if (targetSide == "back") {
                if (r.number.isNotBlank()) {
                    number = r.number
                    val bin = matchBin(r.number)
                    if (bin != null) { bankKey = bin.key; bankAuto = true }
                    cardType = cardTypeFor(r.number, bin)
                    cardOrg = orgFor(r.number)
                }
                if (r.expiry.isNotBlank()) expiry = r.expiry
                backStatus = when {
                    r.number.isNotBlank() && r.expiry.isNotBlank() -> S["status_expiry"]
                    r.number.isNotBlank() ->
                        S["status_number_plain"] + (if (matchBin(r.number) != null) " · " + S["auto_matched"] else "")
                    r.rawText.isNotBlank() -> S["status_no_pan"]
                    else -> S["status_no_text"]
                }
            } else {
                val n = digitsOnly(r.number)
                if (n.isNotBlank()) {
                    if (number.isBlank()) {
                        number = n
                        val bin = matchBin(n)
                        if (bin != null) { bankKey = bin.key; bankAuto = true }
                        val t = cardTypeFor(n, bin)
                        val o = orgFor(n)
                        cardType = t
                        cardOrg = o
                        frontStatus = S.fill("front_judged", "org" to S.org(o), "type" to S.type(t))
                    } else if (digitsOnly(number) == n) {
                        val bin = matchBin(n)
                        if (bin != null && !bankAuto) { bankKey = bin.key; bankAuto = true }
                        val t = cardTypeFor(n, bin)
                        val o = orgFor(n)
                        cardType = t
                        cardOrg = o
                        frontStatus = S.fill("front_confirmed", "org" to S.org(o), "type" to S.type(t))
                    } else {
                        frontStatus = S["front_conflict"]
                    }
                } else {
                    frontStatus = S["front_none"]
                }
            }
        }
    }

    fun resetCapture() {
        ocrSeq++
        deleteQuietly(frontRawPath); deleteQuietly(backRawPath)
        frontRawPath = ""; backRawPath = ""
        side = "front"; frontPhoto = null; backPhoto = null
        frontStatus = ""; backStatus = ""; ocrRaw = ""; ocrDebug = ""
        number = ""; expiry = ""; cvv = ""; note = ""; colorTag = "蓝"
        bankKey = ""; bankAuto = false; cardType = "借记卡"; cardOrg = "银联"
        showBankPicker = false
    }

    fun clearClipboardIfMine() {
        val mine = lastCopied ?: return
        lastCopied = null
        try {
            val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
            val cur = cb.primaryClip?.getItemAt(0)?.text?.toString()
            if (cur == mine) {
                if (Build.VERSION.SDK_INT >= 28) cb.clearPrimaryClip()
                else cb.setPrimaryClip(ClipData.newPlainText("", ""))
            }
        } catch (_: Exception) { }
    }

    fun lockNow() {
        if (!VaultCrypto.hasAuth(filesDir)) return
        clearClipboardIfMine()
        resetCapture()
        pendingVerify = null
        pendingImport = null
        diyTargetId = null
        val draftPath = diyDraftImagePath
        diyDraftImagePath = ""
        if (draftPath.isNotBlank() && cards.none { it.diyImagePath == draftPath }) deleteQuietly(draftPath)
        cards = emptyList()
        selectedId = null
        search = ""
        screen = "list"
        dek = null
        mode = "locked"
    }

    fun wipeAll() {
        VaultCrypto.wipeVault(filesDir)
        lockStore.reset()
        clearClipboardIfMine()
        resetCapture()
        try { File(context.cacheDir, "share").deleteRecursively() } catch (_: Exception) { }
        pendingVerify = null
        pendingImport = null
        diyTargetId = null
        diyDraftImagePath = ""
        cards = emptyList()
        selectedId = null
        search = ""
        screen = "list"
        dek = null
        settings = AppSettings()
        mode = "setup"
        toast(S["emergency_done"])
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    val now = System.currentTimeMillis()
                    if (now <= lockGate.allowUntil) {
                        lockGate.allowUntil = 0L
                        lockGate.stopAt = now
                    } else if (mode == "unlocked") {
                        lockNow()
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (lockGate.stopAt > 0L) {
                        val elapsed = System.currentTimeMillis() - lockGate.stopAt
                        lockGate.stopAt = 0L
                        if (elapsed > 60000L && mode == "unlocked") lockNow()
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    BackHandler(enabled = mode == "unlocked" && screen != "list") {
        screen = if (screen == "diy" && cards.none { it.id == selectedId }) "list" else parentOf(screen)
    }

    val pickCardPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null || mode != "unlocked") return@rememberLauncherForActivityResult
        applyPhoto(decodeUri(context, uri), side)
    }

    val pickDiyImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (mode != "unlocked") return@rememberLauncherForActivityResult
        val id = diyTargetId ?: return@rememberLauncherForActivityResult
        if (uri == null) return@rememberLauncherForActivityResult
        val bmp = decodeUri(context, uri)?.let { fitWidth(it, 860) } ?: return@rememberLauncherForActivityResult
        val path = saveBitmap(filesDir, "diy", id + "_" + System.currentTimeMillis(), bmp)
        val old = diyDraftImagePath
        diyDraftImagePath = path
        if (old.isNotBlank() && old != (cards.firstOrNull { it.id == id }?.diyImagePath ?: "")) File(old).delete()
        toast(S["diy_picked"])
    }

    val pickBgImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null || mode != "unlocked") return@rememberLauncherForActivityResult
        val bmp = decodeUri(context, uri)?.let { fitWidth(it, 1440) }
        if (bmp == null) {
            toast(S["read_photo_fail"])
            return@rememberLauncherForActivityResult
        }
        val path = saveBitmap(filesDir, "theme", "bg_" + System.currentTimeMillis(), bmp)
        val old = settings.bgImagePath
        applySettings(settings.copy(bgImagePath = path))
        if (old.isNotBlank() && old != path) deleteQuietly(old)
        toast(S["bg_set"])
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val d = dek ?: return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { out -> VaultCrypto.exportBackup(filesDir, d, out) } ?: false
                } catch (_: Exception) { false }
            }
            toast(if (ok) S["backup_exported"] else S["backup_export_fail"])
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || mode != "unlocked") return@rememberLauncherForActivityResult
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                try { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } } catch (_: Exception) { null }
            }
            val parsed = bytes?.let { VaultCrypto.parseBackup(it) }
            if (parsed == null) toast(S["backup_bad_file"]) else pendingImport = parsed
        }
    }

    val selected = cards.firstOrNull { it.id == selectedId }
    val diyCard = cards.firstOrNull { it.id == diyTargetId }

    CompositionLocalProvider(LocalStrings provides S, LocalTopColor provides topColor) {
        when (mode) {
            "setup" -> SetupScreen(bg = bgBitmap, onCreate = { pin -> createPin(pin) })
            "locked" -> LockScreen(
                bg = bgBitmap,
                canSystemUnlock = VaultCrypto.canKeystoreUnlock(filesDir) && (context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true),
                store = lockStore,
                onSubmitPin = { pin -> unlockPin(pin) },
                onSystemUnlock = { trySystemUnlock() },
                onForgotWipe = { wipeAll() }
            )
            else -> Box(Modifier.fillMaxSize()) {
                if (hasBg && bgBitmap != null) {
                    Image(bitmap = bgBitmap, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.38f)))
                } else {
                    Box(Modifier.fillMaxSize().background(Paper))
                }
                when (screen) {
                    "list" -> ListScreen(
                        cards = cards,
                        search = search,
                        pageBg = pageBg,
                        onSearch = { search = it },
                        onAdd = { resetCapture(); screen = "capture" },
                        onOpen = {
                            persist(cards.map { c -> if (c.id == it) c.copy(lastViewedAt = nowStamp()) else c })
                            selectedId = it; screen = "detail"
                        },
                        onSettings = { screen = "settings" }
                    )
                    "capture" -> CaptureScreen(
                        side = side, frontPhoto = frontPhoto, backPhoto = backPhoto,
                        frontStatus = frontStatus, backStatus = backStatus, ocrRaw = ocrRaw,
                        ocrDebug = ocrDebug,
                        number = number, expiry = expiry, cvv = cvv, note = note,
                        pageBg = pageBg,
                        colorTag = colorTag, bankKey = bankKey, bankAuto = bankAuto,
                        cardType = cardType, cardOrg = cardOrg,
                        candidates = frontPhoto?.let { rankBanksByColor(it, 3) } ?: emptyList(),
                        onSide = { side = it },
                        onCamera = { onRequestCamera(); screen = "camera" },
                        onPickPhoto = { markExternal(); pickCardPhoto.launch("image/*") },
                        onRetake = {
                            if (side == "front") {
                                frontPhoto = null; frontStatus = ""
                                deleteQuietly(frontRawPath); frontRawPath = ""
                            } else {
                                backPhoto = null; backStatus = ""
                                deleteQuietly(backRawPath); backRawPath = ""
                            }
                        },
                        onNumber = { v ->
                            number = v
                            val bin = matchBin(v)
                            if (bin != null) { bankKey = bin.key; bankAuto = true }
                            cardType = cardTypeFor(v, bin)
                            cardOrg = orgFor(v)
                        },
                        onExpiry = { expiry = it }, onCvv = { cvv = it }, onNote = { note = it },
                        onColor = { colorTag = it }, onBank = { bankKey = it; bankAuto = false },
                        onCardType = { cardType = it }, onCardOrg = { cardOrg = it },
                        onPickBankDialog = { showBankPicker = true },
                        onBack = { screen = "list" },
                        onSave = {
                            val d = digitsOnly(number)
                            val art = BANK_ART.firstOrNull { it.key == bankKey } ?: BANK_ART[0]
                            val id = "c" + System.currentTimeMillis()
                            val frontPath = frontPhoto?.let { saveBitmap(filesDir, "photos", "${id}_front", it) } ?: ""
                            val backPath = backPhoto?.let { saveBitmap(filesDir, "photos", "${id}_back", it) } ?: ""
                            val rawFront = promoteRawPhoto(filesDir, frontRawPath, id, "front")
                            val rawBack = promoteRawPhoto(filesDir, backRawPath, id, "back")
                            frontRawPath = ""
                            backRawPath = ""
                            val card = Card(
                                id = id, bankKey = art.key, bank = art.name,
                                cardType = cardType, org = cardOrg,
                                number = d, expiry = normalizeExpiry(expiry), cvv = cvv.trim(),
                                colorTag = colorTag, note = note, createdAt = nowStamp(),
                                lastViewedAt = nowStamp(), diyTheme = "深海蓝", diyPattern = "waves",
                                photoFrontPath = frontPath, photoBackPath = backPath,
                                rawFrontPath = rawFront, rawBackPath = rawBack
                            )
                            persist(listOf(card) + cards)
                            selectedId = card.id
                            screen = "detail"
                            toast(S.fill("saved_card", "bank" to art.name, "type" to S.type(cardType), "org" to S.org(cardOrg)))
                        }
                    )
                    "camera" -> CameraCaptureScreen(
                        side = side,
                        granted = cameraGranted.value,
                        alias = alias,
                        topColor = topColor,
                        onRequestPermission = onRequestCamera,
                        onOpenSettings = onOpenSettings,
                        onCaptured = { bmp ->
                            applyPhoto(bmp, side)
                            screen = "capture"
                        },
                        onManual = { screen = "capture" },
                        onCancel = { screen = "capture" }
                    )
                    "detail" -> if (selected != null) {
                        DetailScreen(
                            card = selected,
                            pageBg = pageBg,
                            onBack = { screen = "list" },
                            onEdit = { c ->
                                persist(cards.map { if (it.id == c.id) c else it })
                                toast(S["updated"])
                            },
                            onDelete = {
                                persist(cards.filter { it.id != selected.id })
                                deleteQuietly(selected.rawFrontPath)
                                deleteQuietly(selected.rawBackPath)
                                screen = "list"
                                toast(S["deleted"])
                            },
                            onCopy = {
                                val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText("card", selected.number))
                                lastCopied = selected.number
                                toast(S["copied"])
                                scope.launch { delay(30000); clearClipboardIfMine() }
                            },
                            onExportPhoto = { path, name ->
                                markExternal()
                                if (!shareCardPhoto(context, path, name)) toast(S["export_fail"])
                            },
                            onDiy = {
                                diyTargetId = selected.id
                                diyDraftImagePath = selected.diyImagePath
                                screen = "diy"
                            },
                            requireVerify = ::requireVerify
                        )
                    } else { screen = "list" }
                    "diy" -> if (diyCard != null) {
                        DiyScreen(
                            card = diyCard,
                            draftImagePath = diyDraftImagePath,
                            draftImage = loadBitmap(diyDraftImagePath)?.asImageBitmap(),
                            pageBg = pageBg,
                            onPickImage = { markExternal(); pickDiyImage.launch("image/*") },
                            onClearImage = {
                                if (diyDraftImagePath.isNotBlank() && diyDraftImagePath != diyCard.diyImagePath) {
                                    File(diyDraftImagePath).delete()
                                }
                                diyDraftImagePath = ""
                            },
                            onSave = { theme, pattern, imagePath ->
                                persist(cards.map {
                                    if (it.id == diyCard.id) it.copy(diyTheme = theme, diyPattern = pattern, diyImagePath = imagePath)
                                    else it
                                })
                                if (diyCard.diyImagePath.isNotBlank() && diyCard.diyImagePath != imagePath) {
                                    File(diyCard.diyImagePath).delete()
                                }
                                toast(S["diy_saved"])
                                screen = "detail"
                            },
                            onCancel = {
                                if (diyDraftImagePath.isNotBlank() && diyDraftImagePath != diyCard.diyImagePath) {
                                    File(diyDraftImagePath).delete()
                                }
                                diyDraftImagePath = ""
                                screen = "detail"
                            }
                        )
                    } else { screen = "list" }
                    "settings" -> SettingsScreen(
                        settings = settings,
                        cardCount = cards.size,
                        pageBg = pageBg,
                        hasBgImage = hasBg,
                        onSettings = { applySettings(it) },
                        onImportBg = { markExternal(); pickBgImage.launch("image/*") },
                        onRemoveBg = {
                            val old = settings.bgImagePath
                            applySettings(settings.copy(bgImagePath = ""))
                            deleteQuietly(old)
                            toast(S["bg_cleared"])
                        },
                        onBack = { screen = "list" },
                        onClearAll = {
                            clearAllData(filesDir)
                            val d = dek
                            if (d != null) saveEncryptedCards(filesDir, d, emptyList())
                            cards = emptyList()
                            screen = "list"
                            toast(S["cleared_all"])
                        },
                        onLockNow = { lockNow() },
                        onChangePin = { old, new ->
                            val ok = VaultCrypto.changePin(filesDir, old, new)
                            if (ok) toast(S["pin_changed"])
                            ok
                        },
                        onExportBackup = {
                            markExternal()
                            exportBackupLauncher.launch("CardVault_backup_" + nowStamp().replace("-", "").replace(" ", "_").replace(":", "") + ".cvault")
                        },
                        onImportBackup = {
                            markExternal()
                            importBackupLauncher.launch(arrayOf("*/*"))
                        },
                        onEmergencyWipe = { wipeAll() }
                    )
                }
                if (showBankPicker) {
                    BankPickerDialog(
                        currentKey = bankKey,
                        onPick = { bankKey = it; bankAuto = false; showBankPicker = false },
                        onDismiss = { showBankPicker = false }
                    )
                }
                pendingImport?.let { hdr ->
                    BackupPinDialog(
                        onDismiss = { pendingImport = null },
                        onSubmit = { pwd ->
                            val res = VaultCrypto.unlockBackup(hdr, pwd)
                            if (res == null) S["backup_wrong_pin"]
                            else {
                                val ok = VaultCrypto.applyBackup(filesDir, hdr, res.first, res.second)
                                if (!ok) S["backup_bad_file"]
                                else {
                                    dek = res.first
                                    cards = loadEncryptedCards(filesDir, res.first) ?: emptyList()
                                    selectedId = null
                                    screen = "list"
                                    pendingImport = null
                                    toast(S["backup_imported"])
                                    null
                                }
                            }
                        }
                    )
                }
                if (rooted && !rootWarned) {
                    AlertDialog(
                        onDismissRequest = { rootWarned = true },
                        title = { Text(S["root_warn_title"], fontSize = 16.sp, fontWeight = FontWeight.Bold) },
                        text = { Text(S["root_warn_text"], fontSize = 12.sp, lineHeight = 18.sp) },
                        confirmButton = {
                            TextButton(onClick = { rootWarned = true }) { Text(S["root_warn_ok"], color = Orange, fontWeight = FontWeight.Bold) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun Header(title: String, subtitle: String, onBack: (() -> Unit)? = null, right: (@Composable () -> Unit)? = null) {
    val top = LocalTopColor.current
    Column(Modifier.fillMaxWidth().background(top).padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(17.dp))
                        .background(Color.White.copy(alpha = 0.12f)).clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) { Text("‹", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(Orange))
                    Spacer(Modifier.width(8.dp))
                    Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(5.dp))
                Text(subtitle, color = Color.White.copy(alpha = 0.62f), fontSize = 11.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (right != null) {
                Spacer(Modifier.width(8.dp))
                right()
            }
        }
    }
}

@Composable
private fun ListScreen(
    cards: List<Card>, search: String, pageBg: Color, onSearch: (String) -> Unit,
    onAdd: () -> Unit, onOpen: (String) -> Unit,
    onSettings: () -> Unit
) {
    val S = LocalStrings.current
    val q = search.trim().lowercase()
    val list = if (q.isBlank()) cards else cards.filter { c ->
        listOf(c.bank, c.last4, c.colorTag, S.color(c.colorTag), c.note, c.number, c.cardType, S.type(c.cardType), c.org, S.org(c.org)).any {
            it.lowercase().contains(q)
        }
    }
    Column(Modifier.fillMaxSize().background(pageBg)) {
        Header(
            S["list_title"], S["list_sub"],
            right = {
                Text(
                    S["settings"], color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.14f))
                        .clickable(onClick = onSettings).padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        )
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            OutlinedTextField(
                value = search, onValueChange = onSearch,
                placeholder = { Text(S["search_hint"], fontSize = 12.sp, color = Muted) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardWhite, unfocusedContainerColor = CardWhite
                )
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            if (list.isEmpty()) {
                Surface(Modifier.fillMaxWidth().padding(top = 28.dp), shape = RoundedCornerShape(18.dp), color = CardWhite, shadowElevation = 1.dp) {
                    Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(54.dp).clip(RoundedCornerShape(27.dp)).background(SoftBlue), contentAlignment = Alignment.Center) {
                            Text("＋", color = Navy, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(if (cards.isEmpty()) S["empty_title"] else S["empty_search_title"], color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(if (cards.isEmpty()) S["empty_desc"] else S["empty_search_desc"], color = Muted, fontSize = 12.sp)
                    }
                }
            } else {
                list.forEach { card ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)
                            .clip(RoundedCornerShape(18.dp)).clickable { onOpen(card.id) },
                        shape = RoundedCornerShape(18.dp), color = CardWhite, shadowElevation = 1.dp
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            DiyCardView(card, loadBitmap(card.diyImagePath)?.asImageBitmap())
                            Spacer(Modifier.height(11.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(card.bank, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(5.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        TagChip(S.type(card.cardType), SoftBlue, Navy)
                                        TagChip(S.org(card.org), Color(0xFFFFF2E6), Color(0xFFC65A0B))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(tagColor(card.colorTag)))
                                            Spacer(Modifier.width(3.dp))
                                            Text(S.color(card.colorTag), color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text("•••• ${card.last4}", color = Muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    if (card.note.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(card.note, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Box(Modifier.size(30.dp).clip(RoundedCornerShape(15.dp)).background(SoftBlue), contentAlignment = Alignment.Center) {
                                    Text("›", color = Navy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().background(CardWhite).padding(16.dp)) {
            Button(
                onClick = onAdd, modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Orange)
            ) {
                Text(S["add_card"], color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ChoiceChip(
    label: String, selected: Boolean, onClick: () -> Unit,
    modifier: Modifier = Modifier, dot: Color? = null
) {
    val accent = LocalTopColor.current
    Row(
        modifier = modifier
            .border(if (selected) 1.8.dp else 1.dp, if (selected) accent else FieldBorder, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.08f) else Color.White)
            .clickable(onClick = onClick).padding(horizontal = 2.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        if (dot != null) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(dot))
            Spacer(Modifier.width(4.dp))
        }
        Text(label, fontSize = 11.sp, color = if (selected) accent else Ink,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SectionCard(badge: String, title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 1.dp) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)).background(Orange), contentAlignment = Alignment.Center) {
                    Text(badge, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                Text(title, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun CaptureScreen(
    side: String, frontPhoto: Bitmap?, backPhoto: Bitmap?,
    frontStatus: String, backStatus: String, ocrRaw: String, ocrDebug: String,
    number: String, expiry: String, cvv: String, note: String,
    pageBg: Color, colorTag: String, bankKey: String, bankAuto: Boolean,
    cardType: String, cardOrg: String,
    candidates: List<Pair<BankArt, Int>>,
    onSide: (String) -> Unit, onCamera: () -> Unit, onPickPhoto: () -> Unit,
    onRetake: () -> Unit,
    onNumber: (String) -> Unit, onExpiry: (String) -> Unit, onCvv: (String) -> Unit,
    onNote: (String) -> Unit, onColor: (String) -> Unit, onBank: (String) -> Unit,
    onCardType: (String) -> Unit, onCardOrg: (String) -> Unit,
    onPickBankDialog: () -> Unit, onBack: () -> Unit, onSave: () -> Unit
) {
    val S = LocalStrings.current
    val top = LocalTopColor.current
    val d = digitsOnly(number)
    val binHit = matchBin(number)
    val validLuhn = luhnValid(number)
    val numberOk = d.length in 13..19 && validLuhn
    val expiryOk = digitsOnly(expiry).length == 4 && digitsOnly(expiry).take(2).toIntOrNull()?.let { it in 1..12 } == true
    val missing = buildList {
        if (!numberOk) add(S["missing_number"])
        if (!expiryOk) add(S["missing_expiry"])
        if (bankKey.isBlank()) add(S["missing_bank"])
    }
    val canSave = missing.isEmpty()
    val art = BANK_ART.firstOrNull { it.key == bankKey }
    val activePhoto = if (side == "front") frontPhoto else backPhoto
    val activeStatus = if (side == "front") frontStatus else backStatus
    Column(Modifier.fillMaxSize().background(pageBg)) {
        Header(S["capture_title"], S["capture_sub"], onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            SectionCard("1", S["sec_photos"]) {
                Row(Modifier.fillMaxWidth().background(Color(0xFFF0F4F8), RoundedCornerShape(12.dp)).padding(4.dp)) {
                    listOf("front" to S["side_front"], "back" to S["side_back"]).forEach { (k, label) ->
                        val on = side == k
                        val done = if (k == "front") frontPhoto != null else backPhoto != null
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                                .background(if (on) top else Color.Transparent)
                                .clickable { onSide(k) }.padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label + (if (done) " ✓" else ""), color = if (on) Color.White else Muted,
                                fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(if (side == "front") S["current_front"] else S["current_back"], color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onCamera, modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = top)
                    ) { Text(if (side == "front") S["take_front"] else S["take_back"], fontSize = 12.sp, color = Color.White) }
                    OutlinedButton(
                        onClick = onPickPhoto, modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(if (side == "front") S["pick_front"] else S["pick_back"], fontSize = 12.sp, maxLines = 1) }
                }
                if (activePhoto != null) {
                    Spacer(Modifier.height(12.dp))
                    Image(activePhoto.asImageBitmap(), "photo preview", contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(156.dp).clip(RoundedCornerShape(12.dp)))
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(activeStatus, color = OkGreen, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = onRetake) { Text(S["remove"], fontSize = 11.sp, color = Danger) }
                    }
                    if (ocrRaw.isNotBlank() && side == "front") {
                        Text(S["ocr_raw_prefix"] + ocrRaw.replace("\n", " / "), color = Muted, fontSize = 9.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (ocrDebug.isNotBlank()) {
                        Text(S["ocr_diag_prefix"] + ocrDebug, color = Color(0xFF8A6D3B), fontSize = 9.sp,
                            maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Text(S["photo_hint"], color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                }
                if (side == "front" && candidates.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(S["color_candidates"], color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        candidates.forEach { (a, score) ->
                            ChoiceChip("${a.short} $score%", bankKey == a.key, { onBank(a.key) }, Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            SectionCard("2", S["sec_info"]) {
                OutlinedTextField(
                    value = number, onValueChange = onNumber,
                    label = { Text(S["label_number"], fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp)
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    when {
                        numberOk && binHit != null -> S.fill("luhn_ok_bin", "bank" to binHit.name)
                        numberOk -> S["luhn_ok"]
                        number.isBlank() -> S["luhn_empty"]
                        else -> S["luhn_fail"]
                    },
                    color = if (numberOk) OkGreen else if (number.isBlank()) Muted else Danger,
                    fontSize = 11.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(S["label_expiry"], color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(5.dp))
                ExpiryFields(value = expiry, onValueChange = onExpiry, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = cvv, onValueChange = { onCvv(digitsOnly(it).take(4)) },
                    label = { Text(S["label_cvv"], fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note, onValueChange = onNote,
                    label = { Text(S["label_note"], fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp)
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(S["bank"] + ": " + (art?.name ?: S["not_selected"]), color = Ink, fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (bankAuto) {
                        TagChip(S["auto_matched"], Color(0xFFE7F5EC), OkGreen)
                        Spacer(Modifier.width(6.dp))
                    }
                    TextButton(onClick = onPickBankDialog) {
                        Text(if (art == null) S["choose_bank"] else S["manual_correct"], fontSize = 12.sp, color = Orange)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(S["card_type"], color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CARD_TYPES.forEach { t ->
                        ChoiceChip(S.type(t), cardType == t, { onCardType(t) }, Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(S["card_org"], color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                CARD_ORGS.chunked(2).forEach { rowOrgs ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowOrgs.forEach { o ->
                            ChoiceChip(S.org(o), cardOrg == o, { onCardOrg(o) }, Modifier.weight(1f))
                        }
                        repeat(2 - rowOrgs.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text(S["color_tag"], color = Muted, fontSize = 11.sp)
                Spacer(Modifier.height(6.dp))
                COLOR_TAGS.chunked(3).forEach { rowTags ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowTags.forEach { tag ->
                            ChoiceChip(S.color(tag), colorTag == tag, { onColor(tag) }, Modifier.weight(1f), dot = tagColor(tag))
                        }
                        repeat(3 - rowTags.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onSave, enabled = canSave, modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = top, disabledContainerColor = Color(0xFFB9C5D0))
            ) {
                Text(if (canSave) S["save_card"] else S["fix_required"], color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            if (missing.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(S["missing_prefix"] + missing.joinToString(", "), color = Danger, fontSize = 10.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text(S["experience_note"], color = Muted, fontSize = 10.sp, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DetailScreen(
    card: Card,
    pageBg: Color,
    onBack: () -> Unit, onEdit: (Card) -> Unit, onDelete: () -> Unit,
    onCopy: () -> Unit, onExportPhoto: (String, String) -> Unit, onDiy: () -> Unit,
    requireVerify: (String, () -> Unit) -> Unit
) {
    val S = LocalStrings.current
    val top = LocalTopColor.current
    var showFull by remember { mutableStateOf(false) }
    var cvvRevealed by remember(card.id) { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var editNote by remember { mutableStateOf(card.note) }
    var editExpiry by remember { mutableStateOf(card.expiry) }
    var editCvv by remember { mutableStateOf(card.cvv) }
    var editTag by remember { mutableStateOf(card.colorTag) }
    var editType by remember { mutableStateOf(card.cardType) }
    var editOrg by remember { mutableStateOf(card.org) }

    LaunchedEffect(cvvRevealed) {
        if (cvvRevealed) {
            delay(10000)
            cvvRevealed = false
        }
    }

    Column(Modifier.fillMaxSize().background(pageBg)) {
        Header(S["detail_title"], S["detail_sub"], onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            DiyCardView(card, loadBitmap(card.diyImagePath)?.asImageBitmap())
            Spacer(Modifier.height(8.dp))
            Text(S["detail_card_note"], color = Muted, fontSize = 10.sp, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(14.dp))
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 1.dp) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                    InfoRow(S["info_number"], fmtCardNumber(card.number, !showFull)) {
                        TextButton(onClick = { showFull = !showFull }) {
                            Text(if (showFull) S["hide"] else S["show"], fontSize = 11.sp, color = Orange)
                        }
                    }
                    Line()
                    InfoRow(S["info_expiry"], if (digitsOnly(card.expiry).length == 4) digitsOnly(card.expiry).take(2) + "/" + digitsOnly(card.expiry).drop(2) else card.expiry.ifBlank { "—" }, action = {
                        TextButton(onClick = { editing = true }) { Text(S["edit"], fontSize = 11.sp, color = Orange) }
                    })
                    Line()
                    InfoRow(S["info_cvv"], if (card.cvv.isBlank()) "—" else if (cvvRevealed) card.cvv else "•••", action = {
                        if (card.cvv.isNotBlank()) {
                            TextButton(onClick = {
                                if (cvvRevealed) cvvRevealed = false
                                else requireVerify(S["cvv_verify_reason"]) { cvvRevealed = true }
                            }) { Text(if (cvvRevealed) S["hide"] else S["view"], fontSize = 11.sp, color = Orange) }
                        }
                    })
                    Line()
                    InfoRow(S["info_bank"], card.bank)
                    Line()
                    InfoRow(S["info_type"], S.type(card.cardType))
                    Line()
                    InfoRow(S["info_org"], S.org(card.org))
                    Line()
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(S["info_tag"], color = Muted, fontSize = 12.sp, modifier = Modifier.width(88.dp))
                        Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(tagColor(card.colorTag)))
                        Spacer(Modifier.width(6.dp))
                        Text(S.color(card.colorTag), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    Line()
                    InfoRow(S["info_note"], card.note.ifBlank { "—" })
                    Line()
                    InfoRow(S["info_last_viewed"], card.lastViewedAt)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCopy, modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(12.dp)) {
                    Text(S["copy_number"], fontSize = 12.sp)
                }
                OutlinedButton(onClick = onDiy, modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(12.dp)) {
                    Text(S["diy_entry"], fontSize = 12.sp)
                }
            }
            val rawFront = card.rawFrontPath.isNotBlank() && File(card.rawFrontPath).exists()
            val rawBack = card.rawBackPath.isNotBlank() && File(card.rawBackPath).exists()
            val shotFront = if (rawFront) card.rawFrontPath
                else if (card.photoFrontPath.isNotBlank() && File(card.photoFrontPath).exists()) card.photoFrontPath else ""
            val shotBack = if (rawBack) card.rawBackPath
                else if (card.photoBackPath.isNotBlank() && File(card.photoBackPath).exists()) card.photoBackPath else ""
            if (shotFront.isNotBlank() || shotBack.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 1.dp) {
                    Column(Modifier.padding(14.dp)) {
                        Text(S["raw_photos_title"], color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(S["raw_photos_desc"], color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (shotFront.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { onExportPhoto(shotFront, cardPhotoName(card, "正面")) },
                                    modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(12.dp)
                                ) { Text(if (rawFront) S["export_front_raw"] else S["export_front_photo"], fontSize = 11.sp, maxLines = 1) }
                            }
                            if (shotBack.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { onExportPhoto(shotBack, cardPhotoName(card, "背面")) },
                                    modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(12.dp)
                                ) { Text(if (rawBack) S["export_back_raw"] else S["export_back_photo"], fontSize = 11.sp, maxLines = 1) }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onDelete, modifier = Modifier.fillMaxWidth().height(46.dp), shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger)) {
                Text(S["delete_card"], fontSize = 13.sp)
            }
            Spacer(Modifier.height(10.dp))
        }
    }
    if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(S["edit_title"], fontSize = 17.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(S["label_expiry"], color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                    ExpiryFields(value = editExpiry, onValueChange = { editExpiry = it }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = editCvv, onValueChange = { editCvv = it },
                        label = { Text("CVV") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp),
                        visualTransformation = PasswordVisualTransformation())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = editNote, onValueChange = { editNote = it },
                        label = { Text(S["label_note"]) }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(S["card_type"], color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CARD_TYPES.forEach { t ->
                            ChoiceChip(S.type(t), editType == t, { editType = t }, Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(S["card_org"], color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                    CARD_ORGS.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { o -> ChoiceChip(S.org(o), editOrg == o, { editOrg = o }, Modifier.weight(1f)) }
                            repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                    Text(S["info_tag"], color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(4.dp))
                    COLOR_TAGS.chunked(3).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { t -> ChoiceChip(S.color(t), editTag == t, { editTag = t }, Modifier.weight(1f), dot = tagColor(t)) }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onEdit(card.copy(expiry = editExpiry.trim(), cvv = editCvv.trim(), note = editNote,
                        colorTag = editTag, cardType = editType, org = editOrg))
                    editing = false
                }) { Text(S["save"], color = top, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text(S["cancel"], color = Muted) } }
        )
    }
}

@Composable
private fun DiyScreen(
    card: Card, draftImagePath: String, draftImage: ImageBitmap?, pageBg: Color,
    onPickImage: () -> Unit, onClearImage: () -> Unit,
    onSave: (String, String, String) -> Unit, onCancel: () -> Unit
) {
    val S = LocalStrings.current
    var draftTheme by remember(card.id) { mutableStateOf(card.diyTheme) }
    var draftPattern by remember(card.id) { mutableStateOf(card.diyPattern) }
    val previewCard = card.copy(diyTheme = draftTheme, diyPattern = draftPattern)
    Column(Modifier.fillMaxSize().background(pageBg)) {
        Header(S["diy_title"], S["diy_sub"], onCancel)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp)) {
            DiyCardView(previewCard, draftImage)
            Spacer(Modifier.height(16.dp))
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 1.dp) {
                Column(Modifier.padding(14.dp)) {
                    Text(S["diy_colors"], color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    DIY_THEMES.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                            row.forEach { (name, color) ->
                                Column(Modifier.weight(1f)) {
                                    Box(
                                        Modifier.fillMaxWidth().height(40.dp)
                                            .border(if (draftTheme == name) 2.dp else 1.dp,
                                                if (draftTheme == name) Orange else FieldBorder, RoundedCornerShape(9.dp))
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(Brush.linearGradient(listOf(Color(color), darken(Color(color), 0.55f))))
                                            .clickable { draftTheme = name }
                                    )
                                    Text(S.theme(name), color = Muted, fontSize = 10.sp, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(S["diy_pattern"], color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DIY_PATTERNS.forEach { k ->
                            ChoiceChip(S.pattern(k), draftPattern == k, { draftPattern = k }, Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(S["diy_local_image"], color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onPickImage, modifier = Modifier.fillMaxWidth().height(44.dp), shape = RoundedCornerShape(12.dp)) {
                        Text(S["diy_pick"], fontSize = 12.sp)
                    }
                    if (draftImagePath.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = onClearImage, modifier = Modifier.fillMaxWidth().height(44.dp), shape = RoundedCornerShape(12.dp)) {
                            Text(S["diy_clear"], fontSize = 12.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        Row(Modifier.fillMaxWidth().background(CardWhite).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(13.dp)) {
                Text(S["cancel"], fontSize = 13.sp)
            }
            Button(
                onClick = { onSave(draftTheme, draftPattern, draftImagePath) },
                modifier = Modifier.weight(1.4f).height(50.dp), shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Orange)
            ) { Text(S["diy_save"], color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SettingsScreen(
    settings: AppSettings,
    cardCount: Int,
    pageBg: Color,
    hasBgImage: Boolean,
    onSettings: (AppSettings) -> Unit,
    onImportBg: () -> Unit,
    onRemoveBg: () -> Unit,
    onBack: () -> Unit,
    onClearAll: () -> Unit,
    onLockNow: () -> Unit,
    onChangePin: (String, String) -> Boolean,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onEmergencyWipe: () -> Unit
) {
    val S = LocalStrings.current
    val ctx = LocalContext.current
    val ver = remember {
        try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "" } catch (_: Exception) { "" }
    }
    val bgPreview = remember(settings.bgImagePath) { loadBitmap(settings.bgImagePath)?.asImageBitmap() }
    val preset = TOP_COLORS.firstOrNull { it.color == settings.topColor } ?: TOP_COLORS[0]
    val page = if (hasBgImage) Color.Transparent else pageBg
    var showChangePin by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(page)) {
        Header(S["settings_title"], S["settings_sub"], onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 1.dp) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)).background(LocalTopColor.current), contentAlignment = Alignment.Center) {
                            Text("1", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(S["module_appearance"], color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(S["top_color"], color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text(S["top_color_desc"], color = Muted, fontSize = 10.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TOP_COLORS.forEach { p ->
                            val on = settings.topColor == p.color
                            Box(
                                Modifier.size(40.dp).clip(RoundedCornerShape(20.dp))
                                    .border(if (on) 2.5.dp else 1.dp, if (on) Orange else FieldBorder, RoundedCornerShape(20.dp))
                                    .padding(4.dp).clip(RoundedCornerShape(20.dp))
                                    .background(Color(p.color)).clickable { onSettings(settings.copy(topColor = p.color)) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (on) Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(Color.White))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(S["topcolor_" + preset.key], color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(14.dp))
                    Line()
                    Spacer(Modifier.height(14.dp))
                    Text(S["bg_image"], color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text(S["bg_desc"], color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    Spacer(Modifier.height(10.dp))
                    if (bgPreview != null) {
                        Image(bgPreview, "background preview", contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(12.dp)))
                        Spacer(Modifier.height(10.dp))
                    } else {
                        Box(
                            Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF2F5F8)).border(1.dp, FieldBorder, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) { Text(S["bg_none"], color = Muted, fontSize = 11.sp) }
                        Spacer(Modifier.height(10.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onImportBg, modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LocalTopColor.current)
                        ) { Text(if (hasBgImage) S["bg_replace"] else S["bg_import"], color = Color.White, fontSize = 12.sp, maxLines = 1) }
                        if (hasBgImage) {
                            OutlinedButton(onClick = onRemoveBg, modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger)) {
                                Text(S["bg_remove"], fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 1.dp) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)).background(Orange), contentAlignment = Alignment.Center) {
                            Text("2", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(S["module_general"], color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(S["lang_title"], color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(3.dp))
                    Text(S["lang_desc"], color = Muted, fontSize = 10.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("zh" to "简体中文", "en" to "English", "ja" to "日本語").forEach { (code, label) ->
                            ChoiceChip(label, settings.lang == code, { onSettings(settings.copy(lang = code)) }, Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Line()
                    Spacer(Modifier.height(14.dp))
                    Text(S["security_title"], color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(S["security_desc"], color = Muted, fontSize = 10.sp, lineHeight = 16.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onLockNow, modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LocalTopColor.current)
                        ) { Text(S["lock_now"], color = Color.White, fontSize = 12.sp, maxLines = 1) }
                        OutlinedButton(onClick = { showChangePin = true }, modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(12.dp)) {
                            Text(S["change_pin"], fontSize = 12.sp, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Line()
                    Spacer(Modifier.height(14.dp))
                    Text(S["cvv_protect_title"], color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(S["cvv_protect_desc"], color = Muted, fontSize = 10.sp, lineHeight = 16.sp)
                    Spacer(Modifier.height(16.dp))
                    Line()
                    Spacer(Modifier.height(14.dp))
                    Text(S["backup_title"], color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(S["backup_desc"], color = Muted, fontSize = 10.sp, lineHeight = 16.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onExportBackup, modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = LocalTopColor.current)
                        ) { Text(S["export_backup"], color = Color.White, fontSize = 12.sp, maxLines = 1) }
                        OutlinedButton(onClick = onImportBackup, modifier = Modifier.weight(1f).height(44.dp), shape = RoundedCornerShape(12.dp)) {
                            Text(S["import_backup"], fontSize = 12.sp, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Line()
                    Spacer(Modifier.height(14.dp))
                    Text(S["about_title"], color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(S.fill("about_text", "ver" to ver, "n" to cardCount.toString()), color = Muted, fontSize = 11.sp, lineHeight = 17.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 1.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text(S["clear_title"], color = Danger, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(5.dp))
                    Text(S["clear_desc"], color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onClearAll, modifier = Modifier.fillMaxWidth().height(44.dp), shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger)
                    ) { Text(S["clear_btn"], fontSize = 12.sp) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = CardWhite, shadowElevation = 1.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text(S["emergency_title"], color = Danger, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(5.dp))
                    Text(S["emergency_desc"], color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(12.dp))
                            .background(Danger.copy(alpha = 0.06f)).border(1.dp, Danger, RoundedCornerShape(12.dp))
                            .combinedClickable(onClick = {}, onLongClick = onEmergencyWipe),
                        contentAlignment = Alignment.Center
                    ) { Text(S["emergency_btn"], color = Danger, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(S["footer_note"], color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
            Spacer(Modifier.height(12.dp))
        }
    }
    if (showChangePin) {
        ChangePinDialog(onDismiss = { showChangePin = false }, onSubmit = onChangePin)
    }
}

@Composable
private fun ChangePinDialog(onDismiss: () -> Unit, onSubmit: (String, String) -> Boolean) {
    val S = LocalStrings.current
    var old by remember { mutableStateOf("") }
    var n1 by remember { mutableStateOf("") }
    var n2 by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(S["change_pin_title"], fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = old, onValueChange = { old = digitsOnly(it).take(6); error = "" },
                    label = { Text(S["pin_old"], fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    shape = RoundedCornerShape(12.dp), visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = n1, onValueChange = { n1 = digitsOnly(it).take(6); error = "" },
                    label = { Text(S["pin_new"], fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    shape = RoundedCornerShape(12.dp), visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = n2, onValueChange = { n2 = digitsOnly(it).take(6); error = "" },
                    label = { Text(S["pin_confirm"], fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    shape = RoundedCornerShape(12.dp), visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                if (error.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(error, color = Danger, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    old.length != 6 || n1.length != 6 || n2.length != 6 -> error = S["pin_format"]
                    n1 != n2 -> error = S["pin_mismatch"]
                    else -> if (onSubmit(old, n1)) onDismiss() else error = S["pin_wrong_old"]
                }
            }) { Text(S["save"], color = Orange, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(S["cancel"], color = Muted) } }
    )
}

@Composable
private fun BackupPinDialog(onDismiss: () -> Unit, onSubmit: (String) -> String?) {
    val S = LocalStrings.current
    var pwd by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(S["backup_pin_title"], fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(S["backup_pin_desc"], color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = pwd, onValueChange = { pwd = digitsOnly(it).take(6); error = "" },
                    label = { Text("PIN", fontSize = 12.sp) }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    shape = RoundedCornerShape(12.dp), visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                if (error.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(error, color = Danger, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (pwd.length != 6) error = S["pin_format"]
                else {
                    val err = onSubmit(pwd)
                    if (err != null) error = err
                }
            }) { Text(S["save"], color = Orange, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(S["cancel"], color = Muted) } }
    )
}

@Composable
private fun ExpiryFields(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val S = LocalStrings.current
    val parts = value.split("/")
    val raw = digitsOnly(value).take(4)
    val mm = if (parts.size >= 2) parts[0].filter { it.isDigit() }.take(2) else raw.take(2)
    val yy = if (parts.size >= 2) parts[1].filter { it.isDigit() }.take(2) else raw.drop(2).take(2)
    val yyFocus = remember { FocusRequester() }
    fun emit(m: String, y: String) {
        onValueChange(if (m.isEmpty() && y.isEmpty()) "" else m + "/" + y)
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = mm,
            onValueChange = { input ->
                val n = input.filter { it.isDigit() }.take(2)
                emit(n, yy)
                if (n.length == 2 && yy.isEmpty()) {
                    try { yyFocus.requestFocus() } catch (_: Exception) { }
                }
            },
            label = { Text(S["expiry_mm"], fontSize = 11.sp) },
            modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Text("/", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp))
        OutlinedTextField(
            value = yy,
            onValueChange = { input -> emit(mm, input.filter { it.isDigit() }.take(2)) },
            label = { Text(S["expiry_yy"], fontSize = 11.sp) },
            modifier = Modifier.weight(1f).focusRequester(yyFocus), singleLine = true, shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
    }
}

@Composable
private fun BankPickerDialog(currentKey: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val S = LocalStrings.current
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    val list = BANK_ART.filter { a ->
        q.isBlank() || a.name.lowercase().contains(q) || a.short.lowercase().contains(q) || a.key.contains(q)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(S["bank_picker_title"], fontSize = 17.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    placeholder = { Text(S["bank_search"], fontSize = 12.sp, color = Muted) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp)
                )
                Spacer(Modifier.height(8.dp))
                Column(Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    if (list.isEmpty()) {
                        Text(S["bank_empty"], color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 18.dp))
                    } else {
                        list.forEach { a ->
                            val on = a.key == currentKey
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(10.dp))
                                    .background(if (on) SoftBlue else Color.Transparent)
                                    .clickable { onPick(a.key) }.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(Color(a.color)))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(a.name, color = Ink, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                                    Text(a.short + " · " + a.key, color = Muted, fontSize = 10.sp)
                                }
                                if (on) Text("✓", color = Orange, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(S["close"]) } }
    )
}

@Composable
private fun Line() = Box(Modifier.fillMaxWidth().height(1.dp).background(Divider))

@Composable
private fun TagChip(text: String, bg: Color, fg: Color) {
    Text(text, color = fg, fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.background(bg, RoundedCornerShape(5.dp)).padding(horizontal = 6.dp, vertical = 2.dp))
}

@Composable
private fun InfoRow(label: String, value: String, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, fontSize = 12.sp, modifier = Modifier.width(88.dp))
        Text(value, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}
