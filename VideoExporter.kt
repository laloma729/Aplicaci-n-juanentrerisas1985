@file:OptIn(androidx.media3.common.util.UnstableApi::class)
package com.juanentrerisas.editor

import android.content.Context
import android.graphics.Bitmap
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.effect.*
import androidx.media3.transformer.*
import com.google.common.collect.ImmutableList
import java.io.File

/** Dibuja plantilla, subtítulos y marca sobre cada fotograma de un clip. */
private class JuanOverlay(
    private val edit: VideoEdit,
    private val width: Int,
    private val height: Int,
    private val offsetUs: Long,
    private val logo: Bitmap
) : BitmapOverlay() {
    private var firstUs = -1L
    private var lastText: String? = null
    private var last: Bitmap? = null

    override fun getBitmap(presentationTimeUs: Long): Bitmap {
        if (firstUs < 0) firstUs = presentationTimeUs
        val seconds = (presentationTimeUs - firstUs + offsetUs) / 1_000_000f
        val text = edit.subtitles.filter { seconds >= it.startSec && seconds < it.endSec }.joinToString("\n") { it.text }
        val cached = last
        if (cached != null && text == lastText) return cached
        lastText = text
        return Render.overlay(width, height, edit, text, logo).also { last = it }
    }
}

object VideoExporter {
    private fun colorEffects(filter: String): List<Effect> = when (filter) {
        "Blanco y negro" -> listOf(RgbFilter.createGrayscaleFilter())
        "Vivo" -> listOf(HslAdjustment.Builder().adjustSaturation(35f).build())
        "Cálido" -> listOf(RgbAdjustment.Builder().setRedScale(1.12f).setBlueScale(0.84f).build())
        "Frío" -> listOf(RgbAdjustment.Builder().setRedScale(0.86f).setBlueScale(1.15f).build())
        "Cómic" -> listOf(HslAdjustment.Builder().adjustSaturation(60f).build(), Contrast(0.35f))
        else -> emptyList()
    }

    private fun volume(v: Float): AudioProcessor {
        val p = ChannelMixingAudioProcessor()
        p.putChannelMixingMatrix(ChannelMixingMatrix.create(1, 1).scaleBy(v))
        p.putChannelMixingMatrix(ChannelMixingMatrix.create(2, 2).scaleBy(v))
        return p
    }

    fun start(context: Context, edit: VideoEdit, shortSide: Int, output: File, onDone: () -> Unit, onFail: (String) -> Unit): Transformer {
        val (w, h) = Render.size(edit.format, shortSide)
        val logo = Render.logo(context)
        var offsetUs = 0L
        val items = edit.clips.map { clip ->
            val media = MediaItem.Builder()
                .setUri(android.net.Uri.fromFile(File(clip.path)))
                .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(clip.startMs).setEndPositionMs(clip.endMs).build())
                .build()
            val video = mutableListOf<Effect>()
            val audio = mutableListOf<AudioProcessor>()
            if (edit.speed != 1f) {
                video.add(SpeedChangeEffect(edit.speed))
                audio.add(SonicAudioProcessor().apply { setSpeed(edit.speed) })
            }
            if (edit.originalVolume < 0.99f) audio.add(volume(edit.originalVolume))
            video.addAll(colorEffects(edit.filter))
            video.add(Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP))
            val overlay: TextureOverlay = JuanOverlay(edit, w, h, offsetUs, logo)
            video.add(OverlayEffect(ImmutableList.of(overlay)))
            offsetUs += ((clip.endMs - clip.startMs) * 1000 / edit.speed).toLong()
            EditedMediaItem.Builder(media).setEffects(Effects(audio, video)).build()
        }
        val sequences = mutableListOf(EditedMediaItemSequence.Builder(items).build())
        if (edit.musicPath.isNotBlank() && edit.musicVolume > 0f) {
            val music = EditedMediaItem.Builder(MediaItem.fromUri(android.net.Uri.fromFile(File(edit.musicPath))))
                .setRemoveVideo(true)
                .setEffects(Effects(listOf(volume(edit.musicVolume)), emptyList()))
                .build()
            sequences.add(EditedMediaItemSequence.Builder(listOf(music)).setIsLooping(true).build())
        }
        val composition = Composition.Builder(sequences).experimentalSetForceAudioTrack(true).build()
        val encoder = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(if (shortSide >= 1080) 10_000_000 else 5_000_000).build())
            .build()
        val transformer = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(encoder)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) { onDone() }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    onFail("${exportException.errorCodeName}: ${exportException.message ?: "error desconocido"}")
                }
            })
            .build()
        transformer.start(composition, output.absolutePath)
        return transformer
    }
}
