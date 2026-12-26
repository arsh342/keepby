package com.arsh.keepby.data.backup

import com.arsh.keepby.core.model.IngestSource
import com.arsh.keepby.core.time.ClockProvider
import com.arsh.keepby.data.db.CaptureDao
import com.arsh.keepby.data.db.CaptureEntity
import com.arsh.keepby.data.files.PrivateMediaStore
import com.google.crypto.tink.subtle.AesGcmHkdfStreaming
import kotlinx.coroutines.*
import kotlinx.serialization.json.Json
import java.io.*
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private const val MAX_FILE = 64L * 1024 * 1024
private const val MAX_MEDIA = 4L * 1024 * 1024 * 1024
private const val MAX_METADATA = 16 * 1024 * 1024
private const val MAX_COUNT = 10_000
private val signature = "KEEPBY01".toByteArray()

data class RestoreResult(val added: Int, val skipped: Int)

class VaultBackup(private val dao: CaptureDao, private val files: PrivateMediaStore, private val clock: ClockProvider) {
    private fun cipher(password: CharArray, salt: ByteArray): AesGcmHkdfStreaming {
        val spec = PBEKeySpec(password, salt, 600_000, 256)
        val key = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return try {
            AesGcmHkdfStreaming(key, "HmacSha256", 32, 64 * 1024, 0)
        } finally { key.fill(0) }
    }

    suspend fun export(output: OutputStream, password: CharArray): Int = withContext(Dispatchers.IO) {
        val rows = dao.listForSweep()
        require(rows.size <= MAX_COUNT)
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val stream = cipher(password, salt)
        output.write(signature)
        output.write(salt)
        var metadata = 0
        var total = 0L
        DataOutputStream(stream.newEncryptingStream(output, signature)).use { dest ->
            dest.writeInt(rows.size)
            for (row in rows) {
                ensureActive()
                val entry = row.backupEntry()
                entry.validate()
                val bytes = Json.encodeToString(entry).toByteArray()
                metadata += bytes.size
                require(bytes.size in 1..1_048_576 && metadata <= MAX_METADATA)
                dest.writeInt(bytes.size)
                dest.write(bytes)
                val original = row.mediaPath.takeIf { it.isNotEmpty() }?.let(::File)
                require((original == null) == (row.ingestSource == IngestSource.MANUAL.name))
                val thumb = row.thumbnailPath?.let(::File)?.takeIf { it.isFile }
                for (file in listOf(original, thumb)) {
                    val size = file?.length() ?: 0L
                    if (file != null) require(file.isFile && size in 1..MAX_FILE)
                    total += size
                    require(total <= MAX_MEDIA)
                    dest.writeLong(size)
                    if (file != null) file.inputStream().use { require(it.copyTo(dest) == size) }
                }
            }
        }
        rows.size
    }

    suspend fun restore(input: InputStream, password: CharArray): RestoreResult = withContext(Dispatchers.IO) {
        val header = DataInputStream(input)
        require(ByteArray(signature.size).also { header.readFully(it) }.contentEquals(signature))
        val salt = ByteArray(16).also { header.readFully(it) }
        val stream = cipher(password, salt)
        val staged = mutableSetOf<File>()
        val rows = mutableListOf<CaptureEntity>()
        val ids = mutableSetOf<String>()
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        var metadata = 0
        val now = clock.nowEpochMs()
        try {
            DataInputStream(stream.newDecryptingStream(input, signature)).use { source ->
                fun readFile(extension: String): File? {
                    var left = source.readLong()
                    if (left == 0L) return null
                    require(left in 1..MAX_FILE)
                    total += left
                    require(total <= MAX_MEDIA)
                    val target = files.newRestoreFile(extension)
                    check(target.createNewFile())
                    staged.add(target)
                    target.outputStream().use { dest ->
                        while (left > 0) {
                            ensureActive()
                            val count = minOf(left, buffer.size.toLong()).toInt()
                            source.readFully(buffer, 0, count)
                            dest.write(buffer, 0, count)
                            left -= count
                        }
                    }
                    return target
                }

                val count = source.readInt()
                require(count in 0..MAX_COUNT)
                repeat(count) {
                    ensureActive()
                    val length = source.readInt()
                    require(length in 1..1_048_576)
                    metadata += length
                    require(metadata <= MAX_METADATA)
                    val bytes = ByteArray(length).also { source.readFully(it) }
                    val entry = Json.decodeFromString<BackupEntry>(bytes.decodeToString())
                    entry.validate()
                    require(ids.add(entry.id))
                    val media = readFile(files.extensionForMime(entry.mimeType))
                    val thumb = readFile("thumb.jpg")
                    require((media == null) == (entry.ingestSource == IngestSource.MANUAL.name))
                    rows += entry.entity(media, thumb, now)
                }
                // Authenticate the final segment before allowing any database writes.
                require(source.read() == -1)
            }
            ensureActive()
            withContext(NonCancellable) {
                val results = dao.insertMissing(rows)
                results.forEachIndexed { index, result ->
                    if (result != -1L) {
                        val row = rows[index]
                        staged.remove(File(row.mediaPath))
                        row.thumbnailPath?.let { staged.remove(File(it)) }
                    }
                }
                val added = results.count { it != -1L }
                RestoreResult(added, rows.size - added)
            }
        } finally {
            staged.forEach { it.delete() }
        }
    }
}
