// untamed - ReXGlue Recompiled Project

#include <rex/kernel/object/notification_broadcaster.h>
#include <rex/kernel/title_runtime.h>
#include <rex/logging/log_category.h>
#include <rex/ppc/hook.h>

#include "generated/default/untamed_funcs.h"

// The game hands the console a banner image while it sets up sign in (xam ordinal 0x1D7). ReXGlue has
// only a stub, which leaves a leftover non zero value in r3. The game reads that as a failure and
// gives up before it creates its notification listener, so it never sees a signed in profile.
REX_EXPORT_STUB_RETURN(__imp__Refresh, 0);

// Sign in setup: (manager) -> HRESULT. The listener handle is at manager + 240.
//
// ReXGlue queues its start up "sign in changed" notification once, to the first listener. A middleware
// library registers before the game does and takes it, so repeat it when the game's listener exists.
REX_EXTERN(__imp__sub_8238C4F8);
REX_HOOK_RAW(sub_8238C4F8) {
  constexpr u32 kSignInChanged = 0x0000000A;
  constexpr u32 kFirstUser = 1;  // bit mask of the users that changed
  const u32 manager = ctx.r3.u32;
  __imp__sub_8238C4F8(ctx, base);
  const u32 listener = REX_LOAD_U32(manager + 240);
  auto* runtime = REX_RUNTIME();
  if (ctx.r3.s32 < 0 || !listener || !runtime) {
    REXLOG_WARN("Sign in setup failed: result={:08X} listener={:08X}", ctx.r3.u32, listener);
    return;
  }
  runtime->GetNotificationBroadcaster().BroadcastNotification(kSignInChanged, kFirstUser);
}
