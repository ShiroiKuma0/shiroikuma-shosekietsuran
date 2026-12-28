// shiroikuma fork: the JNI face of djvu_core, for com.aryan.reader.whitebear.WhiteBearDjvuNative.

#include <jni.h>

#include <android/bitmap.h>

#include <string>
#include <vector>

#include "djvu_core.h"

namespace {

wbdjvu::Doc *docOf(jlong handle) {
    return reinterpret_cast<wbdjvu::Doc *>(static_cast<intptr_t>(handle));
}

// The text of a DjVu file is UTF-8 by the format, but nothing checks it. JNI's own
// NewStringUTF aborts on a bad sequence, so the text is decoded here: every byte that is
// not part of a well-formed sequence becomes U+FFFD.
jstring toJava(JNIEnv *env, const std::string &utf8) {
    std::vector<jchar> out;
    out.reserve(utf8.size());
    const unsigned char *bytes = reinterpret_cast<const unsigned char *>(utf8.data());
    const size_t size = utf8.size();
    size_t at = 0;
    while (at < size) {
        const unsigned char lead = bytes[at];
        uint32_t code = 0xfffd;
        size_t length = 1;
        if (lead < 0x80) {
            code = lead;
        } else {
            size_t wanted = 0;
            uint32_t least = 0;
            if ((lead & 0xe0) == 0xc0) { wanted = 2; code = lead & 0x1f; least = 0x80; }
            else if ((lead & 0xf0) == 0xe0) { wanted = 3; code = lead & 0x0f; least = 0x800; }
            else if ((lead & 0xf8) == 0xf0) { wanted = 4; code = lead & 0x07; least = 0x10000; }
            bool good = wanted != 0 && at + wanted <= size;
            for (size_t i = 1; good && i < wanted; i++) {
                if ((bytes[at + i] & 0xc0) != 0x80) good = false;
                else code = (code << 6) | (bytes[at + i] & 0x3f);
            }
            if (good && code >= least && code <= 0x10ffff && !(code >= 0xd800 && code <= 0xdfff)) {
                length = wanted;
            } else {
                code = 0xfffd;
            }
        }
        if (code == 0) code = 0xfffd;
        if (code >= 0x10000) {
            code -= 0x10000;
            out.push_back(static_cast<jchar>(0xd800 + (code >> 10)));
            out.push_back(static_cast<jchar>(0xdc00 + (code & 0x3ff)));
        } else {
            out.push_back(static_cast<jchar>(code));
        }
        at += length;
    }
    return env->NewString(out.data(), static_cast<jsize>(out.size()));
}

// { String[] texts, int[] numbers }
jobjectArray pair(JNIEnv *env, const std::vector<std::string> &texts, const std::vector<jint> &numbers) {
    jclass stringClass = env->FindClass("java/lang/String");
    jclass objectClass = env->FindClass("java/lang/Object");
    if (!stringClass || !objectClass) return nullptr;
    jobjectArray strings = env->NewObjectArray(static_cast<jsize>(texts.size()), stringClass, nullptr);
    if (!strings) return nullptr;
    for (size_t i = 0; i < texts.size(); i++) {
        jstring text = toJava(env, texts[i]);
        if (!text) return nullptr;
        env->SetObjectArrayElement(strings, static_cast<jsize>(i), text);
        env->DeleteLocalRef(text);
    }
    jintArray ints = env->NewIntArray(static_cast<jsize>(numbers.size()));
    if (!ints) return nullptr;
    if (!numbers.empty()) env->SetIntArrayRegion(ints, 0, static_cast<jsize>(numbers.size()), numbers.data());
    jobjectArray both = env->NewObjectArray(2, objectClass, nullptr);
    if (!both) return nullptr;
    env->SetObjectArrayElement(both, 0, strings);
    env->SetObjectArrayElement(both, 1, ints);
    return both;
}

}  // namespace

extern "C" {

// The path as UTF-8 bytes: JNI's own string conversion is not UTF-8 for every character.
JNIEXPORT jlong JNICALL
Java_com_aryan_reader_whitebear_WhiteBearDjvuNative_open(JNIEnv *env, jclass, jbyteArray path) {
    if (!path) return 0;
    const jsize length = env->GetArrayLength(path);
    if (length <= 0) return 0;
    std::string utf8(static_cast<size_t>(length), '\0');
    env->GetByteArrayRegion(path, 0, length, reinterpret_cast<jbyte *>(&utf8[0]));
    wbdjvu::Doc *doc = wbdjvu::open(utf8.c_str());
    return static_cast<jlong>(reinterpret_cast<intptr_t>(doc));
}

JNIEXPORT void JNICALL
Java_com_aryan_reader_whitebear_WhiteBearDjvuNative_close(JNIEnv *, jclass, jlong handle) {
    wbdjvu::close(docOf(handle));
}

JNIEXPORT jint JNICALL
Java_com_aryan_reader_whitebear_WhiteBearDjvuNative_pageCount(JNIEnv *, jclass, jlong handle) {
    return wbdjvu::pageCount(docOf(handle));
}

// out: width, height (pixels of the shown page), dpi, rotation
JNIEXPORT jboolean JNICALL
Java_com_aryan_reader_whitebear_WhiteBearDjvuNative_pageInfo(JNIEnv *env, jclass, jlong handle,
                                                             jint page, jintArray out) {
    if (!out || env->GetArrayLength(out) < 4) return JNI_FALSE;
    wbdjvu::PageInfo info;
    if (!wbdjvu::pageInfo(docOf(handle), page, &info)) return JNI_FALSE;
    const jint values[4] = {info.width, info.height, info.dpi, info.rotation};
    env->SetIntArrayRegion(out, 0, 4, values);
    return JNI_TRUE;
}

JNIEXPORT jboolean JNICALL
Java_com_aryan_reader_whitebear_WhiteBearDjvuNative_render(JNIEnv *env, jclass, jlong handle,
                                                           jint page, jobject bitmap, jint startX,
                                                           jint startY, jint sizeX, jint sizeY) {
    if (!bitmap) return JNI_FALSE;
    AndroidBitmapInfo info;
    if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS) return JNI_FALSE;
    const bool rgb565 = info.format == ANDROID_BITMAP_FORMAT_RGB_565;
    if (!rgb565 && info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) return JNI_FALSE;
    void *pixels = nullptr;
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) != ANDROID_BITMAP_RESULT_SUCCESS || !pixels) {
        return JNI_FALSE;
    }
    const bool drawn = wbdjvu::render(docOf(handle), page, static_cast<uint8_t *>(pixels),
                                      static_cast<int>(info.width), static_cast<int>(info.height),
                                      static_cast<int>(info.stride), rgb565, startX, startY, sizeX, sizeY);
    AndroidBitmap_unlockPixels(env, bitmap);
    return drawn ? JNI_TRUE : JNI_FALSE;
}

// { String[] leaves, int[] five numbers a leaf: x0, y0, x1, y1, line }
JNIEXPORT jobjectArray JNICALL
Java_com_aryan_reader_whitebear_WhiteBearDjvuNative_pageText(JNIEnv *env, jclass, jlong handle, jint page) {
    std::vector<wbdjvu::TextLeaf> leaves;
    if (!wbdjvu::pageText(docOf(handle), page, &leaves)) return nullptr;
    std::vector<std::string> texts;
    std::vector<jint> numbers;
    texts.reserve(leaves.size());
    numbers.reserve(leaves.size() * 5);
    for (auto &leaf : leaves) {
        texts.push_back(std::move(leaf.text));
        numbers.insert(numbers.end(), {leaf.x0, leaf.y0, leaf.x1, leaf.y1, leaf.line});
    }
    return pair(env, texts, numbers);
}

// { String[] titles, int[] two numbers an entry: page (or -1), depth }
JNIEXPORT jobjectArray JNICALL
Java_com_aryan_reader_whitebear_WhiteBearDjvuNative_outline(JNIEnv *env, jclass, jlong handle) {
    std::vector<wbdjvu::OutlineItem> items;
    if (!wbdjvu::outline(docOf(handle), &items)) return nullptr;
    std::vector<std::string> texts;
    std::vector<jint> numbers;
    for (auto &item : items) {
        texts.push_back(std::move(item.title));
        numbers.insert(numbers.end(), {item.page, item.depth});
    }
    return pair(env, texts, numbers);
}

// { String[] addresses, int[] five numbers a link: page (or -1), x0, y0, x1, y1 }
JNIEXPORT jobjectArray JNICALL
Java_com_aryan_reader_whitebear_WhiteBearDjvuNative_links(JNIEnv *env, jclass, jlong handle, jint page) {
    std::vector<wbdjvu::Link> found;
    if (!wbdjvu::links(docOf(handle), page, &found)) return nullptr;
    std::vector<std::string> texts;
    std::vector<jint> numbers;
    for (auto &link : found) {
        texts.push_back(std::move(link.url));
        numbers.insert(numbers.end(), {link.page, link.x0, link.y0, link.x1, link.y1});
    }
    return pair(env, texts, numbers);
}

// { String[] key, value, key, value ..., int[] empty }
JNIEXPORT jobjectArray JNICALL
Java_com_aryan_reader_whitebear_WhiteBearDjvuNative_metadata(JNIEnv *env, jclass, jlong handle) {
    std::vector<std::string> pairs;
    if (!wbdjvu::metadata(docOf(handle), &pairs)) return nullptr;
    return pair(env, pairs, std::vector<jint>());
}

}  // extern "C"
