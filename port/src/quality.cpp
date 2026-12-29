// How far away trees and grass are drawn, in percent of what the game wants. Fewer of them are fewer draws, and draws are
// what a phone's graphics chip pays for. The game reads the distances once for each track, so a change counts from the next.
#include <rex/logging/log_category.h>
#include <rex/ppc/hook.h>

#include "app_layer.h"
#include "generated/default/untamed_funcs.h"

namespace {

constexpr u32 kFarthestLevel = 10;

void Shorten(u8* base, u32 at) {
  PPCRegister value;
  value.u32 = REX_LOAD_U32(at);
  value.f32 *= static_cast<float>(untamed::SceneryDistance()) / 100.0f;
  REX_STORE_U32(at, value.u32);
}

}  // namespace

// A kind of tree is read: (asset, tree, file, node). Its levels of detail are 356 bytes each, with the farthest distance
// of each at 164, and their number after them.
REX_EXTERN(__imp__sub_82345BE8);
REX_HOOK_RAW(sub_82345BE8) {
  const u32 tree = ctx.r4.u32;
  __imp__sub_82345BE8(ctx, base);
  if (untamed::SceneryDistance() == 100) return;
  const u32 levels = REX_LOAD_U32(tree + 3560);
  if (levels > kFarthestLevel) return;
  for (u32 i = 0; i < levels; ++i) Shorten(base, tree + i * 356 + 164);
}

// The grass of a track reads its settings: the farthest distance at 160, the length of the fade at 164.
REX_EXTERN(__imp__sub_8234EC58);
REX_HOOK_RAW(sub_8234EC58) {
  const u32 grass = ctx.r3.u32;
  __imp__sub_8234EC58(ctx, base);
  if (untamed::SceneryDistance() == 100) return;
  Shorten(base, grass + 160);
  Shorten(base, grass + 164);
}
