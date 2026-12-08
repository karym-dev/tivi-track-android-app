package com.tivitrack.app.data.backup

import android.content.Context
import android.net.Uri
import com.tivitrack.app.data.local.entity.TrackedMediaEntity
import com.tivitrack.app.data.local.entity.WatchedEpisodeEntity
import com.tivitrack.app.data.repository.LocalTrackingRepository
import com.tivitrack.app.domain.model.MediaType
import com.tivitrack.app.domain.model.UserProfile
import com.tivitrack.app.domain.model.WatchStatus
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters

@Serializable
private data class BackupPayload(
    val version: Int = BACKUP_SCHEMA_VERSION,
    val exportedAtMillis: Long,
    val userProfile: BackupUserProfile,
    val trackedMedia: List<BackupTrackedMedia>,
    val watchedEpisodes: List<BackupWatchedEpisode>
)

@Serializable
private data class BackupUserProfile(
    val name: String
)

@Serializable
private data class BackupTrackedMedia(
    val mediaId: Int,
    val mediaType: String,
    val title: String,
    val logoPath: String? = null,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val releaseDate: String? = null,
    val voteAverage: Double = 0.0,
    val primaryGenreName: String? = null,
    val status: String,
    val airedEpisodesCount: Int = 0,
    val finishedAtMillis: Long? = null,
    val updatedAtMillis: Long
)

@Serializable
private data class BackupWatchedEpisode(
    val seriesId: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val isAired: Boolean,
    val watchedAtMillis: Long
)

private const val BACKUP_SCHEMA_VERSION = 1

class TvtBackupManager(
    private val context: Context,
    private val repository: LocalTrackingRepository
) {
    private val json = Json {
        ignoreUnknownKeys = true
    }

    private val secureRandom = SecureRandom()

    suspend fun exportBackup(uri: Uri, password: String) {
        require(password.length >= MIN_EXPORT_PASSWORD_LENGTH) {
            "La contraseña debe tener al menos $MIN_EXPORT_PASSWORD_LENGTH caracteres."
        }

        val profile = repository.getProfileOnce()
        val trackedMedia = repository.getAllTrackedMediaOnce()
        val watchedEpisodes = repository.getAllWatchedEpisodesOnce()

        val payload = BackupPayload(
            version = BACKUP_SCHEMA_VERSION,
            exportedAtMillis = System.currentTimeMillis(),
            userProfile = BackupUserProfile(
                name = profile.name
            ),
            trackedMedia = trackedMedia.map { entity ->
                BackupTrackedMedia(
                    mediaId = entity.mediaId,
                    mediaType = entity.mediaType.name,
                    title = entity.title,
                    logoPath = entity.logoPath,
                    posterPath = entity.posterPath,
                    backdropPath = entity.backdropPath,
                    releaseDate = entity.releaseDate,
                    voteAverage = entity.voteAverage,
                    primaryGenreName = entity.primaryGenreName,
                    status = entity.status.name,
                    airedEpisodesCount = entity.airedEpisodesCount,
                    finishedAtMillis = entity.finishedAtMillis,
                    updatedAtMillis = entity.updatedAtMillis
                )
            },
            watchedEpisodes = watchedEpisodes.map { ep ->
                BackupWatchedEpisode(
                    seriesId = ep.seriesId,
                    seasonNumber = ep.seasonNumber,
                    episodeNumber = ep.episodeNumber,
                    isAired = ep.isAired,
                    watchedAtMillis = ep.watchedAtMillis
                )
            }
        )

        val encryptedBytes = withContext(Dispatchers.Default) {
            val jsonBytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
            val compressedBytes = gzipCompress(jsonBytes)

            val salt = ByteArray(SALT_LENGTH).apply { secureRandom.nextBytes(this) }
            val iv = ByteArray(IV_LENGTH).apply { secureRandom.nextBytes(this) }
            val key = deriveAesKey(password, salt)

            try {
                val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION).apply {
                    init(
                        Cipher.ENCRYPT_MODE,
                        SecretKeySpec(key, "AES"),
                        GCMParameterSpec(GCM_TAG_BITS, iv)
                    )
                    updateAAD(MAGIC_HEADER)
                }
                val cipherText = cipher.doFinal(compressedBytes)

                ByteArrayOutputStream(
                    MAGIC_HEADER.size + SALT_LENGTH + IV_LENGTH + cipherText.size
                ).apply {
                    write(MAGIC_HEADER)
                    write(salt)
                    write(iv)
                    write(cipherText)
                }.toByteArray()
            } finally {
                key.fill(0)
            }
        }

        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri, "wt")?.use { outputStream ->
                outputStream.write(encryptedBytes)
                outputStream.flush()
            } ?: throw IllegalStateException("No se pudo abrir el archivo destino para escritura.")
        }
    }

    suspend fun importBackup(uri: Uri, password: String) {
        require(password.isNotBlank()) { "Ingresa la contraseña del respaldo." }

        val rawBytes = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                readBoundedBytes(
                    inputStream = inputStream,
                    maxBytes = MAX_BACKUP_BYTES,
                    errorMessage = "El archivo de respaldo excede el tamaño máximo permitido (20 MB)."
                )
            } ?: throw IllegalStateException("No se pudo abrir el archivo seleccionado.")
        }

        val payload = withContext(Dispatchers.Default) {
            val minFileSize = MAGIC_HEADER.size + SALT_LENGTH + IV_LENGTH + (GCM_TAG_BITS / 8)
            if (rawBytes.size < minFileSize) {
                throw IllegalArgumentException("El archivo seleccionado no es un respaldo válido de tivi track.")
            }

            val header = rawBytes.copyOfRange(0, MAGIC_HEADER.size)
            if (!header.contentEquals(MAGIC_HEADER)) {
                throw IllegalArgumentException("El archivo seleccionado no tiene el formato .tvtbackup válido.")
            }

            val saltStart = MAGIC_HEADER.size
            val ivStart = saltStart + SALT_LENGTH
            val cipherStart = ivStart + IV_LENGTH

            val salt = rawBytes.copyOfRange(saltStart, ivStart)
            val iv = rawBytes.copyOfRange(ivStart, cipherStart)
            val cipherText = rawBytes.copyOfRange(cipherStart, rawBytes.size)
            val key = deriveAesKey(password, salt)

            val plainCompressed = try {
                val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION).apply {
                    init(
                        Cipher.DECRYPT_MODE,
                        SecretKeySpec(key, "AES"),
                        GCMParameterSpec(GCM_TAG_BITS, iv)
                    )
                    updateAAD(MAGIC_HEADER)
                }
                cipher.doFinal(cipherText)
            } catch (_: AEADBadTagException) {
                throw IllegalArgumentException("Contraseña incorrecta o archivo de respaldo dañado.")
            } finally {
                key.fill(0)
            }

            val jsonString = gzipDecompress(plainCompressed).toString(Charsets.UTF_8)
            val decoded = try {
                json.decodeFromString<BackupPayload>(jsonString)
            } catch (_: SerializationException) {
                throw IllegalArgumentException("El archivo de respaldo está dañado o tiene un formato inválido.")
            } catch (_: IllegalArgumentException) {
                throw IllegalArgumentException("El archivo de respaldo está dañado o tiene un formato inválido.")
            }
            if (decoded.version !in 1..BACKUP_SCHEMA_VERSION || decoded.exportedAtMillis <= 0L) {
                throw IllegalArgumentException("La versión del respaldo no es compatible con esta versión de la app.")
            }
            decoded
        }

        val restoredProfile = UserProfile(
            name = payload.userProfile.name,
            onboardingCompleted = true
        )

        val restoredMedia = try {
            payload.trackedMedia.map { item ->
                TrackedMediaEntity(
                    mediaId = item.mediaId,
                    mediaType = MediaType.valueOf(item.mediaType),
                    title = item.title,
                    logoPath = item.logoPath,
                    posterPath = item.posterPath,
                    backdropPath = item.backdropPath,
                    releaseDate = item.releaseDate,
                    voteAverage = item.voteAverage,
                    primaryGenreName = item.primaryGenreName,
                    status = WatchStatus.valueOf(item.status),
                    airedEpisodesCount = item.airedEpisodesCount,
                    finishedAtMillis = item.finishedAtMillis,
                    updatedAtMillis = item.updatedAtMillis
                )
            }
        } catch (_: IllegalArgumentException) {
            throw IllegalArgumentException("El respaldo contiene tipos o estados no compatibles con esta versión de la app.")
        }

        val restoredEpisodes = payload.watchedEpisodes.map { ep ->
            WatchedEpisodeEntity(
                seriesId = ep.seriesId,
                seasonNumber = ep.seasonNumber,
                episodeNumber = ep.episodeNumber,
                isAired = ep.isAired,
                watchedAtMillis = ep.watchedAtMillis
            )
        }

        repository.replaceAllData(
            profile = restoredProfile,
            trackedMedia = restoredMedia,
            watchedEpisodes = restoredEpisodes
        )
    }

    private fun deriveAesKey(password: String, salt: ByteArray): ByteArray {
        val passwordChars = password.toCharArray()
        val keyBytes = ByteArray(AES_KEY_LENGTH)
        try {
            val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withSalt(salt)
                .withIterations(ARGON2_ITERATIONS)
                .withMemoryAsKB(ARGON2_MEMORY_KB)
                .withParallelism(ARGON2_PARALLELISM)
                .build()

            val generator = Argon2BytesGenerator()
            generator.init(params)
            generator.generateBytes(passwordChars, keyBytes)
            return keyBytes
        } finally {
            passwordChars.fill('\u0000')
        }
    }

    private fun gzipCompress(input: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        GZIPOutputStream(output).use { gzip ->
            gzip.write(input)
        }
        return output.toByteArray()
    }

    private fun gzipDecompress(compressed: ByteArray): ByteArray {
        val input = ByteArrayInputStream(compressed)
        return try {
            GZIPInputStream(input).use { gzip ->
                readBoundedBytes(
                    inputStream = gzip,
                    maxBytes = MAX_BACKUP_BYTES,
                    errorMessage = "El contenido del respaldo excede el tamaño máximo permitido (20 MB)."
                )
            }
        } catch (e: IllegalArgumentException) {
            throw e
        } catch (_: IOException) {
            throw IllegalArgumentException("El archivo de respaldo está dañado o no se pudo descomprimir.")
        }
    }

    private fun readBoundedBytes(
        inputStream: InputStream,
        maxBytes: Int,
        errorMessage: String
    ): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var totalBytes = 0
        while (true) {
            val bytesRead = inputStream.read(buffer)
            if (bytesRead == -1) break
            totalBytes += bytesRead
            if (totalBytes > maxBytes) {
                throw IllegalArgumentException(errorMessage)
            }
            output.write(buffer, 0, bytesRead)
        }
        return output.toByteArray()
    }

    companion object {
        const val MIN_EXPORT_PASSWORD_LENGTH = 8
        private const val MAX_BACKUP_BYTES = 20 * 1024 * 1024
        private val MAGIC_HEADER = "TVTBCKP1".toByteArray(Charsets.UTF_8)
        private const val SALT_LENGTH = 16
        private const val IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128
        private const val AES_KEY_LENGTH = 32
        private const val ARGON2_ITERATIONS = 3
        private const val ARGON2_MEMORY_KB = 65536
        private const val ARGON2_PARALLELISM = 2
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
