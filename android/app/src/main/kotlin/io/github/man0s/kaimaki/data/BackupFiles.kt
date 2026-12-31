package io.github.man0s.kaimaki.data

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import io.github.man0s.kaimaki.domain.Backup
import io.github.man0s.kaimaki.domain.BackupError
import io.github.man0s.kaimaki.domain.parseBackup
import io.github.man0s.kaimaki.domain.writeBackup
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Backups in files that you choose, in the format of the web app. */
class BackupFiles(private val resolver: ContentResolver) {
    /** @return false when the file cannot be written */
    suspend fun write(uri: Uri, backup: Backup): Boolean = withContext(Dispatchers.IO) {
        try {
            val out = resolver.openOutputStream(uri, "wt") ?: throw FileNotFoundException("$uri")
            out.use { it.write(writeBackup(backup).encodeToByteArray()) }
            true
        } catch (e: IOException) {
            Log.e("Backup", "Cannot write", e)
            false
        } catch (e: RuntimeException) {
            // Files can belong to other apps, and those can fail in any way.
            Log.e("Backup", "Cannot write", e)
            false
        }
    }

    /**
     * @throws IOException when it cannot be read
     * @throws io.github.man0s.kaimaki.domain.BackupError when it is not a backup
     */
    suspend fun read(uri: Uri): Backup = withContext(Dispatchers.IO) {
        val bytes = try {
            val input = resolver.openInputStream(uri) ?: throw FileNotFoundException("$uri")
            input.use { it.readAtMost(LARGEST) }
        } catch (e: RuntimeException) {
            throw IOException("Cannot read $uri", e)
        }
        parseBackup(bytes.decodeToString())
    }

    /** Someone may pick a film by mistake. That is too large to be a backup, and for the memory. */
    private fun InputStream.readAtMost(limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val count = read(buffer)
            if (count < 0) return out.toByteArray()
            if (out.size() + count > limit) throw BackupError(foreign = true)
            out.write(buffer, 0, count)
        }
    }

    private companion object {
        /** Bytes. Fifty years of coffee are smaller. */
        const val LARGEST = 32 * 1024 * 1024
    }
}
