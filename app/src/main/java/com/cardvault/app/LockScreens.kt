package com.cardvault.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
private fun PinBackdrop(bg: ImageBitmap?) {
    if (bg != null) {
        Image(bg, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.56f)))
    } else {
        Box(Modifier.fillMaxSize().background(Paper))
    }
}

@Composable
private fun StepPill(text: String) {
    val shape = RoundedCornerShape(16.dp)
    Text(
        text, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(shape).background(Color.White.copy(alpha = 0.58f))
            .border(1.dp, Color.White.copy(alpha = 0.86f), shape)
            .padding(horizontal = 16.dp, vertical = 7.dp)
    )
}

@Composable
private fun GlassAction(label: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier.height(48.dp).alpha(if (enabled) 1f else 0.4f).clip(shape)
            .background(Color.White.copy(alpha = 0.58f))
            .border(1.dp, Color.White.copy(alpha = 0.88f), shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun PinDots(count: Int, error: Boolean) {
    val accent = LocalTopColor.current
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(6) { i ->
            val on = i < count
            val edge = if (error) Danger else if (on) accent else Color(0xFF8FA1B3)
            val shape = RoundedCornerShape(7.dp)
            Box(
                Modifier.size(14.dp).clip(shape)
                    .background(if (on) edge else Color.White.copy(alpha = 0.55f))
                    .border(1.5.dp, edge, shape)
            )
        }
    }
}

@Composable
fun PinPad(enabled: Boolean, onDigit: (Char) -> Unit, onClear: () -> Unit, onBackspace: () -> Unit) {
    val S = LocalStrings.current
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("C", "0", "<"))
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { key ->
                    val soft = key == "C" || key == "<"
                    Box(
                        Modifier.weight(1f).height(56.dp).alpha(if (enabled) 1f else 0.35f).clip(shape)
                            .background(Color.White.copy(alpha = if (soft) 0.36f else 0.58f))
                            .border(1.dp, Color.White.copy(alpha = 0.86f), shape)
                            .clickable(enabled = enabled) {
                                when (key) {
                                    "C" -> onClear()
                                    "<" -> onBackspace()
                                    else -> onDigit(key[0])
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        when (key) {
                            "C" -> Text(S["pin_clear"], color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            "<" -> Text("⌫", color = Muted, fontSize = 19.sp)
                            else -> Text(key, color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SetupScreen(bg: ImageBitmap?, onCreate: (String) -> Unit) {
    val S = LocalStrings.current
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var confirmStep by remember { mutableStateOf(false) }
    var mismatch by remember { mutableStateOf(false) }
    val current = if (confirmStep) second else first

    fun push(c: Char) {
        mismatch = false
        if (!confirmStep) {
            if (first.length >= 6) return
            first = first + c
            if (first.length == 6) { confirmStep = true; second = "" }
        } else {
            if (second.length >= 6) return
            second = second + c
            if (second.length == 6) {
                val a = first
                val b = second
                if (a == b) onCreate(b) else { mismatch = true; first = ""; second = ""; confirmStep = false }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        PinBackdrop(bg)
        Column(Modifier.fillMaxSize()) {
            Header(S["setup_title"], S["setup_sub"])
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(26.dp))
                StepPill(if (confirmStep) S["setup_step_confirm"] else S["setup_step_new"])
                Spacer(Modifier.height(20.dp))
                PinDots(current.length, mismatch)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.height(22.dp), contentAlignment = Alignment.Center) {
                    if (mismatch) Text(S["setup_mismatch"], color = Danger, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(8.dp))
                PinPad(
                    enabled = true,
                    onDigit = { push(it) },
                    onClear = { if (confirmStep) second = "" else first = "" },
                    onBackspace = {
                        if (confirmStep) { if (second.isEmpty()) confirmStep = false else second = second.dropLast(1) }
                        else first = first.dropLast(1)
                    }
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    S["setup_note"], color = Color(0xFF44566A), fontSize = 10.sp, lineHeight = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.48f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
fun LockScreen(
    bg: ImageBitmap?,
    canSystemUnlock: Boolean,
    store: LockStore,
    onSubmitPin: (String) -> Boolean,
    onSystemUnlock: () -> Unit,
    onForgotWipe: () -> Unit
) {
    val S = LocalStrings.current
    val startState = remember {
        val now = System.currentTimeMillis()
        val f = store.failed()
        val u = store.lockUntil()
        if (f >= 5 && u <= now) { store.reset(); 0 to 0L } else f to u
    }
    var digits by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(startState.first) }
    var lockUntil by remember { mutableStateOf(startState.second) }
    var tick by remember { mutableStateOf(System.currentTimeMillis()) }
    var showWipe by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            val n = System.currentTimeMillis()
            tick = n
            if (failed >= 5 && lockUntil > 0 && n >= lockUntil) {
                store.reset()
                failed = 0
                lockUntil = 0L
            }
        }
    }

    val nowMs = maxOf(tick, System.currentTimeMillis())
    val lockedMs = (lockUntil - nowMs).coerceAtLeast(0L)
    val remainSec = ((lockedMs + 999) / 1000).toInt()
    val blocked = remainSec > 0
    val error = when {
        blocked -> S.fill("lock_locked", "s" to remainSec.toString())
        failed > 0 -> S.fill("lock_wrong", "n" to (5 - failed).coerceAtLeast(0).toString())
        else -> ""
    }

    fun push(c: Char) {
        if (System.currentTimeMillis() < lockUntil) return
        if (digits.length >= 6) return
        val next = digits + c
        digits = next
        if (next.length == 6) {
            if (onSubmitPin(next)) {
                store.reset()
                digits = ""
            } else {
                val now = System.currentTimeMillis()
                val f = store.markFail(now)
                failed = f
                lockUntil = store.lockUntil()
                digits = ""
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        PinBackdrop(bg)
        Column(Modifier.fillMaxSize()) {
            Header(S["lock_title"], S["lock_sub"])
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(28.dp))
                PinDots(digits.length, error.isNotEmpty())
                Spacer(Modifier.height(8.dp))
                Box(Modifier.height(24.dp), contentAlignment = Alignment.Center) {
                    if (error.isNotEmpty()) {
                        Text(error, color = Danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(RoundedCornerShape(11.dp)).background(Color.White.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                PinPad(
                    enabled = !blocked,
                    onDigit = { push(it) },
                    onClear = { digits = "" },
                    onBackspace = { digits = digits.dropLast(1) }
                )
                if (canSystemUnlock) {
                    Spacer(Modifier.height(16.dp))
                    GlassAction(S["lock_use_system"], !blocked, onSystemUnlock, Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { showWipe = true }, enabled = !blocked) {
                    Text(S["lock_forgot"], color = Danger, fontSize = 12.sp)
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
    if (showWipe) {
        AlertDialog(
            onDismissRequest = { showWipe = false },
            title = { Text(S["wipe_confirm_title"], fontSize = 17.sp, fontWeight = FontWeight.Bold) },
            text = { Text(S["wipe_confirm_text"], fontSize = 12.sp, lineHeight = 18.sp) },
            confirmButton = {
                TextButton(onClick = { showWipe = false; onForgotWipe() }) {
                    Text(S["wipe_confirm_btn"], color = Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { showWipe = false }) { Text(S["cancel"], color = Muted) } }
        )
    }
}
