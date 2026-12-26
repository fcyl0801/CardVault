package com.cardvault.app

import android.graphics.Bitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class BankArt(
    val key: String,
    val short: String,
    val name: String,
    val color: Long,
    val sample: Int,
    val bins: List<String>
)

/** 离线银行主题表：仅用于照片主色候选与 BIN 归属，卡面按实卡模板另行匹配 */
val BANK_ART: List<BankArt> = listOf(
    BankArt("cmb", "招行", "招商银行", 0xFF1E2E7C, 0x1E2E7C, listOf("622588", "621483", "625996", "622575", "621485", "621286")),
    BankArt("icbc", "工行", "中国工商银行", 0xFFC62828, 0xC62828, listOf("622202", "622203", "621226", "955880", "621558", "622208", "955888", "621281")),
    BankArt("ccb", "建行", "中国建设银行", 0xFF1257A6, 0x1257A6, listOf("621700", "622700", "436742", "621467", "621081", "621284", "621466")),
    BankArt("abc", "农行", "中国农业银行", 0xFF1C7A45, 0x1C7A45, listOf("622848", "622849", "955998", "621336", "622845", "622846", "622841", "621671")),
    BankArt("boc", "中行", "中国银行", 0xFFC41230, 0xC41230, listOf("621661", "622760", "456351", "621785", "621666", "621668", "621667", "621786")),
    BankArt("bocom", "交行", "交通银行", 0xFFB5121B, 0xB5121B, listOf("622260", "601328", "521899", "622658", "622262", "601428", "621335")),
    BankArt("psbc", "邮储", "中国邮政储蓄银行", 0xFF007A3D, 0x007A3D, listOf("621799", "622188", "955100", "621797", "621098", "621095")),
    BankArt("spdb", "浦发", "浦发银行", 0xFF00529B, 0x00529B, listOf("622521", "622522", "984301", "622516", "621351", "621792")),
    BankArt("citic", "中信", "中信银行", 0xFF005BAC, 0x005BAC, listOf("622690", "622691", "620000", "811031", "622692", "621771")),
    BankArt("cmbc", "民生", "中国民生银行", 0xFF0B7A8C, 0x0B7A8C, listOf("622622", "622619", "421865", "622600", "622623", "621691")),
    BankArt("ceb", "光大", "中国光大银行", 0xFF5B2C82, 0x5B2C82, listOf("622666", "622668", "481699", "625976", "621489", "621492")),
    BankArt("pingan", "平安", "平安银行", 0xFFF36F21, 0xF36F21, listOf("621626", "622538", "623058", "622598")),
    BankArt("cib", "兴业", "兴业银行", 0xFF005BAC, 0x005BAC, listOf("622909", "622910", "486361", "622908", "621083")),
    BankArt("cgb", "广发", "广发银行", 0xFF176DC0, 0x176DC0, listOf("622568", "622569", "406366", "622555", "621462")),
    BankArt("hxb", "华夏", "华夏银行", 0xFFC8102E, 0xC8102E, listOf("622630", "622631", "622632", "621222", "528931", "622633")),
    BankArt("mc", "万事达", "Mastercard", 0xFF2C3440, 0x2C3440, listOf("555555", "510510")),
    BankArt("bj", "北京", "北京银行", 0xFFB01F24, 0xB01F24, emptyList()),
    BankArt("sh", "上海", "上海银行", 0xFF0066B3, 0x0066B3, emptyList()),
    BankArt("js", "江苏", "江苏银行", 0xFF0067B1, 0x0067B1, emptyList()),
    BankArt("nb", "宁波", "宁波银行", 0xFFC8102E, 0xC8102E, emptyList()),
    BankArt("nj", "南京", "南京银行", 0xFF0083C2, 0x0083C2, emptyList()),
    BankArt("hz", "杭州", "杭州银行", 0xFF005BAC, 0x005BAC, emptyList()),
    BankArt("zs", "浙商", "浙商银行", 0xFFB71C1C, 0xB71C1C, emptyList()),
    BankArt("bh", "渤海", "渤海银行", 0xFF0067A5, 0x0067A5, emptyList()),
    BankArt("hf", "恒丰", "恒丰银行", 0xFF0D47A1, 0x0D47A1, emptyList()),
    BankArt("cd", "成都", "成都银行", 0xFF0069B3, 0x0069B3, emptyList()),
    BankArt("cs", "长沙", "长沙银行", 0xFFC8102E, 0xC8102E, emptyList()),
    BankArt("hc", "徽商", "徽商银行", 0xFF005BAC, 0x005BAC, emptyList()),
    BankArt("sj", "盛京", "盛京银行", 0xFF005BAC, 0x005BAC, emptyList()),
    BankArt("tj", "天津", "天津银行", 0xFF0061A6, 0x0061A6, emptyList()),
    BankArt("cq", "重庆", "重庆银行", 0xFFCC0000, 0xCC0000, emptyList()),
    BankArt("qd", "青岛", "青岛银行", 0xFF0072BC, 0x0072BC, emptyList()),
    BankArt("sz", "苏州", "苏州银行", 0xFF0055A4, 0x0055A4, emptyList()),
    BankArt("zz", "郑州", "郑州银行", 0xFF005BAC, 0x005BAC, emptyList()),
    BankArt("shrcb", "沪农商", "上海农商银行", 0xFF007A3D, 0x007A3D, emptyList()),
    BankArt("bjrcb", "京农商", "北京农商银行", 0xFFC8102E, 0xC8102E, emptyList()),
    BankArt("gzrcb", "穗农商", "广州农商银行", 0xFF007A3D, 0x007A3D, emptyList()),
    BankArt("cqrcb", "渝农商", "重庆农商银行", 0xFF00843D, 0x00843D, emptyList()),
    BankArt("szrcb", "深农商", "深圳农商银行", 0xFFC8102E, 0xC8102E, emptyList()),
    BankArt("hsbc", "汇丰", "汇丰银行", 0xFFDB0011, 0xDB0011, emptyList()),
    BankArt("citi", "花旗", "花旗银行", 0xFF056DAE, 0x056DAE, emptyList()),
    BankArt("scb", "渣打", "渣打银行", 0xFF0066B3, 0x0066B3, emptyList()),
    BankArt("bea", "东亚", "东亚银行", 0xFFC8102E, 0xC8102E, emptyList()),
    BankArt("dbs", "星展", "星展银行", 0xFFEC1C24, 0xEC1C24, emptyList()),
    BankArt("hs", "恒生", "恒生银行", 0xFF00843D, 0x00843D, emptyList()),
    BankArt("chase", "摩根大通", "摩根大通", 0xFF117ACA, 0x117ACA, emptyList()),
    BankArt("boa", "美银", "美国银行", 0xFFE31837, 0xE31837, emptyList()),
    BankArt("wf", "富国", "富国银行", 0xFFD71E28, 0xD71E28, emptyList()),
    BankArt("ubs", "瑞银", "瑞银集团", 0xFF333333, 0x333333, emptyList()),
    BankArt("db", "德银", "德意志银行", 0xFF0018A8, 0x0018A8, emptyList()),
    BankArt("bnp", "法巴", "法国巴黎银行", 0xFF00915A, 0x00915A, emptyList()),
    BankArt("barclays", "巴克莱", "巴克莱银行", 0xFF00AEEF, 0x00AEEF, emptyList()),
    BankArt("santander", "桑坦德", "桑坦德银行", 0xFFEC0000, 0xEC0000, emptyList()),
    BankArt("mufg", "三菱日联", "三菱日联银行", 0xFFE60012, 0xE60012, emptyList()),
    BankArt("smbc", "三井住友", "三井住友银行", 0xFF00529B, 0x00529B, emptyList()),
    BankArt("mizuho", "瑞穗", "瑞穗银行", 0xFFC8102E, 0xC8102E, emptyList()),
    BankArt("uob", "大华", "大华银行", 0xFF0055A5, 0x0055A5, emptyList()),
    BankArt("ocbc", "华侨", "华侨银行", 0xFFD71E28, 0xD71E28, emptyList()),
    BankArt("rbc", "加皇", "加拿大皇家银行", 0xFF005DAA, 0x005DAA, emptyList()),
    BankArt("td", "道明", "多伦多道明银行", 0xFF008A00, 0x008A00, emptyList()),
    BankArt("anz", "澳新", "澳新银行", 0xFF00457C, 0x00457C, emptyList()),
    BankArt("westpac", "西太", "西太平洋银行", 0xFFDA1710, 0xDA1710, emptyList())
)

val COLOR_TAGS = listOf("橙", "红", "蓝", "绿", "炭黑", "紫")
val CARD_TYPES = listOf("借记卡", "信用卡")
val CARD_ORGS = listOf("银联", "万事达", "Visa", "JCB", "美国运通", "大来", "发现")

fun formatExpiryInput(raw: String): String {
    val d = raw.filter { it.isDigit() }.take(4)
    return if (d.length > 2) d.substring(0, 2) + "/" + d.substring(2) else d
}

val DIY_THEMES: List<Pair<String, Long>> = listOf(
    "深海蓝" to 0xFF1F4E79, "钛银灰" to 0xFF5D7082, "招行蓝" to 0xFF1E2E7C,
    "工行红" to 0xFFC62828, "建行蓝" to 0xFF1257A6, "农行绿" to 0xFF1C7A45,
    "光大紫" to 0xFF5B2C82, "平安橙" to 0xFFF36F21, "炭黑金" to 0xFF2C3440,
    "安全橙" to 0xFFFF8A2B, "墨绿" to 0xFF14543B, "午夜蓝" to 0xFF0E2A47
)
val DIY_PATTERNS = listOf("none", "waves", "diagonal", "grid", "dots")

data class Card(
    val id: String,
    val bankKey: String,
    val bank: String,
    val cardType: String,
    val org: String,
    val number: String,
    val expiry: String,
    val cvv: String,
    val colorTag: String,
    val note: String,
    val createdAt: String,
    val lastViewedAt: String = createdAt,
    val diyTheme: String = "深海蓝",
    val diyPattern: String = "waves",
    val diyImagePath: String = "",
    val photoFrontPath: String = "",
    val photoBackPath: String = "",
    val rawFrontPath: String = "",
    val rawBackPath: String = ""
) {
    val last4: String get() = number.takeLast(4)
    val diyColor: Long get() = DIY_THEMES.firstOrNull { it.first == diyTheme }?.second
        ?: when (colorTag) {
            "橙" -> 0xFFFF8A2B
            "红" -> 0xFFD94B3D
            "绿" -> 0xFF1E8E5A
            "炭黑" -> 0xFF3A4452
            "紫" -> 0xFF7B5BB5
            else -> 0xFF2E7DD1
        }
}

fun digitsOnly(s: String): String = s.filter { it.isDigit() }

fun luhnValid(s: String): Boolean {
    val d = digitsOnly(s)
    if (d.length < 12) return false
    var sum = 0
    for (i in d.indices.reversed()) {
        var n = d[i] - '0'
        if ((d.length - 1 - i) % 2 == 1) {
            n *= 2
            if (n > 9) n -= 9
        }
        sum += n
    }
    return sum % 10 == 0
}

fun matchBin(number: String): BankArt? {
    val d = digitsOnly(number)
    if (d.length < 6) return null
    for (prefix in (6..minOf(8, d.length)).reversed()) {
        val hit = BANK_ART.firstOrNull { a -> a.bins.contains(d.take(prefix)) }
        if (hit != null) return hit
    }
    return null
}

fun cardTypeFor(number: String, art: BankArt?): String {
    val first = digitsOnly(number).firstOrNull() ?: '6'
    return if (first == '4' || first == '5' || first == '2' || first == '3') "信用卡" else "借记卡"
}

fun orgFor(number: String): String {
    val d = digitsOnly(number)
    if (d.isEmpty()) return "银联"
    val p2 = if (d.length >= 2) d.substring(0, 2) else d
    val p2v = p2.toIntOrNull() ?: 0
    val p4 = if (d.length >= 4) d.substring(0, 4).toIntOrNull() ?: 0 else 0
    return when {
        d[0] == '4' -> "Visa"
        d[0] == '5' && p2v in 51..55 -> "万事达"
        d[0] == '2' && p4 in 2221..2720 -> "万事达"
        p2 == "35" -> "JCB"
        p2 == "34" || p2 == "37" -> "美国运通"
        p2 == "30" || p2 == "36" || p2 == "38" -> "大来"
        p2 == "65" || d.startsWith("6011") -> "发现"
        else -> "银联"
    }
}

fun colorDistance(a: Int, b: Int): Double {
    val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
    val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
    val db = (a and 0xFF) - (b and 0xFF)
    return kotlin.math.sqrt(dr * dr * 0.30 + dg * dg * 0.59 + db * db * 0.11)
}

/** 从照片提取主色：过滤低饱和/近灰背景，按 16 级量化桶统计主色 */
fun dominantColor(bitmap: Bitmap): Int? {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return null
    val step = maxOf(1, (maxOf(w, h) / 120))
    val buckets = HashMap<Int, Int>()
    for (y in 0 until h step step) {
        for (x in 0 until w step step) {
            val c = bitmap.getPixel(x, y)
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            if (max - min < 28 || max < 45 || min > 225) continue // 跳过灰白黑背景
            val key = ((r / 16) shl 8) or ((g / 16) shl 4) or (b / 16)
            buckets[key] = (buckets[key] ?: 0) + 1
        }
    }
    val best = buckets.maxByOrNull { it.value }?.key ?: return null
    val r = ((best shr 8) and 0xF) * 16 + 8
    val g = ((best shr 4) and 0xF) * 16 + 8
    val b = (best and 0xF) * 16 + 8
    return (r shl 16) or (g shl 8) or b
}

fun rankBanksByColor(bitmap: Bitmap, limit: Int = 3): List<Pair<BankArt, Int>> {
    val main = dominantColor(bitmap) ?: return emptyList()
    return BANK_ART
        .map { it to (100 - (colorDistance(main, it.sample) * 0.35)).toInt().coerceIn(1, 99) }
        .sortedByDescending { it.second }
        .take(limit)
}

private fun cardsFile(dir: File) = File(dir, "cards.json")

private fun parseCards(text: String): List<Card> {
    val arr = JSONArray(text)
    return (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        Card(
            id = o.optString("id"),
            bankKey = o.optString("bankKey", "navy"),
            bank = o.optString("bank", "未识别银行"),
            cardType = o.optString("cardType", "借记卡"),
            org = o.optString("org", "银联"),
            number = o.optString("number"),
            expiry = o.optString("expiry"),
            cvv = o.optString("cvv"),
            colorTag = o.optString("colorTag", "蓝"),
            note = o.optString("note"),
            createdAt = o.optString("createdAt"),
            lastViewedAt = o.optString("lastViewedAt", o.optString("createdAt")),
            diyTheme = o.optString("diyTheme", "深海蓝"),
            diyPattern = o.optString("diyPattern", "waves"),
            diyImagePath = o.optString("diyImagePath"),
            photoFrontPath = o.optString("photoFrontPath"),
            photoBackPath = o.optString("photoBackPath"),
            rawFrontPath = o.optString("rawFrontPath"),
            rawBackPath = o.optString("rawBackPath")
        )
    }.sortedByDescending { it.lastViewedAt }
}

private fun cardsToJson(cards: List<Card>): String {
    val arr = JSONArray()
    cards.forEach { c ->
        val o = JSONObject()
        o.put("id", c.id).put("bankKey", c.bankKey).put("bank", c.bank)
        o.put("cardType", c.cardType).put("org", c.org).put("number", c.number)
        o.put("expiry", c.expiry).put("cvv", c.cvv).put("colorTag", c.colorTag)
        o.put("note", c.note).put("createdAt", c.createdAt)
        o.put("lastViewedAt", c.lastViewedAt)
        o.put("diyTheme", c.diyTheme).put("diyPattern", c.diyPattern)
        o.put("diyImagePath", c.diyImagePath)
        o.put("photoFrontPath", c.photoFrontPath).put("photoBackPath", c.photoBackPath)
        o.put("rawFrontPath", c.rawFrontPath).put("rawBackPath", c.rawBackPath)
        arr.put(o)
    }
    return arr.toString()
}

fun loadCards(dir: File): List<Card> {
    val f = cardsFile(dir)
    if (!f.exists()) return emptyList()
    return try { parseCards(f.readText()) } catch (_: Exception) { emptyList() }
}

fun saveCards(dir: File, cards: List<Card>) {
    cardsFile(dir).writeText(cardsToJson(cards))
}

fun saveEncryptedCards(dir: File, dek: ByteArray, cards: List<Card>) {
    val plain = cardsToJson(cards).toByteArray(Charsets.UTF_8)
    val blob = VaultCrypto.encryptWithKey(dek, plain, VaultCrypto.CARDS_MAGIC)
    if (blob.isNotEmpty()) File(dir, "cards.enc").writeBytes(blob)
}

fun loadEncryptedCards(dir: File, dek: ByteArray): List<Card>? {
    val f = File(dir, "cards.enc")
    if (!f.exists()) return emptyList()
    val plain = VaultCrypto.decryptWithKey(dek, f.readBytes(), VaultCrypto.CARDS_MAGIC) ?: return null
    return try { parseCards(String(plain, Charsets.UTF_8)) } catch (_: Exception) { null }
}

fun clearAllData(dir: File) {
    cardsFile(dir).delete()
    File(dir, "cards.enc").delete()
    listOf("cards", "diy", "crop", "photos", "raw").forEach { sub ->
        File(dir, sub).listFiles()?.forEach { it.delete() }
    }
}

data class TopPreset(val key: String, val color: Long)

val TOP_COLORS: List<TopPreset> = listOf(
    TopPreset("black", 0xFF000000),
    TopPreset("navy", 0xFF0E2A47),
    TopPreset("gray", 0xFF1F2933),
    TopPreset("green", 0xFF14543B),
    TopPreset("purple", 0xFF3B2A5A),
    TopPreset("wine", 0xFF5A1F2B)
)

data class AppSettings(
    val lang: String = "zh",
    val topColor: Long = 0xFF000000,
    val bgImagePath: String = ""
)

private fun settingsFile(dir: File) = File(dir, "settings.json")

fun loadSettings(dir: File): AppSettings {
    val f = settingsFile(dir)
    if (!f.exists()) return AppSettings()
    return try {
        val o = JSONObject(f.readText())
        AppSettings(
            lang = o.optString("lang", "zh"),
            topColor = o.optLong("topColor", 0xFF000000L),
            bgImagePath = o.optString("bgImagePath", "")
        )
    } catch (_: Exception) {
        AppSettings()
    }
}

fun saveSettings(dir: File, s: AppSettings) {
    try {
        val o = JSONObject()
        o.put("lang", s.lang)
        o.put("topColor", s.topColor)
        o.put("bgImagePath", s.bgImagePath)
        settingsFile(dir).writeText(o.toString())
    } catch (_: Exception) { }
}

fun normalizeExpiry(s: String): String {
    val d = digitsOnly(s)
    return if (d.length == 4) d.take(2) + "/" + d.drop(2) else s.trim()
}

fun nowStamp(): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
