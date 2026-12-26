package com.cardvault.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val CardArtOrange = Color(0xFFFF8A2B)

fun darken(c: Color, factor: Float = 0.52f): Color = Color(
    (c.red * factor).coerceIn(0f, 1f),
    (c.green * factor).coerceIn(0f, 1f),
    (c.blue * factor).coerceIn(0f, 1f),
    1f
)

fun fmtCardNumber(number: String, masked: Boolean): String {
    val d = digitsOnly(number)
    if (d.isEmpty()) return "•••• •••• •••• ••••"
    return if (masked) "•••• •••• •••• " + d.takeLast(4).padStart(4, '•')
    else d.chunked(4).joinToString(" ")
}

private fun decorFor(key: String): String = when (key) {
    "cmb" -> "sun"; "icbc" -> "stripe"; "ccb" -> "arc"; "abc" -> "wave"
    "boc" -> "coin"; "bocom" -> "ribbon"; "psbc" -> "wave"; "spdb" -> "grid"
    "citic" -> "diagonal"; "cmbc" -> "arc"; "ceb" -> "ribbon"; "pingan" -> "slash"
    "cib" -> "grid"; "cgb" -> "stripe"; "hxb" -> "coin"; "mc" -> "circle"
    else -> "wave"
}

private fun orgBadge(org: String): String = when (org) {
    "万事达" -> "MC"
    "Visa" -> "VISA"
    "JCB" -> "JCB"
    "美国运通" -> "AMEX"
    "大来" -> "DINERS"
    "发现" -> "DISCOVER"
    else -> "银联"
}

private fun orgBadgeColor(org: String): Color = when (org) {
    "万事达" -> Color(0xFFEB001B)
    "Visa" -> Color(0xFF1A1F71)
    "发现" -> Color(0xFFF68121)
    else -> Color(0xFF197BBD)
}

@Composable
fun BankCardView(
    card: Card,
    modifier: Modifier = Modifier
) {
    val S = LocalStrings.current
    val shape = RoundedCornerShape(14.dp)
    val art = BANK_ART.firstOrNull { it.key == card.bankKey }
    val base = Color(art?.color ?: 0xFF1F4E79)
    val dark = darken(base)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f)
            .clip(shape)
            .background(Brush.linearGradient(listOf(base, dark)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val line = Color.White.copy(alpha = 0.16f)
            when (decorFor(card.bankKey)) {
                "sun" -> for (r in 1..6) {
                    drawCircle(line, radius = w * 0.055f * r, center = Offset(w * 0.78f, h * 0.72f),
                        style = Stroke(width = 1.6f))
                }
                "stripe" -> for (i in -2..8) {
                    val x = i * w / 7f
                    drawLine(line, Offset(x, 0f), Offset(x + h * 0.65f, h), strokeWidth = 3f)
                }
                "arc" -> for (i in 0..4) {
                    val p = Path().apply {
                        moveTo(w * 0.35f, h * (0.05f + i * 0.07f))
                        quadraticBezierTo(w * 0.95f, h * (0.22f + i * 0.10f), w * 0.70f, h * 1.05f)
                    }
                    drawPath(p, line, style = Stroke(width = 2f))
                }
                "wave" -> for (i in 0..4) {
                    val p = Path().apply {
                        moveTo(0f, h * (0.58f + i * 0.09f))
                        quadraticBezierTo(w * 0.32f, h * (0.42f + i * 0.09f), w * 0.62f, h * (0.62f + i * 0.09f))
                        quadraticBezierTo(w * 0.82f, h * (0.78f + i * 0.09f), w, h * (0.55f + i * 0.09f))
                    }
                    drawPath(p, line, style = Stroke(width = 2f))
                }
                "coin" -> for (r in 1..4) {
                    drawCircle(line, radius = w * 0.075f * r, center = Offset(w * 0.86f, h * 0.28f),
                        style = Stroke(width = 1.8f))
                }
                "ribbon" -> drawPath(Path().apply {
                    moveTo(w * 0.55f, 0f); lineTo(w * 0.78f, 0f)
                    lineTo(w * 0.42f, h); lineTo(w * 0.19f, h); close()
                }, Color.White.copy(alpha = 0.10f))
                "diagonal" -> for (i in -3..8) {
                    val x = i * w / 6f
                    drawLine(line, Offset(x, 0f), Offset(x + h * 0.8f, h), strokeWidth = 2f)
                }
                "grid" -> {
                    for (i in 1..6) drawLine(line, Offset(w * i / 7f, 0f), Offset(w * i / 7f, h), strokeWidth = 1f)
                    for (i in 1..3) drawLine(line, Offset(0f, h * i / 4f), Offset(w, h * i / 4f), strokeWidth = 1f)
                }
                "slash" -> drawPath(Path().apply {
                    moveTo(w * 0.62f, -h * 0.1f); lineTo(w * 1.05f, -h * 0.1f)
                    lineTo(w * 0.58f, h * 1.1f); lineTo(w * 0.15f, h * 1.1f); close()
                }, Color.White.copy(alpha = 0.10f))
                "circle" -> for (i in 1..3) {
                    drawCircle(line, radius = w * 0.09f * i, center = Offset(w * 0.82f, h * 0.68f),
                        style = Stroke(width = 2f))
                }
            }
        }
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(22.dp).clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(art?.short?.take(1) ?: "卡", color = base, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(7.dp))
                Column {
                    Text(card.bank, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${card.cardType} · ${card.org}", color = Color.White.copy(alpha = 0.80f), fontSize = 9.sp)
                }
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                Box(
                    modifier = Modifier.width(46.dp).height(18.dp).clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.94f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(orgBadge(card.org), color = orgBadgeColor(card.org), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.weight(1f))
                Text(S["bank_card_label"], color = Color.White.copy(alpha = 0.68f), fontSize = 9.sp)
            }
        }
    }
}

/** 主界面 DIY 卡面：渐变配色 + 4 种底纹 + 本地图片 */
@Composable
fun DiyCardView(
    card: Card,
    diyImage: ImageBitmap?,
    modifier: Modifier = Modifier
) {
    val S = LocalStrings.current
    val shape = RoundedCornerShape(12.dp)
    if (diyImage != null) {
        Box(
            modifier = modifier.fillMaxWidth().aspectRatio(1.586f).clip(shape)
                .background(Color(0xFF1B2468))
        ) {
            Image(diyImage, "DIY 卡面", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)))
                )
            )
            Column(Modifier.fillMaxSize().padding(12.dp)) {
                Spacer(Modifier.weight(1f))
                Text(card.bank, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(fmtCardNumber(card.number, true), color = Color.White, fontSize = 11.sp)
            }
        }
        return
    }
    val base = Color(card.diyColor)
    val dark = darken(base, 0.55f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f)
            .clip(shape)
            .background(Brush.linearGradient(listOf(base, dark)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            val line = Color.White.copy(alpha = 0.14f)
            when (card.diyPattern) {
                "waves" -> for (i in 0..4) {
                    val p = Path().apply {
                        moveTo(w * 0.25f, h * (0.1f + i * 0.2f))
                        quadraticBezierTo(w * 0.75f, h * (i * 0.2f - 0.15f), w * 1.05f, h * (0.15f + i * 0.2f))
                    }
                    drawPath(p, line, style = Stroke(width = 2f))
                }
                "diagonal" -> for (i in -3..8) {
                    val x = i * w / 6f
                    drawLine(line, Offset(x, 0f), Offset(x + h * 0.8f, h), strokeWidth = 2f)
                }
                "grid" -> {
                    for (i in 1..5) drawLine(line, Offset(w * i / 6f, 0f), Offset(w * i / 6f, h), strokeWidth = 1f)
                    for (i in 1..3) drawLine(line, Offset(0f, h * i / 4f), Offset(w, h * i / 4f), strokeWidth = 1f)
                }
                "dots" -> for (gy in 0..5) for (gx in 0..9) {
                    drawCircle(line, radius = 2f, center = Offset(w * (gx + 0.5f) / 10f, h * (gy + 0.5f) / 6f))
                }
            }
        }
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(card.bank, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.weight(1f))
                Text("DIY", color = CardArtOrange, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.weight(1f))
            Text(fmtCardNumber(card.number, true), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(S.theme(card.diyTheme) + " · " + S.pattern(card.diyPattern) + " · " + S.color(card.colorTag), color = Color.White.copy(alpha = 0.75f), fontSize = 9.sp)
        }
    }
}
