// Developer aid: with UNTAMED_TRACE_UI=1 in the environment, logs the UI registry's integer and text
// writes, its integer reads and the events the menus fire. Each line is written when a value changes.
// The same hooks tell src/cheats.cpp what happens.

#include <algorithm>
#include <chrono>
#include <cstdlib>
#include <cstring>
#include <mutex>
#include <string>
#include <unordered_map>

#include <rex/logging/log_category.h>
#include <rex/ppc/hook.h>

#include "app_layer.h"
#include "cheats.h"
#include "generated/default/untamed_funcs.h"
#ifdef UNTAMED_PHONE_ENGINE
#include "phone_waits.h"
#endif

namespace {

bool Tracing() {
  static const bool on = [] {
    const char* value = std::getenv("UNTAMED_TRACE_UI");
    return value && *value == '1';
  }();
  return on;
}

std::string Text(u8* base, u32 address) {
  if (address < 0x10000) return "?";
  return std::string(reinterpret_cast<const char*>(base + address), 0, 96).c_str();
}

/** True when the value under this key is not the one logged last. */
bool Changed(const std::string& key, const std::string& value) {
  static std::mutex lock;
  static std::unordered_map<std::string, std::string> last;
  std::lock_guard guard(lock);
  auto [it, added] = last.try_emplace(key, value);
  if (!added && it->second == value) return false;
  it->second = value;
  return true;
}

}  // namespace

// SetInt(registry, name, value)
REX_EXTERN(__imp__sub_823014F0);
REX_HOOK_RAW(sub_823014F0) {
  if (ctx.r4.u32 >= 0x10000 && !std::strcmp(reinterpret_cast<const char*>(base + ctx.r4.u32), "InRealWorld")) {
    untamed::SetOnTrack(ctx.r5.s32 != 0);
  }
  if (Tracing()) {
    auto name = Text(base, ctx.r4.u32), value = std::to_string(ctx.r5.s32);
    if (Changed("w" + name, value)) REXLOG_INFO("ui: {} := {}", name, value);
  }
  __imp__sub_823014F0(ctx, base);
}

// SetText(registry, name, text)
REX_EXTERN(__imp__sub_82301480);
REX_HOOK_RAW(sub_82301480) {
  if (ctx.r4.u32 >= 0x10000 && !std::strcmp(reinterpret_cast<const char*>(base + ctx.r4.u32), "RealWorldLocation")) {
    REXLOG_INFO("app: the track is {}", Text(base, ctx.r5.u32));
  }
  if (Tracing()) {
    auto name = Text(base, ctx.r4.u32), value = Text(base, ctx.r5.u32);
    if (Changed("w" + name, value)) REXLOG_INFO("ui: {} := '{}'", name, value);
  }
  __imp__sub_82301480(ctx, base);
}

// GetInt(registry, name, out) -> found
REX_EXTERN(__imp__sub_822EF0A8);
REX_HOOK_RAW(sub_822EF0A8) {
  const bool on = Tracing();
  std::string name = on ? Text(base, ctx.r4.u32) : std::string();
  const u32 out = ctx.r5.u32;
  __imp__sub_822EF0A8(ctx, base);
  if (on) {
    std::string value = ctx.r3.u32 ? std::to_string(static_cast<i32>(REX_LOAD_U32(out))) : "missing";
    if (Changed("r" + name, value)) REXLOG_INFO("ui: read {} = {}", name, value);
  }
}

// FireEvent(registry, name, immediate)
REX_EXTERN(__imp__sub_822F4690);
REX_HOOK_RAW(sub_822F4690) {
  const std::string name = Text(base, ctx.r4.u32);
  if (Tracing()) REXLOG_INFO("ui: event {}", name);
  __imp__sub_822F4690(ctx, base);
  untamed::CheatsOnEvent(name);
}

// Post(messenger, name, user, status): the engine's message queue
REX_EXTERN(__imp__sub_82287320);
REX_HOOK_RAW(sub_82287320) {
  const std::string name = Text(base, ctx.r4.u32);
  const u32 user = ctx.r5.u32;
  if (Tracing()) REXLOG_INFO("msg: post {} user={} status={}", name, ctx.r5.s32, ctx.r6.s32);
  untamed::CheatsOnMessage(name, user);
  __imp__sub_82287320(ctx, base);
}

// The UI's answer to a sign in message: (registry, state, user)
REX_EXTERN(__imp__sub_822DC4A0);
REX_HOOK_RAW(sub_822DC4A0) {
  if (Tracing()) REXLOG_INFO("msg: sign in state={} user={}", ctx.r4.s32, ctx.r5.s32);
  untamed::CheatsOnSignIn(ctx.r4.u32 != 0, ctx.r5.u32);
  __imp__sub_822DC4A0(ctx, base);
}

// The per frame poll of console notifications: (manager, seconds since the last call)
REX_EXTERN(__imp__sub_8238C6E0);
REX_HOOK_RAW(sub_8238C6E0) {
  if (Tracing()) {
    static int calls = 0;
    const u32 manager = ctx.r3.u32;
    if (calls++ % 200 == 0 || calls < 14)
      REXLOG_INFO("msg: poll #{} manager={:08X} dt={} armed={} waited={:08X}", calls, manager,
                  ctx.f1.f64, REX_LOAD_U32(manager + 264), REX_LOAD_U32(manager + 260));
  }
  __imp__sub_8238C6E0(ctx, base);
  untamed::CheatsOnFrame(ctx, base);
}

// The frame present, just before VdSwap: logs the frames shown and the longest gap every 5 seconds
REX_EXTERN(__imp__sub_82416EC8);
REX_HOOK_RAW(sub_82416EC8) {
  if (Tracing()) {
    using Clock = std::chrono::steady_clock;
    using Ms = std::chrono::duration<double, std::milli>;
    static Clock::time_point start = Clock::now(), previous = start;
    static int frames = 0, slow = 0;
    static double longest = 0;
    const auto now = Clock::now();
    const double gap = Ms(now - previous).count();
    previous = now;
    ++frames;
    slow += gap > 25;
    longest = std::max(longest, gap);
    if (const double span = Ms(now - start).count(); span >= 5000) {
      REXLOG_INFO("fps: {:.1f} longest={:.1f}ms over25ms={}", frames * 1000 / span, longest, slow);
      start = now, frames = slow = 0, longest = 0;
    }
  }
  __imp__sub_82416EC8(ctx, base);
#ifdef UNTAMED_PHONE_ENGINE
  untamed::FinishFrame();
#endif
}
