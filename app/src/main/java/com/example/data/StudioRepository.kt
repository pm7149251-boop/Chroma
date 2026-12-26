package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.engine.NativeEngine
import com.example.model.ArtworkRecord
import com.example.model.ColorPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class StudioRepository(private val context: Context) {

    private val artworksDir: File
        get() = File(context.filesDir, "artworks").apply { mkdirs() }

    private val indexFile: File
        get() = File(artworksDir, "index.json")

    private val palettesFile: File
        get() = File(context.filesDir, "palettes.json")

    suspend fun loadArtworks(): List<ArtworkRecord> = withContext(Dispatchers.IO) {
        if (!indexFile.exists()) return@withContext emptyList()
        try {
            val arr = JSONArray(indexFile.readText())
            val list = mutableListOf<ArtworkRecord>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val id = o.getString("id")
                val dir = File(artworksDir, id)
                list.add(
                    ArtworkRecord(
                        id = id,
                        name = o.optString("name", "Untitled"),
                        width = o.optInt("width", 1080),
                        height = o.optInt("height", 1440),
                        bgTransparent = o.optBoolean("bgTransparent", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                        pinned = o.optBoolean("pinned", false),
                        archived = o.optBoolean("archived", false),
                        trashed = o.optBoolean("trashed", false),
                        imagePath = File(dir, "image.png").absolutePath,
                        thumbPath = File(dir, "thumb.png").absolutePath,
                    )
                )
            }
            list.sortedWith(compareByDescending<ArtworkRecord> { it.pinned }.thenByDescending { it.updatedAt })
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveArtworksIndex(records: List<ArtworkRecord>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        records.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("name", r.name)
                    put("width", r.width)
                    put("height", r.height)
                    put("bgTransparent", r.bgTransparent)
                    put("createdAt", r.createdAt)
                    put("updatedAt", r.updatedAt)
                    put("pinned", r.pinned)
                    put("archived", r.archived)
                    put("trashed", r.trashed)
                }
            )
        }
        val tmp = File(artworksDir, "index.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(indexFile)
    }

    suspend fun createArtwork(
        name: String,
        width: Int,
        height: Int,
        bgTransparent: Boolean,
    ): ArtworkRecord = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString().take(12)
        val now = System.currentTimeMillis()
        val dir = File(artworksDir, id).apply { mkdirs() }
        val projFile = File(dir, "project.chroma")
        val imgFile = File(dir, "image.png")
        val thumbFile = File(dir, "thumb.png")

        val createdInNative = NativeEngine.createBlankArtworkFiles(
            width = width,
            height = height,
            bgTransparent = bgTransparent,
            projectPath = projFile.absolutePath,
            imagePath = imgFile.absolutePath,
            thumbPath = thumbFile.absolutePath,
        )
        if (!createdInNative) {
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            if (!bgTransparent) {
                Canvas(bmp).drawColor(Color.WHITE)
            }
            writePng(bmp, imgFile)
            writeThumb(bmp, thumbFile)
            bmp.recycle()
        }

        val record = ArtworkRecord(
            id = id,
            name = name.ifBlank { "Untitled" },
            width = width,
            height = height,
            bgTransparent = bgTransparent,
            createdAt = now,
            updatedAt = now,
            imagePath = imgFile.absolutePath,
            thumbPath = thumbFile.absolutePath,
        )
        val updated = listOf(record) + loadArtworks()
        saveArtworksIndex(updated)
        record
    }

    suspend fun importArtworkFromUri(uri: Uri): ArtworkRecord? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val maxDim = 2048
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxDim * 2 || (bounds.outHeight / sampleSize) > maxDim * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var bmp = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null

            // Apply EXIF orientation so camera photos import upright
            val orientation = try {
                resolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }
            val matrix = Matrix().apply {
                when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                    ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> preScale(-1f, 1f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> preScale(1f, -1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> { preScale(-1f, 1f); postRotate(270f) }
                    ExifInterface.ORIENTATION_TRANSVERSE -> { preScale(-1f, 1f); postRotate(90f) }
                }
            }
            if (!matrix.isIdentity) {
                val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                if (rotated !== bmp) {
                    bmp.recycle()
                    bmp = rotated
                }
            }

            // Fit within engine bounds [64..2048]
            val largest = maxOf(bmp.width, bmp.height)
            if (largest > maxDim) {
                val scale = maxDim.toFloat() / largest.toFloat()
                val targetW = (bmp.width * scale).toInt().coerceAtLeast(64)
                val targetH = (bmp.height * scale).toInt().coerceAtLeast(64)
                val scaled = Bitmap.createScaledBitmap(bmp, targetW, targetH, true)
                if (scaled !== bmp) {
                    bmp.recycle()
                    bmp = scaled
                }
            }

            val bgTransparent = hasAnyTransparentPixel(bmp)
            val displayName = resolveDisplayName(uri)
                ?.substringBeforeLast('.')
                ?.trim()
                ?.take(40)
                ?.ifBlank { null }
                ?: "Import"

            val id = UUID.randomUUID().toString().take(12)
            val now = System.currentTimeMillis()
            val dir = File(artworksDir, id).apply { mkdirs() }
            val imgFile = File(dir, "image.png")
            val thumbFile = File(dir, "thumb.png")
            writePng(bmp, imgFile)
            writeThumb(bmp, thumbFile)
            val finalW = bmp.width
            val finalH = bmp.height
            bmp.recycle()

            val record = ArtworkRecord(
                id = id,
                name = displayName,
                width = finalW,
                height = finalH,
                bgTransparent = bgTransparent,
                createdAt = now,
                updatedAt = now,
                imagePath = imgFile.absolutePath,
                thumbPath = thumbFile.absolutePath,
            )
            saveArtworksIndex(listOf(record) + loadArtworks())
            record
        } catch (_: Exception) {
            null
        }
    }

    private fun resolveDisplayName(uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    } catch (_: Exception) {
        null
    }

    private fun hasAnyTransparentPixel(bitmap: Bitmap): Boolean {
        if (!bitmap.hasAlpha()) return false
        val stepX = maxOf(1, bitmap.width / 64)
        val stepY = maxOf(1, bitmap.height / 64)
        for (y in 0 until bitmap.height step stepY) {
            for (x in 0 until bitmap.width step stepX) {
                if (Color.alpha(bitmap.getPixel(x, y)) < 250) return true
            }
        }
        return false
    }

    fun getProjectFile(record: ArtworkRecord): File =
        File(File(artworksDir, record.id), "project.chroma")

    fun createTempExportFile(extension: String): File =
        File(context.cacheDir, "chroma_export_${System.currentTimeMillis()}.$extension")

    suspend fun recordSavedArtwork(record: ArtworkRecord, width: Int, height: Int): ArtworkRecord =
        withContext(Dispatchers.IO) {
            val updatedRecord = record.copy(
                width = width,
                height = height,
                updatedAt = System.currentTimeMillis(),
            )
            val all = loadArtworks().map { if (it.id == updatedRecord.id) updatedRecord else it }
            val finalAll = if (all.any { it.id == updatedRecord.id }) all else listOf(updatedRecord) + all
            saveArtworksIndex(finalAll)
            updatedRecord
        }

    suspend fun saveArtworkBitmap(record: ArtworkRecord, bitmap: Bitmap): ArtworkRecord =
        withContext(Dispatchers.IO) {
            val dir = File(artworksDir, record.id).apply { mkdirs() }
            val imgFile = File(dir, "image.png")
            val thumbFile = File(dir, "thumb.png")
            writePng(bitmap, imgFile)
            writeThumb(bitmap, thumbFile)
            val updatedRecord = record.copy(
                width = bitmap.width,
                height = bitmap.height,
                updatedAt = System.currentTimeMillis(),
            )
            val all = loadArtworks().map { if (it.id == updatedRecord.id) updatedRecord else it }
            val finalAll = if (all.any { it.id == updatedRecord.id }) all else listOf(updatedRecord) + all
            saveArtworksIndex(finalAll)
            updatedRecord
        }

    suspend fun loadArtworkBitmap(record: ArtworkRecord): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(record.imagePath)
        if (!file.exists()) return@withContext null
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inMutable = true
        }
        BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    suspend fun duplicateArtwork(record: ArtworkRecord): ArtworkRecord = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString().take(12)
        val now = System.currentTimeMillis()
        val srcDir = File(artworksDir, record.id)
        val dstDir = File(artworksDir, id).apply { mkdirs() }
        val srcProj = File(srcDir, "project.chroma")
        val srcImg = File(srcDir, "image.png")
        val srcThumb = File(srcDir, "thumb.png")
        val dstProj = File(dstDir, "project.chroma")
        val dstImg = File(dstDir, "image.png")
        val dstThumb = File(dstDir, "thumb.png")
        if (srcProj.exists()) srcProj.copyTo(dstProj, overwrite = true)
        if (srcImg.exists()) srcImg.copyTo(dstImg, overwrite = true)
        if (srcThumb.exists()) srcThumb.copyTo(dstThumb, overwrite = true)

        val copy = record.copy(
            id = id,
            name = "${record.name} Copy",
            createdAt = now,
            updatedAt = now,
            pinned = false,
            trashed = false,
            imagePath = dstImg.absolutePath,
            thumbPath = dstThumb.absolutePath,
        )
        saveArtworksIndex(listOf(copy) + loadArtworks())
        copy
    }

    suspend fun deleteArtworkPermanently(ids: Set<String>) = withContext(Dispatchers.IO) {
        ids.forEach { id ->
            val dir = File(artworksDir, id)
            if (dir.exists()) dir.deleteRecursively()
        }
        val remaining = loadArtworks().filterNot { it.id in ids }
        saveArtworksIndex(remaining)
    }

    fun getShareUri(record: ArtworkRecord): Uri? {
        val file = File(record.imagePath)
        if (!file.exists()) return null
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
    }

    // ---------- Custom Color Palettes ----------

    suspend fun loadCustomPalettes(): List<ColorPalette> = withContext(Dispatchers.IO) {
        if (!palettesFile.exists()) return@withContext emptyList()
        try {
            val arr = JSONArray(palettesFile.readText())
            val out = mutableListOf<ColorPalette>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val colorsArr = o.getJSONArray("colors")
                val colors = (0 until colorsArr.length()).map { idx -> colorsArr.getInt(idx) }
                out.add(
                    ColorPalette(
                        id = o.getString("id"),
                        name = o.optString("name", "Palette"),
                        colors = colors,
                        isBuiltIn = false,
                    )
                )
            }
            out
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveCustomPalettes(palettes: List<ColorPalette>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        palettes.filterNot { it.isBuiltIn }.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    val cArr = JSONArray()
                    p.colors.forEach { cArr.put(it) }
                    put("colors", cArr)
                }
            )
        }
        palettesFile.writeText(arr.toString())
    }

    private fun writePng(bitmap: Bitmap, dest: File) {
        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        FileOutputStream(tmp).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        tmp.renameTo(dest)
    }

    private fun writeThumb(bitmap: Bitmap, dest: File) {
        val maxSide = 480f
        val scale = minOf(1f, maxSide / maxOf(bitmap.width, bitmap.height).toFloat())
        val tw = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val th = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, tw, th, true)
        writePng(scaled, dest)
        if (scaled !== bitmap) scaled.recycle()
    }
}
