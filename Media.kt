package com.juanentrerisas.editor

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.widget.Toast
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

object Media {
    /** Copia el archivo elegido a la app para que los proyectos se puedan reabrir siempre. */
    fun import(context: Context, uri: Uri): Pair<String, String> {
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "archivo"
        val dir = File(context.filesDir, "media").apply { mkdirs() }
        val ext = name.substringAfterLast('.', "bin").take(5)
        val file = File(dir, "m_${System.nanoTime()}.$ext")
        try {
            val input = context.contentResolver.openInputStream(uri) ?: throw IllegalStateException("No se pudo abrir el archivo")
            input.use { i -> file.outputStream().use { i.copyTo(it) } }
        } catch (e: Exception) { file.delete(); throw e }
        return file.absolutePath to name
    }

    fun durationMs(path: String): Long {
        val r = MediaMetadataRetriever()
        return try { r.setDataSource(path); r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L }
        finally { r.release() }
    }

    fun frame(path: String, ms: Long): Bitmap? {
        val r = MediaMetadataRetriever()
        return try { r.setDataSource(path); r.getFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST) }
        catch (e: Exception) { null }
        finally { r.release() }
    }

    fun bitmap(path: String, maxSide: Int = 2000): Bitmap? = try {
        val file = File(path)
        if (!file.exists()) null
        else if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSampleSize(max(1, max(info.size.width, info.size.height) / maxSide))
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = max(1, max(bounds.outWidth, bounds.outHeight) / maxSide) })
        }
    } catch (e: Exception) { null }

    private fun stamp() = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    private fun publish(context: Context, video: Boolean, write: (java.io.OutputStream) -> Unit): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "juanentrerisas1985_${stamp()}.${if (video) "mp4" else "jpg"}")
            put(MediaStore.MediaColumns.MIME_TYPE, if (video) "video/mp4" else "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, (if (video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) + "/JuanEntreRisas")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val collection = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val resolver = context.contentResolver
        val uri = resolver.insert(collection, values) ?: throw IllegalStateException("No se pudo crear el archivo")
        try {
            val out = resolver.openOutputStream(uri) ?: throw IllegalStateException("No se pudo escribir el archivo")
            out.use(write)
        } catch (e: Exception) { resolver.delete(uri, null, null); throw e }
        if (Build.VERSION.SDK_INT >= 29) resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        return uri
    }

    fun saveVideo(context: Context, file: File) = publish(context, true) { out -> file.inputStream().use { it.copyTo(out) } }
    fun saveJpg(context: Context, bitmap: Bitmap, quality: Int) = publish(context, false) {
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it)) throw IllegalStateException("No se pudo crear el JPG")
    }

    fun open(context: Context, uri: Uri, mime: String) = start(context, Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "No hay ninguna app para abrir el archivo.")

    private fun sendIntent(uri: Uri, mime: String) = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = android.content.ClipData.newRawUri("", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun share(context: Context, uri: Uri, mime: String) = start(context, Intent.createChooser(sendIntent(uri, mime), "Compartir"), "No se pudo compartir.")

    fun capCut(context: Context, uri: Uri, mime: String) = start(context, sendIntent(uri, mime).setPackage("com.lemon.lvoverseas"), "No se pudo abrir CapCut. Comprueba que está instalado o usa Compartir.")

    private fun start(context: Context, intent: Intent, failure: String) {
        try { context.startActivity(intent) }
        catch (e: ActivityNotFoundException) { Toast.makeText(context, failure, Toast.LENGTH_LONG).show() }
        catch (e: SecurityException) { Toast.makeText(context, failure, Toast.LENGTH_LONG).show() }
    }
}
