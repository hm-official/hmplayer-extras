package com.hm.hmplayer.extras

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.*
import java.nio.ByteBuffer

/**
 * FFmpeg ডেমাক্সার দিয়ে ফাইল পড়ে ExoPlayer-কে প্যাকেট দেয়।
 * দ্রষ্টব্য: শুধু লোকাল ফাইল (path) সাপোর্ট করে, ExtractorInput ব্যবহার হয় না।
 */
@UnstableApi
class HMFfmpegExtractor(private val path: String) : Extractor {

    private lateinit var output: ExtractorOutput
    private val tracks = HashMap<Int, TrackOutput>()
    private val buf: ByteBuffer = ByteBuffer.allocateDirect(8 * 1024 * 1024)
    private var opened = false

    override fun sniff(input: ExtractorInput) = true // ফ্যাক্টরি এক্সটেনশন দেখে সিদ্ধান্ত নেয়

    override fun init(output: ExtractorOutput) {
        this.output = output
        if (!HMDemuxer.nOpen(path)) return
        opened = true
        for (i in 0 until HMDemuxer.nStreamCount()) {
            val info = HMDemuxer.nStreamInfo(i)
            val name = HMDemuxer.nCodecName(i)
            val extra = HMDemuxer.nExtraData(i)
            val b = Format.Builder()
            val type: Int
            when (info[0].toInt()) {
                0 -> {
                    type = C.TRACK_TYPE_AUDIO
                    b.setSampleMimeType(CodecMap.audio[name] ?: continue)
                        .setSampleRate(info[3].toInt()).setChannelCount(info[4].toInt())
                }
                1 -> {
                    type = C.TRACK_TYPE_VIDEO
                    b.setSampleMimeType(CodecMap.video[name] ?: continue)
                        .setWidth(info[1].toInt()).setHeight(info[2].toInt())
                }
                else -> continue
            }
            if (info[5] > 0) b.setAverageBitrate(info[5].toInt())
            if (extra.isNotEmpty()) b.setInitializationData(listOf(extra))
            tracks[i] = output.track(i, type).also { it.format(b.build()) }
        }
        output.endTracks()
        output.seekMap(object : SeekMap {
            override fun isSeekable() = true
            override fun getDurationUs() = HMDemuxer.nDurationUs()
            override fun getSeekPoints(timeUs: Long) = SeekMap.SeekPoints(SeekPoint(timeUs, 0))
        })
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        if (!opened) return Extractor.RESULT_END_OF_INPUT
        buf.clear()
        val r = HMDemuxer.nRead(buf) ?: return Extractor.RESULT_END_OF_INPUT
        val size = r[3].toInt()
        val track = tracks[r[0].toInt()] ?: return Extractor.RESULT_CONTINUE // অচেনা স্ট্রিম বাদ
        if (size > buf.capacity()) return Extractor.RESULT_CONTINUE // অতি বড় প্যাকেট বাদ
        val bytes = ByteArray(size).also { buf.position(0); buf.get(it) }
        track.sampleData(ParsableByteArray(bytes), size)
        track.sampleMetadata(r[1], if (r[2] == 1L) C.BUFFER_FLAG_KEY_FRAME else 0, size, 0, null)
        return Extractor.RESULT_CONTINUE
    }

    override fun seek(position: Long, timeUs: Long) { if (opened) HMDemuxer.nSeek(timeUs) }
    override fun release() { if (opened) { HMDemuxer.nClose(); opened = false } }
}
