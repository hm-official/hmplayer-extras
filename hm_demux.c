#include <jni.h>
#include <string.h>
#include <libavformat/avformat.h>

static AVFormatContext *fmt = NULL;
static AVPacket *pkt = NULL;

#define FN(n) Java_com_hm_hmplayer_extras_HMDemuxer_##n

JNIEXPORT jboolean JNICALL FN(nOpen)(JNIEnv *e, jclass c, jstring path) {
    const char *p = (*e)->GetStringUTFChars(e, path, 0);
    int r = avformat_open_input(&fmt, p, NULL, NULL);
    (*e)->ReleaseStringUTFChars(e, path, p);
    if (r < 0) return JNI_FALSE;
    if (avformat_find_stream_info(fmt, NULL) < 0) return JNI_FALSE;
    pkt = av_packet_alloc();
    return JNI_TRUE;
}

JNIEXPORT jint JNICALL FN(nStreamCount)(JNIEnv *e, jclass c) { return fmt ? fmt->nb_streams : 0; }
JNIEXPORT jlong JNICALL FN(nDurationUs)(JNIEnv *e, jclass c) { return fmt ? fmt->duration : 0; }

// [type(0=audio,1=video,2=other), width, height, sampleRate, channels, bitRate]
JNIEXPORT jlongArray JNICALL FN(nStreamInfo)(JNIEnv *e, jclass c, jint i) {
    AVCodecParameters *cp = fmt->streams[i]->codecpar;
    jlong v[6] = {
        cp->codec_type == AVMEDIA_TYPE_AUDIO ? 0 : cp->codec_type == AVMEDIA_TYPE_VIDEO ? 1 : 2,
        cp->width, cp->height, cp->sample_rate, cp->ch_layout.nb_channels, cp->bit_rate };
    jlongArray a = (*e)->NewLongArray(e, 6);
    (*e)->SetLongArrayRegion(e, a, 0, 6, v);
    return a;
}

JNIEXPORT jstring JNICALL FN(nCodecName)(JNIEnv *e, jclass c, jint i) {
    return (*e)->NewStringUTF(e, avcodec_get_name(fmt->streams[i]->codecpar->codec_id));
}

JNIEXPORT jbyteArray JNICALL FN(nExtraData)(JNIEnv *e, jclass c, jint i) {
    AVCodecParameters *cp = fmt->streams[i]->codecpar;
    jbyteArray a = (*e)->NewByteArray(e, cp->extradata_size);
    if (cp->extradata_size > 0)
        (*e)->SetByteArrayRegion(e, a, 0, cp->extradata_size, (jbyte *)cp->extradata);
    return a;
}

// ফেরত: [streamIndex, ptsUs, isKeyframe, size] অথবা null (শেষ); size > capacity হলে ডেটা কপি হয় না
JNIEXPORT jlongArray JNICALL FN(nRead)(JNIEnv *e, jclass c, jobject buf) {
    av_packet_unref(pkt);
    if (av_read_frame(fmt, pkt) < 0) return NULL;
    AVStream *st = fmt->streams[pkt->stream_index];
    int64_t pts = pkt->pts != AV_NOPTS_VALUE ? pkt->pts : pkt->dts;
    int64_t us = pts == AV_NOPTS_VALUE ? 0 : av_rescale_q(pts, st->time_base, (AVRational){1, 1000000});
    jlong cap = (*e)->GetDirectBufferCapacity(e, buf);
    if (pkt->size <= cap) memcpy((*e)->GetDirectBufferAddress(e, buf), pkt->data, pkt->size);
    jlong v[4] = { pkt->stream_index, us, (pkt->flags & AV_PKT_FLAG_KEY) ? 1 : 0, pkt->size };
    jlongArray a = (*e)->NewLongArray(e, 4);
    (*e)->SetLongArrayRegion(e, a, 0, 4, v);
    return a;
}

JNIEXPORT void JNICALL FN(nSeek)(JNIEnv *e, jclass c, jlong us) {
    if (fmt) av_seek_frame(fmt, -1, us, AVSEEK_FLAG_BACKWARD);
}

JNIEXPORT void JNICALL FN(nClose)(JNIEnv *e, jclass c) {
    if (pkt) av_packet_free(&pkt);
    if (fmt) avformat_close_input(&fmt);
}
