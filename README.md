# hmplayer-extras

ExoPlayer-এ নেই এমন কন্টেইনার: WMV/ASF/WMA, RealMedia (RM/RMVB), MXF, APE, TTA, WavPack
(শুধু ডেমাক্সার, পুরো VLC নয়)।

## ধাপ
1. GitHub-এ এই ফোল্ডার পুশ করুন → Actions → "Build FFmpeg demuxers" → Run workflow
2. শেষ হলে artifact `ffmpeg-out` নামিয়ে এই ফোল্ডারে আনজিপ করুন
   (পথ: hmplayer-extras/ffmpeg-out/arm64-v8a/{include,lib})
3. settings.gradle.kts: include(":hmplayer", ":hmplayer-extras")
4. অ্যাপে: implementation(project(":hmplayer-extras"))
5. কোডে:
       val hm = HMPlayer.create(context)
       HMExtras.install(context, hm)
       hm.play("/storage/emulated/0/Movies/test.wmv")

## সীমাবদ্ধতা
- শুধু লোকাল ফাইল
- ডিকোড করে আগের মতো MediaCodec/FFmpeg; CodecMap.kt-র MIME nextlib-এর সাথে না মিললে ট্র্যাক চলবে না
