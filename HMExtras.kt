package com.hm.hmplayer.extras

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorsFactory
import com.hm.hmplayer.HMPlayer

/** এই এক্সটেনশনের ফাইল ExoPlayer পারে না, তাই FFmpeg ডেমাক্সার নেবে */
private val EXTRA_EXT = setOf("wmv", "asf", "wma", "rm", "rmvb", "ra", "mxf", "ape", "tta", "wv")

@UnstableApi
object HMExtras {
    /** HMPlayer তৈরির পরে একবার কল করুন */
    fun install(context: Context, hm: HMPlayer) {
        val app = context.applicationContext
        hm.sourceResolver = { path ->
            val ext = path.substringAfterLast('.', "").lowercase()
            val local = path.removePrefix("file://")
            if (ext in EXTRA_EXT && local.startsWith("/")) {
                val factory = ExtractorsFactory { arrayOf<Extractor>(HMFfmpegExtractor(local)) }
                ProgressiveMediaSource.Factory(DefaultDataSource.Factory(app), factory)
                    .createMediaSource(MediaItem.fromUri(Uri.fromFile(java.io.File(local))))
            } else null
        }
    }
}
