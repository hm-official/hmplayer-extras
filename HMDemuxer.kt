package com.hm.hmplayer.extras

import java.nio.ByteBuffer

/** FFmpeg ডেমাক্সারের JNI ব্রিজ (একসাথে একটি ফাইল) */
internal object HMDemuxer {
    init { System.loadLibrary("hmdemux") }
    @JvmStatic external fun nOpen(path: String): Boolean
    @JvmStatic external fun nStreamCount(): Int
    @JvmStatic external fun nDurationUs(): Long
    @JvmStatic external fun nStreamInfo(i: Int): LongArray
    @JvmStatic external fun nCodecName(i: Int): String
    @JvmStatic external fun nExtraData(i: Int): ByteArray
    @JvmStatic external fun nRead(buf: ByteBuffer): LongArray?
    @JvmStatic external fun nSeek(us: Long)
    @JvmStatic external fun nClose()
}
