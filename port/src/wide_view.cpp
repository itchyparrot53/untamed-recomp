// A wider view for screens longer than 16:9. Off unless UNTAMED_SHAPE asks for it: how wide the picture is for its height, in
// thousandths (2222 for 20:9). The engine needs --gpu.xenos.present_aspect with it, or the picture comes out squeezed.
//
// Every camera of the game gets its shape from sub_827082E0 (r3 the camera, f1 width over height), and what it draws and what
// it leaves out both follow from that. So a camera that is given 16:9 here gets the wider shape instead, and shows more at the
// sides. Cameras of other shapes draw into pictures of their own (shadows, mirrors, reflections) and stay as they are.

#include <algorithm>
#include <bit>
#include <cmath>
#include <cstdlib>

#include <rex/logging/log_category.h>
#include <rex/ppc/hook.h>

#include "generated/default/untamed_funcs.h"

namespace {

constexpr double kGameShape = 16.0 / 9.0;

/** How many times as wide as the game's own picture, 1 for no change. */
double Wider() {
  static const double wider = [] {
    const char* text = std::getenv("UNTAMED_SHAPE");
    const double shape = text ? std::atoi(text) / 1000.0 : 0;
    if (shape < kGameShape + 0.001) return 1.0;
    REXLOG_INFO("app: the picture is {:.3f} times as wide as high", shape);
    return std::min(shape, 3.5) / kGameShape;
  }();
  return wider;
}

bool IsNear(double a, double b) { return std::abs(a - b) < 0.01; }

}  // namespace

/** While the game sets up the camera for its flat pictures, which has a hook of its own. */
thread_local bool t_is_flat = false;

REX_EXTERN(__imp__sub_827082E0);
REX_HOOK_RAW(sub_827082E0) {
  // Twice 16:9 is each half of a screen shared by two players.
  const double shape = ctx.f1.f64;
  if (Wider() != 1 && !t_is_flat && (IsNear(shape, kGameShape) || IsNear(shape, 2 * kGameShape))) ctx.f1.f64 = float(shape * Wider());
  __imp__sub_827082E0(ctx, base);
}

REX_EXTERN(__imp__sub_82233268);
REX_HOOK_RAW(sub_82233268) {
  t_is_flat = true;
  __imp__sub_82233268(ctx, base);
  t_is_flat = false;
}

// Keeps the matrix (r3) with which menus, texts and the display in a race are drawn, 1280 by 720 in all. With a wider picture
// they would be as wide as the screen and out of shape, so they get less of its width and stay in the middle.
REX_EXTERN(__imp__sub_826CB9D0);
REX_HOOK_RAW(sub_826CB9D0) {
  if (const u32 matrix = ctx.r3.u32; Wider() != 1 && matrix != 0) {
    for (const u32 x : {0, 16, 32, 48}) {
      const float value = std::bit_cast<float>(REX_LOAD_U32(matrix + x));
      REX_STORE_U32(matrix + x, std::bit_cast<u32>(float(value / Wider())));
    }
  }
  __imp__sub_826CB9D0(ctx, base);
}

// Draws one flat piece: where it is (r3, a matrix of 3 rows of 4, from the middle of the screen) and what it is (r4, whose shape
// has half its width and height). The dark layer behind a question and the fades are as large as the game's own screen, so they
// have to become wider with it. What the game has put away just beside its own screen, like the counter of a free ride, would
// show at the sides, so it goes further out.
REX_EXTERN(__imp__sub_826CF840);
REX_HOOK_RAW(sub_826CF840) {
  const u32 place = ctx.r3.u32, shape = REX_LOAD_U32(ctx.r4.u32 + 104);
  if (Wider() == 1 || shape == 0) return __imp__sub_826CF840(ctx, base);

  auto number = [&](u32 at) { return std::bit_cast<float>(REX_LOAD_U32(at)); };
  constexpr float kHalfWidth = 640, kHalfHeight = 360, kFarAway = 10000;
  const u32 x_at = place + 12;
  const float x = number(x_at), half_width = number(shape + 80), half_height = number(shape + 84);
  // Texts have no height, and may start at their place instead of having their middle there.
  const float reach = (std::abs(number(place) * half_width) + std::abs(number(place + 4) * half_height)) * (half_height == 0 ? 2 : 1);

  u32 changed = 0;
  float value = 0;
  if (half_width == kHalfWidth && half_height == kHalfHeight && std::abs(x) < 1 && std::abs(number(place + 28)) < 1) {
    changed = place;
    value = float(number(place) * Wider());
  } else if (std::abs(x) - reach >= kHalfWidth) {
    changed = x_at;
    value = std::copysign(kFarAway, x);
  }
  const u32 before = changed ? REX_LOAD_U32(changed) : 0;
  if (changed) REX_STORE_U32(changed, std::bit_cast<u32>(value));
  __imp__sub_826CF840(ctx, base);
  if (changed) REX_STORE_U32(changed, before);
}
