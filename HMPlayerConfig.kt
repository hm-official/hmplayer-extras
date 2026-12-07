package com.hm.hmplayer

/** HMplayer-এর সেটিংস */
data class HMPlayerConfig(
    /** true হলে আগে ফোনের হার্ডওয়্যার ডিকোডার, না পারলে FFmpeg */
    val hardwareFirst: Boolean = true,
    /** FFmpeg একদম বন্ধ করতে চাইলে false */
    val enableFfmpeg: Boolean = true,
    /** MP3/AVI/TS ফাইলে সিক ঠিক রাখতে */
    val constantBitrateSeeking: Boolean = true,
    val minBufferMs: Int = 15_000,
    val maxBufferMs: Int = 50_000,
    val preferredAudioLanguage: String? = null,
    val preferredSubtitleLanguage: String? = null,
)
