// What android/java/com/untamed/recomp/GameActivity.java asks the game for.

#include <jni.h>

#include <string>

#include <rex/gpu/graphics_system.h>

#include "app_layer.h"

extern "C" JNIEXPORT jfloat JNICALL Java_com_untamed_recomp_GameActivity_frameRate(JNIEnv*, jclass) {
  const rex::gpu::IGraphicsSystem* graphics = REX_GRAPHICS();
  return graphics ? static_cast<jfloat>(graphics->GetFrameStats().fps) : 0.0f;
}

extern "C" JNIEXPORT void JNICALL Java_com_untamed_recomp_GameActivity_touch(JNIEnv*, jclass, jint buttons, jint left_trigger,
                                                                             jint right_trigger, jint lx, jint ly, jint rx,
                                                                             jint ry) {
  untamed::SetTouch({static_cast<u16>(buttons), static_cast<u8>(left_trigger), static_cast<u8>(right_trigger),
                     static_cast<i16>(lx), static_cast<i16>(ly), static_cast<i16>(rx), static_cast<i16>(ry)});
}

extern "C" JNIEXPORT jboolean JNICALL Java_com_untamed_recomp_GameActivity_onTrack(JNIEnv*, jclass) {
  return untamed::IsOnTrack();
}

extern "C" JNIEXPORT void JNICALL Java_com_untamed_recomp_GameActivity_menu(JNIEnv*, jclass, jboolean is_open) {
  untamed::SetMenuOpen(is_open);
}

extern "C" JNIEXPORT jboolean JNICALL Java_com_untamed_recomp_GameActivity_change(JNIEnv* env, jclass, jstring name,
                                                                                  jstring value) {
  const auto text = [env](jstring from) {
    const char* chars = env->GetStringUTFChars(from, nullptr);
    std::string to = chars ? chars : "";
    if (chars) env->ReleaseStringUTFChars(from, chars);
    return to;
  };
  return untamed::ChangeSetting(text(name), text(value));
}
