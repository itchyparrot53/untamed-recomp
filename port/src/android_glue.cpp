// What android/java/com/untamed/recomp/GameActivity.java asks the game for.

#include <jni.h>

#include <rex/gpu/graphics_system.h>

extern "C" JNIEXPORT jfloat JNICALL Java_com_untamed_recomp_GameActivity_frameRate(JNIEnv*, jclass) {
  const rex::gpu::IGraphicsSystem* graphics = REX_GRAPHICS();
  return graphics ? static_cast<jfloat>(graphics->GetFrameStats().fps) : 0.0f;
}
