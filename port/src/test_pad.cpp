// Developer aid: UNTAMED_TEST_PAD=<file> gives player 1 a controller that a script holds, so tests run
// while the window is in the background. The file has six numbers: buttons lt rt lx ly packet.
// Off unless the variable is set. scripts/drive.ps1 writes the file.

#include <cstdio>
#include <cstdlib>

#include <rex/ppc/hook.h>

#include "generated/default/untamed_funcs.h"

// XInputGetState(user, state)
REX_EXTERN(__imp__sub_827CBFB8);
REX_HOOK_RAW(sub_827CBFB8) {
  static const char* const path = std::getenv("UNTAMED_TEST_PAD");
  const u32 user = ctx.r3.u32, state = ctx.r4.u32;
  __imp__sub_827CBFB8(ctx, base);
  if (!path || user != 0 || !state) return;

  static thread_local int last[6] = {};
  if (std::FILE* file = std::fopen(path, "r")) {
    int now[6];
    // A half written file gives fewer numbers: keep the last whole state.
    if (std::fscanf(file, "%d %d %d %d %d %d", &now[0], &now[1], &now[2], &now[3], &now[4], &now[5]) == 6)
      for (int i = 0; i < 6; ++i) last[i] = now[i];
    std::fclose(file);
  }
  REX_STORE_U32(state, static_cast<u32>(last[5]));
  REX_STORE_U16(state + 4, static_cast<u16>(last[0]));
  REX_STORE_U8(state + 6, static_cast<u8>(last[1]));
  REX_STORE_U8(state + 7, static_cast<u8>(last[2]));
  REX_STORE_U16(state + 8, static_cast<u16>(last[3]));
  REX_STORE_U16(state + 10, static_cast<u16>(last[4]));
  REX_STORE_U32(state + 12, 0);
  ctx.r3.u64 = 0;
}
