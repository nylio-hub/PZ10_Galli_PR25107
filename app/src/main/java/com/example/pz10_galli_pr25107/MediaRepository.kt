package com.example.pz10_galli_pr25107

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Size
import androidx.activity.result.IntentSenderRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class MediaEntry(
    val id: Long,
    val uri: Uri,
    val name: String,
    val isVideo: Boolean,
    val dateAdded: Long = 0L,
    val thumbnail: Bitmap? = null
) {
    val key: String get() = if (isVideo) "video_$id" else "image_$id"
}

object MediaRepository {

    suspend fun loadMedia(context: Context): List<MediaEntry> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val result = mutableListOf<MediaEntry>()

        val collections = listOf(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI to false,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI to true
        )

        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_ADDED
        )
        val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"

        collections.forEach { (collection, isVideo) ->
            try {
                resolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                    val dateColumn = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idColumn)
                        val name = cursor.getString(nameColumn) ?: "media_$id"
                        val dateAdded = if (dateColumn >= 0) cursor.getLong(dateColumn) else 0L
                        val uri = ContentUris.withAppendedId(collection, id)

                        val thumb = try {
                            resolver.loadThumbnail(uri, Size(320, 320), null)
                        } catch (e: Exception) {
                            null
                        }

                        result.add(MediaEntry(id, uri, name, isVideo, dateAdded, thumb))
                    }
                }
            } catch (e: SecurityException) {
            } catch (e: Exception) {
            }
        }

        result.sortedByDescending { it.dateAdded }
    }

    fun loadFullBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? = try {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val scale = minOf(
                1f,
                maxDimension.toFloat() / maxOf(info.size.width, info.size.height).coerceAtLeast(1)
            )
            decoder.setTargetSize(
                (info.size.width * scale).toInt().coerceAtLeast(1),
                (info.size.height * scale).toInt().coerceAtLeast(1)
            )
        }
    } catch (e: Exception) {
        null
    }

    fun copyMedia(context: Context, entry: MediaEntry): Uri? {
        val resolver = context.contentResolver
        val collection = if (entry.isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val extension = entry.name.substringAfterLast('.', "").lowercase()
        val base = entry.name.substringBeforeLast('.', entry.name).ifEmpty { "media" }
        val displayName = if (extension.isEmpty()) {
            "${base}_copy"
        } else {
            "${base}_copy.$extension"
        }

        val mime = when (extension) {
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "jpg", "jpeg" -> "image/jpeg"
            "mp4" -> "video/mp4"
            "3gp" -> "video/3gpp"
            "mkv" -> "video/x-matroska"
            else -> if (entry.isVideo) "video/mp4" else "image/jpeg"
        }

        val relativePath = if (entry.isVideo) {
            "${Environment.DIRECTORY_MOVIES}/GalleryCopy"
        } else {
            "${Environment.DIRECTORY_PICTURES}/GalleryCopy"
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val newUri = try {
            resolver.insert(collection, values)
        } catch (e: Exception) {
            null
        } ?: return null

        return try {
            resolver.openInputStream(entry.uri)?.use { input ->
                resolver.openOutputStream(newUri)?.use { output ->
                    input.copyTo(output, 64 * 1024)
                } ?: throw java.io.IOException("Нет доступа к файлу назначения")
            } ?: throw java.io.IOException("Нет доступа к исходному файлу")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val update = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(newUri, update, null, null)
            }
            newUri
        } catch (e: Exception) {
            try {
                resolver.delete(newUri, null, null)
            } catch (_: Exception) {
            }
            null
        }
    }

    fun createDeleteRequest(context: Context, uri: Uri): IntentSenderRequest? = try {
        val pendingIntent = MediaStore.createDeleteRequest(context.contentResolver, listOf(uri))
        IntentSenderRequest.Builder(pendingIntent.intentSender).build()
    } catch (e: Exception) {
        null
    }

    fun deleteDirectly(context: Context, uri: Uri): Boolean = try {
        context.contentResolver.delete(uri, null, null) > 0
    } catch (e: Exception) {
        false
    }

    fun createImageUri(context: Context): Uri? = createUri(context, video = false)

    fun createVideoUri(context: Context): Uri? = createUri(context, video = true)

    private fun createUri(context: Context, video: Boolean): Uri? {
        val timestamp = System.currentTimeMillis()
        val collection = if (video) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val values = ContentValues().apply {
            if (video) {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "VID_$timestamp.mp4")
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/MyGallery")
            } else {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "IMG_$timestamp.jpg")
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MyGallery")
            }
        }

        return try {
            context.contentResolver.insert(collection, values)
        } catch (e: Exception) {
            null
        }
    }
}
