package com.cardvault.app

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class VaultAuth(
    val salt: ByteArray,
    val iterations: Int,
    val wrappedPin: ByteArray,
    val wrappedKeystore: ByteArray?
)

class BackupFile(
    val salt: ByteArray,
    val iterations: Int,
    val wrappedPin: ByteArray,
    val payload: ByteArray
)

class LockStore(context: Context) {
    private val prefs = context.getSharedPreferences("vault_lock", Context.MODE_PRIVATE)

    fun failed(): Int = prefs.getInt("failed", 0)

    fun lockUntil(): Long = prefs.getLong("lock_until", 0L)

    fun markFail(now: Long): Int {
        val f = failed() + 1
        val e = prefs.edit().putInt("failed", f)
        if (f >= 5) e.putLong("lock_until", now + 30000L)
        e.apply()
        return f
    }

    fun reset() {
        prefs.edit().putInt("failed", 0).putLong("lock_until", 0L).apply()
    }
}

object VaultCrypto {
    private const val AUTH_FILE = "auth.json"
    private const val CARDS_ENC = "cards.enc"
    private const val KEY_ALIAS = "cardvault_dek_v1"
    private const val ITERATIONS = 150000
    const val CARDS_MAGIC = "CVLT1"
    private val BACKUP_MAGIC = byteArrayOf('C'.code.toByte(), 'V'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte(), '1'.code.toByte())

    private fun b64(b: ByteArray): String = Base64.getEncoder().encodeToString(b)

    private fun randomBytes(n: Int): ByteArray = ByteArray(n).also { SecureRandom().nextBytes(it) }

    private fun deriveKey(pin: String, salt: ByteArray, iterations: Int): SecretKey {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, 256)
        val kf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(kf.generateSecret(spec).encoded, "AES")
    }

    private fun seal(key: SecretKey, plain: ByteArray): ByteArray? = try {
        val iv = randomBytes(12)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        iv + c.doFinal(plain)
    } catch (_: Exception) { null }

    private fun open(key: SecretKey, blob: ByteArray): ByteArray? = try {
        if (blob.size <= 12) null else {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, blob.copyOfRange(0, 12)))
            c.doFinal(blob.copyOfRange(12, blob.size))
        }
    } catch (_: Exception) { null }

    private fun ksWrap(dek: ByteArray): ByteArray? = try {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = (ks.getKey(KEY_ALIAS, null) as? SecretKey) ?: run {
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            gen.init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            gen.generateKey()
        }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key)
        c.iv + c.doFinal(dek)
    } catch (_: Exception) { null }

    private fun ksUnwrap(blob: ByteArray): ByteArray? = try {
        if (blob.size <= 12) null else {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val key = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (key == null) null else {
                val c = Cipher.getInstance("AES/GCM/NoPadding")
                c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, blob.copyOfRange(0, 12)))
                c.doFinal(blob.copyOfRange(12, blob.size))
            }
        }
    } catch (_: Exception) { null }

    private fun readAuth(dir: File): VaultAuth? {
        val f = File(dir, AUTH_FILE)
        if (!f.exists()) return null
        return try {
            val o = JSONObject(f.readText())
            val salt = Base64.getDecoder().decode(o.getString("salt"))
            val wrapped = Base64.getDecoder().decode(o.getString("wrappedPin"))
            val ks = o.optString("keystore", "")
            VaultAuth(
                salt = salt,
                iterations = o.optInt("iter", ITERATIONS),
                wrappedPin = wrapped,
                wrappedKeystore = if (ks.isBlank()) null else Base64.getDecoder().decode(ks)
            )
        } catch (_: Exception) { null }
    }

    private fun writeAuth(dir: File, a: VaultAuth): Boolean = try {
        val o = JSONObject()
        o.put("ver", 1)
        o.put("salt", b64(a.salt))
        o.put("iter", a.iterations)
        o.put("wrappedPin", b64(a.wrappedPin))
        if (a.wrappedKeystore != null) o.put("keystore", b64(a.wrappedKeystore))
        File(dir, AUTH_FILE).writeText(o.toString())
        true
    } catch (_: Exception) { false }

    fun hasAuth(dir: File): Boolean = File(dir, AUTH_FILE).exists()

    fun canKeystoreUnlock(dir: File): Boolean = readAuth(dir)?.wrappedKeystore != null

    fun createVault(dir: File, pin: String): ByteArray? {
        return try {
            val dek = randomBytes(32)
            val salt = randomBytes(16)
            val kek = deriveKey(pin, salt, ITERATIONS)
            val wrapped = seal(kek, dek) ?: return null
            if (!writeAuth(dir, VaultAuth(salt, ITERATIONS, wrapped, ksWrap(dek)))) return null
            dek
        } catch (_: Exception) { null }
    }

    fun unwrapWithPin(dir: File, pin: String): ByteArray? {
        val auth = readAuth(dir) ?: return null
        return try {
            val kek = deriveKey(pin, auth.salt, auth.iterations)
            val dek = open(kek, auth.wrappedPin) ?: return null
            if (dek.size == 32) dek else null
        } catch (_: Exception) { null }
    }

    fun unwrapWithKeystore(dir: File): ByteArray? {
        val auth = readAuth(dir) ?: return null
        val blob = auth.wrappedKeystore ?: return null
        val dek = ksUnwrap(blob) ?: return null
        return if (dek.size == 32) dek else null
    }

    fun changePin(dir: File, oldPin: String, newPin: String): Boolean {
        val dek = unwrapWithPin(dir, oldPin) ?: return false
        val old = readAuth(dir)
        return try {
            val salt = randomBytes(16)
            val kek = deriveKey(newPin, salt, ITERATIONS)
            val wrapped = seal(kek, dek) ?: return false
            val ks = ksWrap(dek) ?: old?.wrappedKeystore
            writeAuth(dir, VaultAuth(salt, ITERATIONS, wrapped, ks))
        } catch (_: Exception) { false }
    }

    fun encryptWithKey(keyBytes: ByteArray, plain: ByteArray, magic: String): ByteArray {
        val sealed = seal(SecretKeySpec(keyBytes, "AES"), plain) ?: return ByteArray(0)
        return magic.toByteArray(Charsets.US_ASCII) + sealed
    }

    fun decryptWithKey(keyBytes: ByteArray, blob: ByteArray, magic: String): ByteArray? {
        val m = magic.toByteArray(Charsets.US_ASCII)
        if (blob.size <= m.size + 12) return null
        if (!blob.copyOfRange(0, m.size).contentEquals(m)) return null
        return open(SecretKeySpec(keyBytes, "AES"), blob.copyOfRange(m.size, blob.size))
    }

    private fun buildZip(dir: File): ByteArray {
        val bos = java.io.ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            fun put(path: String, f: File) {
                if (!f.exists() || !f.isFile) return
                z.putNextEntry(ZipEntry(path))
                FileInputStream(f).use { it.copyTo(z) }
                z.closeEntry()
            }
            put(CARDS_ENC, File(dir, CARDS_ENC))
            listOf("raw", "photos", "diy").forEach { sub ->
                File(dir, sub).listFiles()?.forEach { f -> if (f.isFile) put("$sub/${f.name}", f) }
            }
        }
        return bos.toByteArray()
    }

    fun exportBackup(dir: File, dek: ByteArray, out: OutputStream): Boolean {
        return try {
            val auth = readAuth(dir) ?: return false
            if (!File(dir, CARDS_ENC).exists()) return false
            val zip = buildZip(dir)
            val payload = seal(SecretKeySpec(dek, "AES"), zip) ?: return false
            val salt = auth.salt.copyOf(16)
            val head = ByteBuffer.allocate(5 + 16 + 4 + 4 + auth.wrappedPin.size)
            head.put(BACKUP_MAGIC)
            head.put(salt)
            head.putInt(auth.iterations)
            head.putInt(auth.wrappedPin.size)
            head.put(auth.wrappedPin)
            out.write(head.array())
            out.write(payload)
            out.flush()
            true
        } catch (_: Exception) { false }
    }

    fun parseBackup(data: ByteArray): BackupFile? {
        if (data.size < 5 + 16 + 4 + 4 + 16) return null
        if (!data.copyOfRange(0, 5).contentEquals(BACKUP_MAGIC)) return null
        return try {
            val buf = ByteBuffer.wrap(data)
            buf.position(5)
            val salt = ByteArray(16)
            buf.get(salt)
            val iters = buf.getInt()
            val wlen = buf.getInt()
            if (iters <= 0 || iters > 5000000 || wlen <= 0 || wlen > data.size) return null
            if (buf.position() + wlen > data.size) return null
            val wrapped = ByteArray(wlen)
            buf.get(wrapped)
            val payload = ByteArray(buf.remaining())
            buf.get(payload)
            BackupFile(salt, iters, wrapped, payload)
        } catch (_: Exception) { null }
    }

    fun unlockBackup(file: BackupFile, pin: String): Pair<ByteArray, ByteArray>? {
        return try {
            val kek = deriveKey(pin, file.salt, file.iterations)
            val dek = open(kek, file.wrappedPin) ?: return null
            if (dek.size != 32) return null
            val zip = open(SecretKeySpec(dek, "AES"), file.payload) ?: return null
            dek to zip
        } catch (_: Exception) { null }
    }

    fun applyBackup(dir: File, header: BackupFile, dek: ByteArray, zipBytes: ByteArray): Boolean {
        val tmp = File(dir, "_import_tmp")
        return try {
            if (tmp.exists()) tmp.deleteRecursively()
            tmp.mkdirs()
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zin ->
                var e = zin.nextEntry
                while (e != null) {
                    val name = e.name
                    val allowed = name == CARDS_ENC || name.startsWith("raw/") || name.startsWith("photos/") || name.startsWith("diy/")
                    if (!e.isDirectory && allowed && !name.contains("..") && !name.startsWith("/")) {
                        val out = File(tmp, name)
                        out.parentFile?.mkdirs()
                        FileOutputStream(out).use { zin.copyTo(it) }
                    }
                    zin.closeEntry()
                    e = zin.nextEntry
                }
            }
            val newCards = File(tmp, CARDS_ENC)
            if (!newCards.exists() || newCards.length() <= 5) return false
            val magic = ByteArray(5)
            FileInputStream(newCards).use { it.read(magic) }
            if (String(magic, Charsets.US_ASCII) != CARDS_MAGIC) return false
            listOf("raw", "photos", "diy").forEach { sub -> File(dir, sub).deleteRecursively() }
            File(dir, "cards.json").delete()
            File(dir, CARDS_ENC).delete()
            tmp.listFiles()?.forEach { f ->
                val target = File(dir, f.name)
                if (target.exists()) target.deleteRecursively()
                if (!f.renameTo(target)) {
                    f.copyRecursively(target, overwrite = true)
                    f.deleteRecursively()
                }
            }
            tmp.deleteRecursively()
            writeAuth(dir, VaultAuth(header.salt.copyOf(16), header.iterations, header.wrappedPin, ksWrap(dek)))
        } catch (_: Exception) {
            try { tmp.deleteRecursively() } catch (_: Exception) { }
            false
        }
    }

    fun wipeVault(dir: File): Boolean = try {
        listOf("cards.json", CARDS_ENC, AUTH_FILE, "settings.json").forEach { File(dir, it).delete() }
        listOf("cards", "diy", "crop", "photos", "raw", "theme", "_import_tmp").forEach { File(dir, it).deleteRecursively() }
        true
    } catch (_: Exception) { false }

    fun isRooted(): Boolean {
        val suPaths = listOf(
            "/system/bin/su", "/system/xbin/su", "/sbin/su", "/system/su",
            "/system/bin/failsafe/su", "/data/local/su", "/data/local/bin/su",
            "/data/local/xbin/su", "/system/app/Superuser.apk"
        )
        if (suPaths.any { File(it).exists() }) return true
        if (Build.TAGS?.contains("test-keys") == true) return true
        return listOf("/sbin/.magisk", "/data/adb/magisk", "/data/adb/modules").any { File(it).exists() }
    }
}
