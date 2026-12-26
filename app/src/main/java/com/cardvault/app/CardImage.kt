package com.cardvault.app

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Handler
import android.os.Looper
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

fun saveBitmap(dir: File, sub: String, name: String, bitmap: Bitmap): String {
    val folder = File(dir, sub)
    if (!folder.exists()) folder.mkdirs()
    val f = File(folder, "$name.jpg")
    f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    return f.absolutePath
}

fun saveRawPhoto(dir: File, side: String, bitmap: Bitmap): String {
    val folder = File(dir, "raw")
    if (!folder.exists()) folder.mkdirs()
    val f = File(folder, "tmp_${side}_${System.currentTimeMillis()}.jpg")
    return try {
        f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 96, it) }
        f.absolutePath
    } catch (_: Exception) {
        ""
    }
}

fun promoteRawPhoto(dir: File, tmpPath: String, id: String, side: String): String {
    if (tmpPath.isBlank()) return ""
    val src = File(tmpPath)
    if (!src.exists()) return ""
    val folder = File(dir, "raw")
    if (!folder.exists()) folder.mkdirs()
    val dst = File(folder, "${id}_${side}.jpg")
    return try {
        if (src.renameTo(dst)) dst.absolutePath
        else {
            src.copyTo(dst, overwrite = true)
            src.delete()
            dst.absolutePath
        }
    } catch (_: Exception) {
        ""
    }
}

fun deleteQuietly(path: String) {
    if (path.isBlank()) return
    try { File(path).delete() } catch (_: Exception) { }
}

fun loadBitmap(path: String): Bitmap? =
    if (path.isBlank() || !File(path).exists()) null else BitmapFactory.decodeFile(path)

data class OcrResult(
    val number: String = "",
    val expiry: String = "",
    val cvv: String = "",
    val rawText: String = "",
    val debug: String = ""
)

private val OCR_EXECUTOR = Executors.newSingleThreadExecutor()
private val MAIN_HANDLER = Handler(Looper.getMainLooper())


private const val NW = 24
private const val NH = 36

class OcrTemplates(val chars: CharArray, val bits: Array<FloatArray>)

fun loadOcrTemplates(assets: AssetManager): OcrTemplates? {
    return try {
        val raw = assets.open("digits.bin").use { it.readBytes() }
        if (raw.size < 6 || raw[0] != 'C'.code.toByte() || raw[1] != 'V'.code.toByte() ||
            raw[2] != 'T'.code.toByte() || raw[3] != '1'.code.toByte()) {
            null
        } else {
            val count = (raw[4].toInt() and 0xFF) or ((raw[5].toInt() and 0xFF) shl 8)
            val stride = 1 + NW * NH
            if (count <= 0 || raw.size < 6 + count * stride) {
                null
            } else {
                val chars = CharArray(count)
                val bits = Array(count) { FloatArray(NW * NH) }
                var p = 6
                for (i in 0 until count) {
                    chars[i] = (raw[p].toInt() and 0xFF).toChar(); p++
                    for (k in 0 until NW * NH) {
                        bits[i][k] = (raw[p].toInt() and 0xFF) / 255f; p++
                    }
                }
                OcrTemplates(chars, bits)
            }
        }
    } catch (_: Exception) {
        null
    }
}


private class Comp(val x: Int, val y: Int, val w: Int, val h: Int, val area: Int) {
    val cx: Int get() = x + w / 2
    val cy: Double get() = y + h / 2.0
}

private class Line(var y0: Int, var y1: Int, val items: MutableList<Comp>)

private class Candidate(
    val num: String,
    val len: Int,
    val conf: Double,
    val margin: Double,
    val score: Double,
    val src: String,
    val rot: Int = 0,
    val edge: Int = 0
)

private class Vote(val cand: Candidate, val count: Int, val confSum: Double) {
    val bonus: Int get() = LEN_BONUS[cand.len] ?: 0
    val total: Double get() = confSum * 10 + count * 3 + bonus
}

private class Window(val num: String, val len: Int, val conf: Double, val margin: Double, val score: Double)


private class Gray(val w: Int, val h: Int, val data: ByteArray)

private fun toGray(bmp: Bitmap): Gray {
    val w = bmp.width; val h = bmp.height
    val px = IntArray(w * h)
    bmp.getPixels(px, 0, w, 0, 0, w, h)
    val g = ByteArray(w * h)
    for (i in px.indices) {
        val c = px[i]
        val r = (c shr 16) and 0xFF
        val gg = (c shr 8) and 0xFF
        val b = c and 0xFF
        g[i] = (((r * 77 + gg * 150 + b * 29) shr 8).toByte())
    }
    return Gray(w, h, g)
}

private fun sauvolaMask(g: Gray, win: Int, k: Double): BooleanArray {
    val w = g.w; val h = g.h
    val out = BooleanArray(w * h)
    val half = max(1, win / 2)
    val colSum = LongArray(w)
    val colSq = LongArray(w)
    var top = 0
    for (y in 0 until h) {
        val row = y * w
        for (x in 0 until w) {
            val v = g.data[row + x].toInt() and 0xFF
            colSum[x] = colSum[x] + v.toLong()
            colSq[x] = colSq[x] + v.toLong() * v.toLong()
        }
        val drop = y - 2 * half - 1
        if (drop >= 0) {
            val drow = drop * w
            for (x in 0 until w) {
                val v = g.data[drow + x].toInt() and 0xFF
                colSum[x] = colSum[x] - v.toLong()
                colSq[x] = colSq[x] - v.toLong() * v.toLong()
            }
        }
        if (y < half) continue
        val rows = min(h - (y - half), y + half + 1)
        if (rows <= 0) continue
        var s = 0L; var sq = 0L; var cnt = 0L
        for (x in 0 until w) {
            s += colSum[x]; sq += colSq[x]; cnt += 1
            if (x >= 2 * half + 1) {
                val ox = x - 2 * half - 1
                s -= colSum[ox]; sq -= colSq[ox]; cnt -= 1
            }
            val n = cnt.toDouble()
            if (n <= 0) continue
            val mean = s / n
            var variance = sq / n - mean * mean
            if (variance < 0) variance = 0.0
            val sd = sqrt(variance)
            val t = mean * (1.0 + k * (sd / 128.0 - 1.0))
            out[row + x] = (g.data[row + x].toInt() and 0xFF) > t
        }
        top = y
    }
    return out
}

private fun otsuMask(g: Gray): BooleanArray {
    val hist = IntArray(256)
    for (v in g.data) hist[v.toInt() and 0xFF]++
    val total = g.data.size.toDouble()
    var sum = 0.0
    for (i in 0..255) sum += i * hist[i]
    var wB = 0.0; var sumB = 0.0; var best = -1.0; var bestT = 128
    for (t in 0..255) {
        wB += hist[t]
        if (wB == 0.0) continue
        val wF = total - wB
        if (wF == 0.0) break
        sumB += t * hist[t]
        val mB = sumB / wB
        val mF = (sum - sumB) / wF
        val v = wB * wF * (mB - mF) * (mB - mF)
        if (v > best) { best = v; bestT = t }
    }
    val out = BooleanArray(g.w * g.h)
    for (i in g.data.indices) out[i] = (g.data[i].toInt() and 0xFF) > bestT
    return out
}


private fun components(mask: BooleanArray, w: Int, h: Int, minH: Double, maxH: Double,
                        minW: Double, maxW: Double): List<Comp> {
    val label = IntArray(w * h)
    val queue = IntArray(w * h)
    val out = ArrayList<Comp>()
    var nextLabel = 1
    for (start in mask.indices) {
        if (!mask[start] || label[start] != 0) continue
        var qh = 0; var qt = 0
        queue[qt++] = start
        label[start] = nextLabel
        var minX = w; var maxX = -1; var minY = h; var maxY = -1; var area = 0
        while (qh < qt) {
            val p = queue[qh++]
            val py = p / w; val px = p % w
            area++
            if (px < minX) minX = px
            if (px > maxX) maxX = px
            if (py < minY) minY = py
            if (py > maxY) maxY = py
            for (dy in -1..1) {
                val ny = py + dy
                if (ny < 0 || ny >= h) continue
                for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = px + dx
                    if (nx < 0 || nx >= w) continue
                    val np = ny * w + nx
                    if (mask[np] && label[np] == 0) { label[np] = nextLabel; queue[qt++] = np }
                }
            }
        }
        nextLabel++
        val cw = maxX - minX + 1
        val ch = maxY - minY + 1
        if (ch < h * minH || ch > h * maxH) continue
        if (cw < w * minW || cw > w * maxW) continue
        if (area < cw * ch * 0.08) continue
        if (cw > ch * 1.9) continue
        out.add(Comp(minX, minY, cw, ch, area))
    }
    return out
}

private fun groupLines(comps: List<Comp>): List<Line> {
    if (comps.isEmpty()) return emptyList()
    val sorted = comps.sortedBy { it.cy }
    val lines = ArrayList<Line>()
    for (c in sorted) {
        var placed = false
        for (ln in lines) {
            val inter = min(ln.y1, c.y + c.h) - max(ln.y0, c.y)
            if (inter > 0.45 * min(ln.y1 - ln.y0, c.h)) {
                ln.y0 = min(ln.y0, c.y); ln.y1 = max(ln.y1, c.y + c.h)
                ln.items.add(c); placed = true; break
            }
        }
        if (!placed) {
            val ln = Line(c.y, c.y + c.h, ArrayList())
            ln.items.add(c)
            lines.add(ln)
        }
    }
    for (ln in lines) ln.items.sortBy { it.x }
    return lines
}


private fun normBits(mask: BooleanArray, w: Int, x0: Int, y0: Int, x1: Int, y1: Int): FloatArray {
    val out = FloatArray(NW * NH)
    var minX = x1; var maxX = x0 - 1; var minY = y1; var maxY = y0 - 1
    for (y in y0 until y1) {
        val row = y * w
        for (x in x0 until x1) {
            if (mask[row + x]) {
                if (x < minX) minX = x
                if (x > maxX) maxX = x
                if (y < minY) minY = y
                if (y > maxY) maxY = y
            }
        }
    }
    if (maxX < minX) return out
    val cw = maxX - minX + 1
    val ch = maxY - minY + 1
    val sc = min((NW - 4).toFloat() / cw, (NH - 4).toFloat() / ch)
    val nw = max(1, (cw * sc + 0.5f).toInt())
    val nh = max(1, (ch * sc + 0.5f).toInt())
    val ox = (NW - nw) / 2
    val oy = (NH - nh) / 2
    for (y in 0 until nh) {
        val sy = minY + min(ch - 1, (y * ch.toFloat() / nh).toInt())
        val srow = sy * w
        for (x in 0 until nw) {
            val sx = minX + min(cw - 1, (x * cw.toFloat() / nw).toInt())
            if (mask[srow + sx]) out[(oy + y) * NW + ox + x] = 1f
        }
    }
    return out
}

private fun classifyBits(bits: FloatArray, tpl: OcrTemplates): Triple<Char, Double, Double> {
    var best = -1.0; var second = -1.0; var bestCh = '?'
    var aa = 0.0
    for (v in bits) aa += v * v
    for (i in tpl.bits.indices) {
        val t = tpl.bits[i]
        var dot = 0.0; var bb = 0.0
        for (k in bits.indices) { dot += bits[k] * t[k]; bb += t[k] * t[k] }
        val v = dot / (sqrt(aa * bb) + 1e-6)
        if (v > best) { second = best; best = v; bestCh = tpl.chars[i] }
        else if (v > second) second = v
    }
    return Triple(bestCh, best, best - second)
}

private fun runsOf(mask: BooleanArray, w: Int, y: Int, bh: Int, from: Int, to: Int): List<IntArray> {
    val out = ArrayList<IntArray>()
    var start = -1
    var last = -1
    for (x in from until to) {
        var ink = false
        for (yy in y until y + bh) {
            if (mask[yy * w + x]) { ink = true; break }
        }
        if (ink) {
            if (start < 0) start = x
            last = x
        } else if (start >= 0) {
            out.add(intArrayOf(start, last + 1)); start = -1
        }
    }
    if (start >= 0) out.add(intArrayOf(start, last + 1))
    return out
}

private fun mergeNarrow(segs: List<IntArray>): List<IntArray> {
    if (segs.size <= 1) return segs
    val out = ArrayList<IntArray>()
    for (s in segs) out.add(intArrayOf(s[0], s[1]))
    var guard = 0
    while (guard++ < 30) {
        val widths = out.map { it[1] - it[0] }.sorted()
        val med = widths[widths.size / 2]
        if (med <= 0) break
        var idx = -1
        for (i in out.indices) if (out[i][1] - out[i][0] < med * 0.42) { idx = i; break }
        if (idx < 0) break
        val dl = if (idx > 0) out[idx][0] - out[idx - 1][1] else Int.MAX_VALUE
        val dr = if (idx + 1 < out.size) out[idx + 1][0] - out[idx][1] else Int.MAX_VALUE
        if (idx > 0 && dl <= dr) { out[idx - 1][1] = out[idx][1]; out.removeAt(idx) }
        else if (idx + 1 < out.size) { out[idx][1] = out[idx + 1][1]; out.removeAt(idx + 1) }
        else break
    }
    return out
}

// ---------------- Luhn ----------------

private fun luhnOk(d: String): Boolean {
    if (d.length !in 12..19) return false
    var sum = 0
    for (i in d.indices.reversed()) {
        var n = d[i] - '0'
        if ((d.length - 1 - i) % 2 == 1) { n *= 2; if (n > 9) n -= 9 }
        sum += n
    }
    return sum % 10 == 0
}

private fun plausiblePan(s: String): Boolean {
    if (s.isEmpty()) return false
    if (s.any { !it.isDigit() }) return false
    val d0 = s[0]
    return when (s.length) {
        19 -> d0 == '4' || d0 == '6'
        16 -> d0 in '2'..'6'
        15 -> d0 == '2' || d0 == '3'
        14 -> d0 == '2' || d0 == '3'
        13 -> d0 == '4'
        else -> false
    }
}

private fun strongEnough(top: Vote): Boolean {
    if (top.cand.conf < 0.84) return false
    return top.count >= 2 || top.cand.conf >= 0.86
}

private val LEN_ORDER = intArrayOf(19, 16, 18, 15, 17, 13, 14)

private fun pickWindow(raw: String, confs: DoubleArray, margins: DoubleArray): Window? {
    var best: Window? = null
    for (len in LEN_ORDER) {
        if (raw.length < len) continue
        for (i in 0..raw.length - len) {
            val sub = raw.substring(i, i + len)
            if (sub.any { !it.isDigit() }) continue
            if (!luhnOk(sub)) continue
            var c = 0.0; var m = 0.0
            for (j in i until i + len) { c += confs[j]; m += margins[j] }
            c /= len; m /= len
            val score = c * 120 + m * 40 + len * 6
            if (best == null || score > best.score) best = Window(sub, len, c, m, score)
        }
    }
    return best
}


private class ScanResult(val cands: MutableList<Candidate>, val texts: MutableList<String>)

private fun scanOrientation(g: Gray, tpl: OcrTemplates): ScanResult {
    val w = g.w; val h = g.h
    val res = ScanResult(ArrayList(), ArrayList())
    val maskVariants = ArrayList<Pair<String, BooleanArray>>()
    maskVariants.add("sauvA" to sauvolaMask(g, max(9, (w * 0.022).toInt()), 0.12))
    maskVariants.add("sauvB" to sauvolaMask(g, max(9, (w * 0.032).toInt()), 0.22))
    maskVariants.add("otsu" to otsuMask(g))

    for ((mtag, base) in maskVariants) {
        for (inv in 0..1) {
            val mask = if (inv == 0) base else BooleanArray(w * h) { !base[it] }
            val comps = components(mask, w, h, 0.010, 0.20, 0.0025, 0.09)
            for (ln in groupLines(comps)) {
                val items = ln.items
                if (items.size !in 13..26) continue
                val hs = items.map { it.h }.sorted()
                val hmed = hs[hs.size / 2].toDouble()
                if (hmed < h * 0.010 || hmed > h * 0.20) continue
                val ys = items.map { it.y }.sorted(); val ye = items.map { it.y + it.h }.sorted()
                val ty = ys[ys.size / 2].toDouble()
                val by = ye[ye.size / 2].toDouble()
                val core = by - ty
                if (core < h * 0.008) continue
                val x0 = max(0, items[0].x - (hmed * 0.5).toInt())
                val x1 = min(w, items[items.size - 1].x + items[items.size - 1].w + (hmed * 0.5).toInt())

                evalCandidate(mask, w, items.map { intArrayOf(it.x, it.y, it.x + it.w, it.y + it.h) },
                    tpl, "comp/$mtag", res)
                for (hf in doubleArrayOf(0.90, 1.00, 1.15, 1.30)) {
                    val bh = (core * hf).toInt()
                    if (bh >= h) continue
                    val y = max(0, (ty - (bh - core) / 2).toInt())
                    if (y + bh > h) continue
                    val segs = runsOf(mask, w, y, bh, x0, x1)
                    if (segs.isEmpty()) continue
                    val minSeg = max(2, (hmed * 0.12).toInt())
                    val kept = segs.filter { it[1] - it[0] >= minSeg }
                    if (kept.isEmpty()) continue
                    val merged = mergeNarrow(kept)
                    evalCandidate(mask, w, merged.map { intArrayOf(it[0], y, it[1], y + bh) },
                        tpl, "proj/$mtag", res)
                }
            }
        }
    }
    return res
}

private fun evalCandidate(mask: BooleanArray, w: Int, boxes: List<IntArray>, tpl: OcrTemplates,
                          tag: String, res: ScanResult) {
    if (boxes.size !in 13..21) return
    val sb = StringBuilder()
    val confs = DoubleArray(boxes.size)
    val margins = DoubleArray(boxes.size)
    for (i in boxes.indices) {
        val b = boxes[i]
        val bits = normBits(mask, w, b[0], b[1], b[2], b[3])
        val r = classifyBits(bits, tpl)
        sb.append(r.first)
        confs[i] = r.second
        margins[i] = r.third
    }
    val raw = sb.toString()
    if (raw.any { !it.isDigit() }) return
    res.texts.add("$tag: $raw")
    val win = pickWindow(raw, confs, margins) ?: return
    if (!plausiblePan(win.num)) return
    res.cands.add(Candidate(win.num, win.len, win.conf, win.margin, win.score, tag))
}


private class ExpCvv(val expiry: String, val cvv: String, val expVotes: Int, val cvvVotes: Int)

private fun validExpiry(s: String): Boolean {
    if (s.length != 4) return false
    val mm = s.substring(0, 2).toIntOrNull() ?: return false
    val yy = s.substring(2, 4).toIntOrNull() ?: return false
    return mm in 1..12 && yy in 15..99
}

private fun pickTally(map: HashMap<String, DoubleArray>, banned: Set<String>?): String {
    var best = ""; var bc = -1.0; var bs = -1.0
    for ((k, v) in map) {
        if (k == "000") continue
        if (banned != null && banned.contains(k)) continue
        if (v[0] > bc || (v[0] == bc && v[1] > bs)) { best = k; bc = v[0]; bs = v[1] }
    }
    return best
}

private class Glyph(val ch: Char, val conf: Double, val x0: Int, val y0: Int, val x1: Int, val y1: Int)

private fun expandLineGlyphs(mask: BooleanArray, w: Int, items: List<Comp>, tpl: OcrTemplates): List<Glyph> {
    val out = ArrayList<Glyph>()
    for (c in items) {
        val k = if (c.h > 0) (c.w / (0.68 * c.h)).roundToInt().coerceIn(1, 3) else 1
        if (k == 1) {
            val r = classifyBits(normBits(mask, w, c.x, c.y, c.x + c.w, c.y + c.h), tpl)
            out.add(Glyph(r.first, r.second, c.x, c.y, c.x + c.w, c.y + c.h))
        } else {
            val cuts = IntArray(k + 1)
            cuts[k] = c.w
            for (t in 1 until k) {
                val cx = c.w * t.toDouble() / k
                val span = 0.30 * c.w / k
                val lo = max(1, min(c.w - 1, (cx - span).roundToInt()))
                val hi = max(lo + 1, min(c.w, (cx + span).roundToInt()))
                var best = lo
                var bestV = Int.MAX_VALUE
                for (xx in lo until hi) {
                    var v = 0
                    val gx = c.x + xx
                    for (yy in 0 until c.h) if (mask[(c.y + yy) * w + gx]) v++
                    if (v < bestV) { bestV = v; best = xx }
                }
                cuts[t] = best
            }
            for (t in 0 until k) {
                val xa = c.x + cuts[t]
                val xb = c.x + cuts[t + 1]
                var gy0 = -1
                var gy1 = -1
                for (yy in 0 until c.h) {
                    var ink = false
                    for (xx in xa until xb) {
                        if (mask[(c.y + yy) * w + xx]) { ink = true; break }
                    }
                    if (ink) {
                        if (gy0 < 0) gy0 = yy
                        gy1 = yy
                    }
                }
                if (gy0 < 0) continue
                val r = classifyBits(normBits(mask, w, xa, c.y + gy0, xb, c.y + gy1 + 1), tpl)
                out.add(Glyph(r.first, r.second, xa, c.y + gy0, xb, c.y + gy1 + 1))
            }
        }
    }
    return out
}

private fun expiryWindows(glyphs: List<Glyph>, th: Double, allowGap: Boolean): List<Pair<String, Double>> {
    val res = ArrayList<Pair<String, Double>>()
    val n = glyphs.size
    val el = ArrayList<Int>()
    for (i in 0 until n) if (glyphs[i].conf >= th && glyphs[i].ch.isDigit()) el.add(i)
    var j = 0
    while (j + 3 < el.size) {
        val a = el[j]; val b = el[j + 1]; val c = el[j + 2]; val d = el[j + 3]
        val hs = doubleArrayOf((glyphs[a].y1 - glyphs[a].y0).toDouble(),
            (glyphs[b].y1 - glyphs[b].y0).toDouble(),
            (glyphs[c].y1 - glyphs[c].y0).toDouble(),
            (glyphs[d].y1 - glyphs[d].y0).toDouble())
        hs.sort()
        val hmed = (hs[1] + hs[2]) / 2.0
        val span = glyphs[d].x1 - glyphs[a].x0
        if (span <= 6.0 * hmed) {
            val s = "" + glyphs[a].ch + glyphs[b].ch + glyphs[c].ch + glyphs[d].ch
            if (validExpiry(s)) {
                res.add(Pair(s, (glyphs[a].conf + glyphs[b].conf + glyphs[c].conf + glyphs[d].conf) / 4.0))
            }
        }
        j++
    }
    if (allowGap) {
        var k = 0
        while (k + 4 < n) {
            var ok = true
            for (t in intArrayOf(0, 1, 3, 4)) {
                if (!(glyphs[k + t].ch.isDigit() && glyphs[k + t].conf >= th)) { ok = false; break }
            }
            if (ok) {
                val hs = doubleArrayOf((glyphs[k].y1 - glyphs[k].y0).toDouble(),
                    (glyphs[k + 1].y1 - glyphs[k + 1].y0).toDouble(),
                    (glyphs[k + 2].y1 - glyphs[k + 2].y0).toDouble(),
                    (glyphs[k + 3].y1 - glyphs[k + 3].y0).toDouble(),
                    (glyphs[k + 4].y1 - glyphs[k + 4].y0).toDouble())
                hs.sort()
                val span = glyphs[k + 4].x1 - glyphs[k].x0
                if (span <= 6.0 * hs[2]) {
                    val s = "" + glyphs[k].ch + glyphs[k + 1].ch + glyphs[k + 3].ch + glyphs[k + 4].ch
                    if (validExpiry(s)) {
                        val cf = (glyphs[k].conf + glyphs[k + 1].conf + glyphs[k + 3].conf + glyphs[k + 4].conf) / 4.0
                        res.add(Pair(s, cf))
                    }
                }
            }
            k++
        }
    }
    return res
}

private fun findExpiryAndCvv(g: Gray, tpl: OcrTemplates): ExpCvv {
    val w = g.w; val h = g.h
    val expTally = HashMap<String, DoubleArray>()
    val cvvStrong = HashMap<String, DoubleArray>()
    val cvvWeak = HashMap<String, DoubleArray>()

    val variants = arrayListOf(
        sauvolaMask(g, max(9, (w * 0.022).toInt()), 0.12),
        sauvolaMask(g, max(9, (w * 0.012).toInt()), 0.12),
        sauvolaMask(g, max(9, (w * 0.035).toInt()), 0.12),
        sauvolaMask(g, max(9, (w * 0.022).toInt()), 0.25),
        otsuMask(g)
    )

    for (base in variants) {
        for (inv in 0..1) {
            val mask = if (inv == 0) base else BooleanArray(w * h) { !base[it] }
            val comps = components(mask, w, h, 0.008, 0.12, 0.002, 0.06)
            for (ln in groupLines(comps)) {
                val items = ln.items
                val n = items.size
                if (n < 3 || n > 14) continue
                val gl = expandLineGlyphs(mask, w, items, tpl)
                if (gl.size < 3 || gl.size > 16) continue

                for (p in expiryWindows(gl, 0.82, false)) {
                    val arr = expTally[p.first]
                    if (arr == null) expTally[p.first] = doubleArrayOf(1.0, p.second)
                    else { arr[0] += 1.0; arr[1] += p.second }
                }
                if (gl.size <= 6) {
                    for (p in expiryWindows(gl, 0.74, false)) {
                        val arr = expTally[p.first]
                        if (arr == null) expTally[p.first] = doubleArrayOf(1.0, p.second)
                        else { arr[0] += 1.0; arr[1] += p.second }
                    }
                }
                for (p in expiryWindows(gl, 0.82, true)) {
                    val arr = expTally[p.first]
                    if (arr == null) expTally[p.first] = doubleArrayOf(1.0, p.second)
                    else { arr[0] += 1.0; arr[1] += p.second }
                }

                val m = gl.size
                if (m == 3 && gl.all { it.conf >= 0.85 && it.ch.isDigit() }) {
                    val s = "" + gl[0].ch + gl[1].ch + gl[2].ch
                    val cf = (gl[0].conf + gl[1].conf + gl[2].conf) / 3.0
                    val arr = cvvStrong[s]
                    if (arr == null) cvvStrong[s] = doubleArrayOf(1.0, cf)
                    else { arr[0] += 1.0; arr[1] += cf }
                } else if (m in 4..6) {
                    val el = ArrayList<Int>()
                    for (i in 0 until m) if (gl[i].conf >= 0.80 && gl[i].ch.isDigit()) el.add(i)
                    if (el.size == 3) {
                        val s = "" + gl[el[0]].ch + gl[el[1]].ch + gl[el[2]].ch
                        if (s != "000") {
                            val cf = (gl[el[0]].conf + gl[el[1]].conf + gl[el[2]].conf) / 3.0
                            val arr = cvvWeak[s]
                            if (arr == null) cvvWeak[s] = doubleArrayOf(1.0, cf)
                            else { arr[0] += 1.0; arr[1] += cf }
                        }
                    }
                }
            }
        }
    }

    val expRaw = pickTally(expTally, null)
    val expiry = if (expRaw.isNotEmpty()) expRaw.substring(0, 2) + "/" + expRaw.substring(2, 4) else ""
    val banned = HashSet<String>()
    if (expRaw.isNotEmpty()) {
        banned.add(expRaw)
        banned.add(expRaw.substring(0, 3))
        banned.add(expRaw.substring(1, 4))
    }
    var cvv = pickTally(cvvStrong, banned)
    if (cvv.isEmpty()) cvv = pickTally(cvvWeak, banned)
    val expVotes = expTally[expRaw]?.get(0)?.toInt() ?: 0
    val cvvVotes = (cvvStrong[cvv] ?: cvvWeak[cvv])?.get(0)?.toInt() ?: 0
    return ExpCvv(expiry, cvv, expVotes, cvvVotes)
}


private fun rotateBitmap(src: Bitmap, degrees: Int): Bitmap {
    if (degrees == 0) return src
    val m = Matrix().apply { postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
}

private fun scaleToLongEdge(bmp: Bitmap, longEdge: Int): Bitmap {
    val maxDim = max(bmp.width, bmp.height)
    if (maxDim <= longEdge) return bmp
    val s = longEdge.toFloat() / maxDim
    return Bitmap.createScaledBitmap(bmp, (bmp.width * s).toInt().coerceAtLeast(1),
        (bmp.height * s).toInt().coerceAtLeast(1), true)
}

private val LEN_BONUS = mapOf(19 to 14, 16 to 14, 15 to 3, 13 to 1, 14 to 1)

fun recognizeCardText(bitmap: Bitmap, side: String, assets: AssetManager,
                       onDone: (OcrResult) -> Unit) {
    OCR_EXECUTOR.execute {
        var result = OcrResult()
        try {
            val tpl = loadOcrTemplates(assets)
            if (tpl == null) {
                result = OcrResult(debug = "模板资源缺失")
                MAIN_HANDLER.post { onDone(result) }
                return@execute
            }
            val all = ArrayList<Candidate>()
            val texts = ArrayList<String>()
            val scaled = HashMap<Int, Bitmap>()

            for (edge in intArrayOf(1400, 1900)) {
                val small = scaleToLongEdge(bitmap, edge)
                scaled[edge] = small
                for (rot in intArrayOf(0, 90, 180, 270)) {
                    val rb = rotateBitmap(small, rot)
                    val g = toGray(rb)
                    val r = scanOrientation(g, tpl)
                    for (c in r.cands) all.add(Candidate(c.num, c.len, c.conf, c.margin, c.score, c.src, rot, edge))
                    texts.addAll(r.texts)
                    if (rb !== small) rb.recycle()
                    val v = votesOf(all)
                    if (v.isNotEmpty() && v[0].count >= 3 && v[0].total >= 60) break
                }
                val v = votesOf(all)
                if (v.isNotEmpty() && v[0].count >= 3 && v[0].total >= 60) break
            }

            if (all.isEmpty()) {
                result = OcrResult(rawText = texts.takeLast(4).joinToString(" | "),
                    debug = "未找到合法卡号（候选 0）")
                MAIN_HANDLER.post { onDone(result) }
                return@execute
            }

            val ranked = votesOf(all)
            val top = ranked[0]
            val chosen = top.cand
            val altTxt = ranked.take(4).joinToString(", ") { "${it.cand.num}(${it.count}票)" }
            val head = "票数=${top.count} 置信=${"%.3f".format(chosen.conf)} 位数=${chosen.len} " +
                "来源=${chosen.src} 边长=${chosen.edge} 方向=${chosen.rot} 候选=$altTxt"

            if (!strongEnough(top)) {
                result = OcrResult(
                    rawText = texts.takeLast(3).joinToString(" | "),
                    debug = "判定=不确定，已拒绝 $head"
                )
                MAIN_HANDLER.post { onDone(result) }
                return@execute
            }

            var expiry = ""
            var cvv = ""
            var expInfo = ""
            if (side == "back") {
                val srcBmp = scaled[chosen.edge]
                if (srcBmp != null) {
                    val rb = rotateBitmap(srcBmp, chosen.rot)
                    val g = toGray(rb)
                    val ec = findExpiryAndCvv(g, tpl)
                    expiry = ec.expiry
                    cvv = ec.cvv
                    expInfo = " 有效=${ec.expiry.ifEmpty { "-" }}(${ec.expVotes}票) " +
                        "CVV=${cvv.ifEmpty { "-" }}(${ec.cvvVotes}票)"
                    if (rb !== srcBmp) rb.recycle()
                }
            }
            result = OcrResult(
                number = chosen.num,
                expiry = expiry,
                cvv = cvv,
                rawText = texts.takeLast(3).joinToString(" | "),
                debug = head + expInfo + if (side == "front") " [正面仅定卡组织/卡种]" else ""
            )
        } catch (e: Exception) {
            result = OcrResult(debug = "识别异常：${e.message}")
        }
        MAIN_HANDLER.post { onDone(result) }
    }
}

private fun votesOf(cands: List<Candidate>): List<Vote> {
    val agg = LinkedHashMap<String, Vote>()
    for (c in cands) {
        val e = agg[c.num]
        if (e == null) agg[c.num] = Vote(c, 1, c.conf)
        else {
            val best = if (c.conf > e.cand.conf) c else e.cand
            agg[c.num] = Vote(best, e.count + 1, e.confSum + c.conf)
        }
    }
    return agg.values.sortedByDescending { it.total }
}
