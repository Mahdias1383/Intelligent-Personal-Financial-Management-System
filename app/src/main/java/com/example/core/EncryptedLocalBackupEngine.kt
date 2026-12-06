package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Specific failure reasons for encrypted local backup export/import operations.
 */
enum class EncryptedBackupErrorReason {
    WEAK_PASSPHRASE,
    INVALID_FORMAT,
    WRONG_PASSPHRASE_OR_TAMPERED,
    SIZE_LIMIT_EXCEEDED,
    STORAGE_IO_ERROR,
    DATABASE_VALIDATION_ERROR
}

class EncryptedBackupException(
    val reason: EncryptedBackupErrorReason,
    val messageFa: String,
    cause: Throwable? = null
) : Exception(messageFa, cause)

enum class PassphraseStrengthLevel(
    val labelFa: String,
    val scoreRatio: Float
) {
    TOO_SHORT("کوتاه (حداقل ۶ کاراکتر)", 0.2f),
    FAIR("متوسط — افزودن عدد یا علامت توصیه می‌شود", 0.55f),
    STRONG("قوی و ایمن", 0.82f),
    VERY_STRONG("بسیار قوی (رمزنگاری سطح بانکی)", 1.0f)
}

/**
 * Non-sensitive header metadata extracted from an encrypted `.tzbak` archive before decryption.
 */
data class EncryptedBackupEnvelopeInfo(
    val formatVersion: Int,
    val pbkdf2Iterations: Int,
    val ciphertextBytes: Int
)

/**
 * Summary counts of all 8 Room database tables archived or restored in an atomic backup snapshot.
 */
data class BackupRestoreRecordCounts(
    val counterparties: Int = 0,
    val obligations: Int = 0,
    val installments: Int = 0,
    val subRecords: Int = 0,
    val events: Int = 0,
    val budgetCategories: Int = 0,
    val savingsGoals: Int = 0,
    val recurringBills: Int = 0
) {
    val totalRecords: Int
        get() = counterparties + obligations + installments + subRecords +
            events + budgetCategories + savingsGoals + recurringBills
}

/**
 * Represents a single encrypted `.tzbak` backup file located either in a user-selected
 * Storage Access Framework (SAF) folder or inside the app-private encrypted vault folder.
 */
data class LocalBackupFileEntry(
    val id: String,
    val fileName: String,
    val sizeBytes: Long,
    val lastModifiedEpochMs: Long,
    val isCustomSafFolder: Boolean,
    val documentUriString: String? = null,
    val privateFileName: String? = null
)

/**
 * Reactive UI state for the Encrypted Local Folder Backup & Restore studio.
 */
data class LocalEncryptedBackupUiState(
    val selectedFolderTreeUri: String? = null,
    val selectedFolderDisplayName: String = "پوشه امن آفلاین دستگاه (خزانه داخلی)",
    val isUsingCustomFolder: Boolean = false,
    val savedBackupFiles: List<LocalBackupFileEntry> = emptyList(),
    val lastBackupJalali: String = "",
    val lastBackupFileName: String = "",
    val isBusy: Boolean = false,
    val busyActionLabelFa: String = "",
    val lastSuccessMessageFa: String? = null,
    val lastErrorMessageFa: String? = null,
    val lastCounts: BackupRestoreRecordCounts? = null
)

/**
 * Pure-JVM authenticated encryption engine for offline Room database backups.
 *
 * Binary Envelope Layout (Big-Endian):
 * - Bytes  0..3  : Magic ASCII `"TZBK"`
 * - Byte   4     : Format version (`0x02`)
 * - Bytes  5..8  : PBKDF2-HMAC-SHA256 iteration count (`Int`)
 * - Bytes  9..24 : Cryptographically random 16-byte salt
 * - Bytes 25..36 : Cryptographically random 12-byte GCM IV
 * - Bytes 37..N  : AES-256-GCM ciphertext + 16-byte authentication tag
 *
 * The entire 37-byte header is bound as GCM Additional Authenticated Data (AAD),
 * guaranteeing tamper-evidence for both header metadata and encrypted payload.
 */
object EncryptedLocalBackupCrypto {

    private val MAGIC_BYTES = byteArrayOf('T'.code.toByte(), 'Z'.code.toByte(), 'B'.code.toByte(), 'K'.code.toByte())
    const val FORMAT_VERSION: Int = 2
    const val HEADER_SIZE_BYTES: Int = 4 + 1 + 4 + 16 + 12 // 37 bytes
    const val SALT_SIZE_BYTES: Int = 16
    const val IV_SIZE_BYTES: Int = 12
    const val GCM_TAG_BITS: Int = 128
    const val AES_KEY_BITS: Int = 256
    const val DEFAULT_PBKDF2_ITERATIONS: Int = 120_000
    const val MIN_PBKDF2_ITERATIONS: Int = 10_000
    const val MAX_PBKDF2_ITERATIONS: Int = 600_000
    const val MIN_PASSPHRASE_LENGTH: Int = 6
    const val MAX_BACKUP_FILE_BYTES: Int = 15 * 1024 * 1024 // 15 MB DoS safety cap
    const val BACKUP_FILE_EXTENSION: String = ".tzbak"

    private val secureRandom = SecureRandom()

    fun evaluatePassphraseStrength(passphrase: String): PassphraseStrengthLevel {
        if (passphrase.length < MIN_PASSPHRASE_LENGTH) return PassphraseStrengthLevel.TOO_SHORT
        var score = 0
        if (passphrase.length >= 8) score++
        if (passphrase.length >= 12) score++
        if (passphrase.any { it.isDigit() }) score++
        if (passphrase.any { it.isUpperCase() } && passphrase.any { it.isLowerCase() }) score++
        if (passphrase.any { !it.isLetterOrDigit() }) score++
        return when {
            score >= 4 -> PassphraseStrengthLevel.VERY_STRONG
            score >= 2 -> PassphraseStrengthLevel.STRONG
            else -> PassphraseStrengthLevel.FAIR
        }
    }

    fun encryptUtf8(
        plaintextUtf8: String,
        passphrase: CharArray,
        iterations: Int = DEFAULT_PBKDF2_ITERATIONS
    ): ByteArray {
        if (passphrase.size < MIN_PASSPHRASE_LENGTH) {
            throw EncryptedBackupException(
                EncryptedBackupErrorReason.WEAK_PASSPHRASE,
                "رمز عبور پشتیبان باید حداقل ۶ کاراکتر باشد."
            )
        }
        val safeIterations = iterations.coerceIn(MIN_PBKDF2_ITERATIONS, MAX_PBKDF2_ITERATIONS)
        val plaintextBytes = plaintextUtf8.toByteArray(Charsets.UTF_8)
        if (plaintextBytes.size > MAX_BACKUP_FILE_BYTES - HEADER_SIZE_BYTES - 32) {
            throw EncryptedBackupException(
                EncryptedBackupErrorReason.SIZE_LIMIT_EXCEEDED,
                "حجم پایگاه داده از سقف مجاز ۱۵ مگابایت بیشتر است."
            )
        }

        val salt = ByteArray(SALT_SIZE_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_SIZE_BYTES).also { secureRandom.nextBytes(it) }
        val header = buildHeaderBytes(safeIterations, salt, iv)

        var derivedKeyBytes: ByteArray? = null
        try {
            derivedKeyBytes = deriveAes256Key(passphrase, salt, safeIterations)
            val keySpec = SecretKeySpec(derivedKeyBytes, "AES")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(header)
            val ciphertext = cipher.doFinal(plaintextBytes)

            val output = ByteArray(header.size + ciphertext.size)
            System.arraycopy(header, 0, output, 0, header.size)
            System.arraycopy(ciphertext, 0, output, header.size, ciphertext.size)
            return output
        } finally {
            derivedKeyBytes?.fill(0)
        }
    }

    fun inspectEnvelope(encryptedBytes: ByteArray): EncryptedBackupEnvelopeInfo? {
        if (encryptedBytes.size <= HEADER_SIZE_BYTES + 16) return null
        for (i in MAGIC_BYTES.indices) {
            if (encryptedBytes[i] != MAGIC_BYTES[i]) return null
        }
        val version = encryptedBytes[4].toInt() and 0xFF
        if (version != FORMAT_VERSION) return null
        val iterations = ByteBuffer.wrap(encryptedBytes, 5, 4).int
        if (iterations !in MIN_PBKDF2_ITERATIONS..MAX_PBKDF2_ITERATIONS) return null
        return EncryptedBackupEnvelopeInfo(
            formatVersion = version,
            pbkdf2Iterations = iterations,
            ciphertextBytes = encryptedBytes.size - HEADER_SIZE_BYTES
        )
    }

    fun decryptUtf8(
        encryptedBytes: ByteArray,
        passphrase: CharArray
    ): String {
        if (passphrase.size < MIN_PASSPHRASE_LENGTH) {
            throw EncryptedBackupException(
                EncryptedBackupErrorReason.WEAK_PASSPHRASE,
                "لطفاً رمز عبور پشتیبان (حداقل ۶ کاراکتر) را وارد کنید."
            )
        }
        if (encryptedBytes.size > MAX_BACKUP_FILE_BYTES) {
            throw EncryptedBackupException(
                EncryptedBackupErrorReason.SIZE_LIMIT_EXCEEDED,
                "حجم فایل انتخاب‌شده از حد مجاز ۱۵ مگابایت بیشتر است."
            )
        }
        val info = inspectEnvelope(encryptedBytes)
            ?: throw EncryptedBackupException(
                EncryptedBackupErrorReason.INVALID_FORMAT,
                "ساختار فایل پشتیبان نامعتبر است؛ فقط فایل‌های رمزنگاری‌شده ترازینو (.tzbak) پشتیبانی می‌شوند."
            )

        val header = encryptedBytes.copyOfRange(0, HEADER_SIZE_BYTES)
        val salt = encryptedBytes.copyOfRange(9, 9 + SALT_SIZE_BYTES)
        val iv = encryptedBytes.copyOfRange(25, 25 + IV_SIZE_BYTES)
        val ciphertext = encryptedBytes.copyOfRange(HEADER_SIZE_BYTES, encryptedBytes.size)

        var derivedKeyBytes: ByteArray? = null
        try {
            derivedKeyBytes = deriveAes256Key(passphrase, salt, info.pbkdf2Iterations)
            val keySpec = SecretKeySpec(derivedKeyBytes, "AES")
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(header)
            val plainBytes = cipher.doFinal(ciphertext)
            return String(plainBytes, Charsets.UTF_8)
        } catch (e: AEADBadTagException) {
            throw EncryptedBackupException(
                EncryptedBackupErrorReason.WRONG_PASSPHRASE_OR_TAMPERED,
                "رمز عبور نادرست است یا فایل پشتیبان دستکاری/آسیب دیده است.",
                e
            )
        } catch (e: EncryptedBackupException) {
            throw e
        } catch (e: Exception) {
            throw EncryptedBackupException(
                EncryptedBackupErrorReason.WRONG_PASSPHRASE_OR_TAMPERED,
                "رمزگشایی فایل ناموفق بود؛ رمز عبور و سلامت فایل را بررسی کنید.",
                e
            )
        } finally {
            derivedKeyBytes?.fill(0)
        }
    }

    private fun buildHeaderBytes(iterations: Int, salt: ByteArray, iv: ByteArray): ByteArray {
        val buf = ByteBuffer.allocate(HEADER_SIZE_BYTES)
        buf.put(MAGIC_BYTES)
        buf.put(FORMAT_VERSION.toByte())
        buf.putInt(iterations)
        buf.put(salt)
        buf.put(iv)
        return buf.array()
    }

    private fun deriveAes256Key(passphrase: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(passphrase, salt, iterations, AES_KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

/**
 * Zero-permission Storage Access Framework (SAF) + App-Private Encrypted Vault storage handler.
 * Strictly avoids legacy broad storage permissions (READ/WRITE/MANAGE_EXTERNAL_STORAGE).
 */
class LocalEncryptedBackupStorageManager(context: Context) {

    private val appContext = context.applicationContext
    private val privateVaultDir: File = File(appContext.filesDir, "tarazino_encrypted_backups")

    fun buildTimestampedBackupFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "tarazino_vault_${stamp}${EncryptedLocalBackupCrypto.BACKUP_FILE_EXTENSION}"
    }

    fun resolveFolderDisplayName(treeUriString: String?): String {
        if (treeUriString.isNullOrBlank()) {
            return "پوشه امن آفلاین دستگاه (خزانه داخلی)"
        }
        return runCatching {
            val uri = Uri.parse(treeUriString)
            val docId = DocumentsContract.getTreeDocumentId(uri)
            val cleaned = docId.substringAfter(':', docId)
                .trim('/')
                .ifBlank { docId }
            "پوشه محلی: $cleaned"
        }.getOrDefault("پوشه محلی انتخاب‌شده")
    }

    fun persistTreePermissionIfPossible(treeUri: Uri) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            appContext.contentResolver.takePersistableUriPermission(treeUri, flags)
        }
    }

    fun writeEncryptedBackup(
        encryptedBytes: ByteArray,
        treeUriString: String?
    ): LocalBackupFileEntry {
        val fileName = buildTimestampedBackupFileName()
        val nowMs = System.currentTimeMillis()

        if (!treeUriString.isNullOrBlank()) {
            val treeUri = Uri.parse(treeUriString)
            val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
            val createdUri = DocumentsContract.createDocument(
                appContext.contentResolver,
                parentDocUri,
                "application/octet-stream",
                fileName
            ) ?: throw EncryptedBackupException(
                EncryptedBackupErrorReason.STORAGE_IO_ERROR,
                "دسترسی نوشتن در پوشه انتخاب‌شده ممکن نیست؛ لطفاً دوباره پوشه محلی را انتخاب کنید."
            )

            appContext.contentResolver.openOutputStream(createdUri, "wt")?.use { out ->
                out.write(encryptedBytes)
                out.flush()
            } ?: throw EncryptedBackupException(
                EncryptedBackupErrorReason.STORAGE_IO_ERROR,
                "باز کردن فایل پشتیبان در پوشه محلی ناموفق بود."
            )

            return LocalBackupFileEntry(
                id = createdUri.toString(),
                fileName = fileName,
                sizeBytes = encryptedBytes.size.toLong(),
                lastModifiedEpochMs = nowMs,
                isCustomSafFolder = true,
                documentUriString = createdUri.toString()
            )
        }

        // Default offline app-private encrypted vault directory (atomic write via temp file)
        if (!privateVaultDir.exists()) {
            privateVaultDir.mkdirs()
        }
        val targetFile = resolveConfinedPrivateFile(fileName)
        val tempFile = resolveConfinedPrivateFile("$fileName.tmp")
        tempFile.outputStream().use { out ->
            out.write(encryptedBytes)
            out.flush()
        }
        if (targetFile.exists()) targetFile.delete()
        if (!tempFile.renameTo(targetFile)) {
            tempFile.copyTo(targetFile, overwrite = true)
            tempFile.delete()
        }

        return LocalBackupFileEntry(
            id = targetFile.name,
            fileName = targetFile.name,
            sizeBytes = targetFile.length(),
            lastModifiedEpochMs = targetFile.lastModified().takeIf { it > 0L } ?: nowMs,
            isCustomSafFolder = false,
            privateFileName = targetFile.name
        )
    }

    fun listBackups(treeUriString: String?): List<LocalBackupFileEntry> {
        if (!treeUriString.isNullOrBlank()) {
            return runCatching {
                val treeUri = Uri.parse(treeUriString)
                val parentDocId = DocumentsContract.getTreeDocumentId(treeUri)
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                )
                val entries = mutableListOf<LocalBackupFileEntry>()
                appContext.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    while (cursor.moveToNext()) {
                        val docId = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else continue
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else continue
                        if (!name.endsWith(EncryptedLocalBackupCrypto.BACKUP_FILE_EXTENSION, ignoreCase = true)) {
                            continue
                        }
                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                        val mod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx) else 0L
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        entries.add(
                            LocalBackupFileEntry(
                                id = docUri.toString(),
                                fileName = name,
                                sizeBytes = size,
                                lastModifiedEpochMs = mod,
                                isCustomSafFolder = true,
                                documentUriString = docUri.toString()
                            )
                        )
                    }
                }
                entries.sortedByDescending { it.lastModifiedEpochMs }
            }.getOrDefault(emptyList())
        }

        if (!privateVaultDir.exists()) return emptyList()
        return privateVaultDir.listFiles()
            .orEmpty()
            .filter {
                it.isFile && it.name.endsWith(EncryptedLocalBackupCrypto.BACKUP_FILE_EXTENSION, ignoreCase = true)
            }
            .sortedByDescending { it.lastModified() }
            .map { file ->
                LocalBackupFileEntry(
                    id = file.name,
                    fileName = file.name,
                    sizeBytes = file.length(),
                    lastModifiedEpochMs = file.lastModified(),
                    isCustomSafFolder = false,
                    privateFileName = file.name
                )
            }
    }

    fun readBackupBytes(entry: LocalBackupFileEntry): ByteArray {
        return if (entry.isCustomSafFolder && !entry.documentUriString.isNullOrBlank()) {
            readBytesFromDocumentUri(Uri.parse(entry.documentUriString))
        } else {
            val safeName = entry.privateFileName ?: entry.fileName
            val confinedFile = resolveConfinedPrivateFile(safeName)
            if (!confinedFile.exists() || !confinedFile.isFile) {
                throw EncryptedBackupException(
                    EncryptedBackupErrorReason.STORAGE_IO_ERROR,
                    "فایل پشتیبان انتخاب‌شده در پوشه امن یافت نشد."
                )
            }
            confinedFile.inputStream().use { readBoundedBytes(it) }
        }
    }

    fun readBytesFromDocumentUri(documentUri: Uri): ByteArray {
        val stream = appContext.contentResolver.openInputStream(documentUri)
            ?: throw EncryptedBackupException(
                EncryptedBackupErrorReason.STORAGE_IO_ERROR,
                "امکان خواندن فایل انتخاب‌شده وجود ندارد."
            )
        return stream.use { readBoundedBytes(it) }
    }

    fun deleteBackup(entry: LocalBackupFileEntry): Boolean {
        return runCatching {
            if (entry.isCustomSafFolder && !entry.documentUriString.isNullOrBlank()) {
                DocumentsContract.deleteDocument(
                    appContext.contentResolver,
                    Uri.parse(entry.documentUriString)
                )
            } else {
                val safeName = entry.privateFileName ?: entry.fileName
                val confinedFile = resolveConfinedPrivateFile(safeName)
                confinedFile.exists() && confinedFile.delete()
            }
        }.getOrDefault(false)
    }

    /**
     * Enforces strict canonical path confinement inside `filesDir/tarazino_encrypted_backups`
     * to prevent path traversal from untrusted filenames.
     */
    private fun resolveConfinedPrivateFile(rawFileName: String): File {
        val sanitizedName = rawFileName.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "backup${EncryptedLocalBackupCrypto.BACKUP_FILE_EXTENSION}" }
        val baseCanonical = privateVaultDir.canonicalPath
        val candidate = File(privateVaultDir, sanitizedName)
        val candidateCanonical = candidate.canonicalPath
        if (!candidateCanonical.startsWith(baseCanonical + File.separator)) {
            throw EncryptedBackupException(
                EncryptedBackupErrorReason.STORAGE_IO_ERROR,
                "مسیر فایل پشتیبان نامعتبر است."
            )
        }
        return candidate
    }

    private fun readBoundedBytes(input: InputStream): ByteArray {
        val maxBytes = EncryptedLocalBackupCrypto.MAX_BACKUP_FILE_BYTES
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw EncryptedBackupException(
                    EncryptedBackupErrorReason.SIZE_LIMIT_EXCEEDED,
                    "حجم فایل پشتیبان از سقف ایمن ۱۵ مگابایت بیشتر است."
                )
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }
}
