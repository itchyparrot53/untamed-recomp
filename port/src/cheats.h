#pragma once

#include <string_view>

#include <rex/ppc/hook.h>

// What src/cheats.cpp wants to know. The hooks that tell it are in src/ui_trace.cpp.
namespace untamed {

/** An event of the menus. */
void CheatsOnEvent(std::string_view event);

/** A message about a player, from any thread. */
void CheatsOnMessage(std::string_view name, u32 user);

void CheatsOnSignIn(bool is_signed_in, u32 user);

/** Once a frame, on the thread of the menus. */
void CheatsOnFrame(const PPCContext& ctx, u8* base);

}  // namespace untamed
