// The game's cheat codes, chosen in the launcher instead of typed under Options > Cheat Codes.
//
// UNTAMED_CHEATS holds the codes to use, with commas. Each code gives the player items for good, and the game cannot
// take them back, so this neither. It happens in the single player menu, once the player's save is in memory: the menu
// opens while the save is still being read, and a save written then would replace the player's with an empty one.
// UNTAMED_CHEATS_REPORT names a file that gets the codes whose items the player owns, however they came to them.

#include "cheats.h"

#include <atomic>
#include <cstdio>
#include <cstdlib>
#include <span>
#include <string>
#include <string_view>

#include <rex/logging/log_category.h>
#include <rex/ppc/hook.h>

#include "generated/default/untamed_funcs.h"

namespace {

// The numbers of the items in the game's store (tables CheatCode and CheatCodeProducts).
constexpr u32 kMonsterTruck[] = {
    756};
constexpr u32 kRiderGear[] = {
    1147, 1148, 1149, 1150, 1151, 1117, 1118, 1119, 1120, 1121, 1102, 1103, 1104, 1105, 1106, 1157, 1158,
    1159, 1132, 1133, 1134, 1135};
constexpr u32 kGraphics[] = {
    1081, 886, 1078, 445, 1076, 444, 1074, 1073, 1352, 1082, 1067, 1066, 1056, 1055, 1060, 1059, 1001, 1000,
    1025, 1024, 1007, 1006, 1012, 1011, 942, 935, 968, 983, 982, 967, 963, 962, 1037, 1036, 1030, 1029, 996,
    995, 955, 954, 976, 975, 979, 978, 972, 971, 960, 959, 1038, 950, 987, 986, 1020, 1019, 991, 990, 1016,
    1015};
constexpr u32 kHandlebars[] = {
    722, 723, 724, 726, 725, 147, 11, 727, 728, 46, 535, 536, 537, 29, 539, 538, 540, 541};

struct Cheat {
  std::string_view code;
  std::span<const u32> items;
};
constexpr Cheat kCheats[] = {
    {"SOARING", kMonsterTruck},
    {"CRAZYLIKEA", kRiderGear},
    {"STICKERS", kGraphics},
    {"NOHANDS", kHandlebars},
};

constexpr u32 kPlayerTables = 0x828BC894;  // one of 44 bytes for each of the four players
constexpr u32 kStore = 0x828D6524;         // address of the store's object
constexpr u32 kSaves = 0x828D5A98;         // reads and writes the saves
constexpr u32 kUsers = 4;

// Whether the save of a player in memory is the one in the file. Set by the thread that reads and writes saves.
std::atomic<bool> g_is_loaded[kUsers];

/** True while the game reads or writes a player's save, or is about to. */
bool IsBusy(u8* base, u32 user) {
  const u32 state = kSaves + user * 80;
  // A read that was asked for, a save that waits to be written, one that was read and waits to be taken over.
  return REX_LOAD_U32(state + 20) || REX_LOAD_U32(state + 24) || REX_LOAD_U32(state + 28);
}

/** Calls a function of the game from within another, whose registers stay as they are. */
u32 Call(PPCFunc* function, const PPCContext& from, u8* base, u32 a = 0, u32 b = 0, u32 c = 0) {
  PPCContext ctx = from;
  ctx.r3.u64 = a;
  ctx.r4.u64 = b;
  ctx.r5.u64 = c;
  function(ctx, base);
  return ctx.r3.u32;
}

/** The game's own question before it sells an item. */
bool IsMissing(const PPCContext& ctx, u8* base, u32 user, u32 item) {
  return Call(sub_82199FF8, ctx, base, Call(sub_82192C50, ctx, base), user, item) == 0;
}

bool IsChosen(std::string_view code) {
  const char* chosen = std::getenv("UNTAMED_CHEATS");
  return chosen && ("," + std::string(chosen) + ",").find("," + std::string(code) + ",") != std::string::npos;
}

void Apply(const PPCContext& ctx, u8* base, u32 user) {
  const u32 store = REX_LOAD_U32(kStore);
  if (!store || !Call(sub_821940D0, ctx, base, kPlayerTables + user * 44)) return;

  int given = 0;
  std::string owned;
  for (const Cheat& cheat : kCheats) {
    int missing = 0;
    for (const u32 item : cheat.items) {
      if (!IsMissing(ctx, base, user, item)) continue;
      if (IsChosen(cheat.code)) {
        Call(sub_822C4898, ctx, base, store, user, item);
        ++given;
      }
      missing += IsMissing(ctx, base, user, item);
    }
    if (!missing) owned.append(cheat.code).append("\n");
  }
  if (given) {
    // What the game does after a code: tells its screens, then saves.
    Call(sub_823DDB00, ctx, base, Call(sub_821729B0, ctx, base), user);
    Call(sub_822717D0, ctx, base, Call(sub_82291790, ctx, base), user);
    REXLOG_INFO("cheats: gave {} items", given);
  }
  if (const char* report = std::getenv("UNTAMED_CHEATS_REPORT")) {
    if (std::FILE* file = std::fopen(report, "w")) {
      std::fwrite(owned.data(), 1, owned.size(), file);
      std::fclose(file);
    }
  }
}

}  // namespace

namespace untamed {
namespace {

// Frames that the menu still gets for the save to arrive, and how many quiet ones have been.
constexpr int kPatience = 600, kQuiet = 30;
int g_frames_left = 0;
int g_quiet_frames = 0;
bool g_is_menu_coming = false;

bool IsOn() {
  static const bool on = std::getenv("UNTAMED_CHEATS") || std::getenv("UNTAMED_CHEATS_REPORT");
  return on;
}

}  // namespace

void CheatsOnEvent(std::string_view event) {
  if (event == "ModeMenu") {
    g_is_menu_coming = true;
  } else if (g_is_menu_coming && event == "PageTransition_Start_Done") {
    g_is_menu_coming = false;
    g_frames_left = kPatience;
    g_quiet_frames = 0;
  } else if (event == "PageTransition_End_Done") {
    // The player went on to another page.
    g_frames_left = 0;
  }
}

void CheatsOnMessage(std::string_view name, u32 user) {
  if (user >= kUsers) return;
  if (name == "Game Loaded" || name == "Game Saved") g_is_loaded[user] = true;
  if (name == "Game Load" || name == "Game Load Failed") g_is_loaded[user] = false;
}

void CheatsOnSignIn(bool is_signed_in, u32 user) {
  if (user < kUsers && !is_signed_in) g_is_loaded[user] = false;
}

void CheatsOnFrame(const PPCContext& ctx, u8* base) {
  if (g_frames_left <= 0 || !IsOn()) return;
  --g_frames_left;
  const u32 user = Call(sub_822E3678, ctx, base);
  const bool is_quiet = user < kUsers && g_is_loaded[user] && !IsBusy(base, user);
  g_quiet_frames = is_quiet ? g_quiet_frames + 1 : 0;
  if (g_quiet_frames < kQuiet) {
    if (g_frames_left == 0) {
      const u32 state = kSaves + (user < kUsers ? user : 0) * 80;
      REXLOG_INFO("cheats: the save is not ready, player={} loaded={} state={:X} {:X} {:X}", static_cast<i32>(user),
                  user < kUsers && g_is_loaded[user], REX_LOAD_U32(state + 20), REX_LOAD_U32(state + 24),
                  REX_LOAD_U32(state + 28));
    }
    return;
  }
  g_frames_left = 0;
  Apply(ctx, base, user);
}

}  // namespace untamed

// Post(messenger, name, user): how the game says that a save is in memory
REX_EXTERN(__imp__sub_82389338);
REX_HOOK_RAW(sub_82389338) {
  const std::string name = ctx.r4.u32 < 0x10000 ? "" : reinterpret_cast<const char*>(base + ctx.r4.u32);
  const u32 user = ctx.r5.u32;
  untamed::CheatsOnMessage(name, user);
  __imp__sub_82389338(ctx, base);
}
