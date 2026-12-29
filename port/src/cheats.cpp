// The game's cheat codes, chosen in the launcher instead of typed under Options > Cheat Codes.
//
// UNTAMED_CHEATS holds the codes to use, with commas, until the app changes them. Each code gives the player items for good, and the game cannot
// take them back, so this neither. It happens in the menus of the single player modes, once the player's save is in memory: the
// first one opens while the save is still being read, and a save written then would replace the player's with an empty one.
// UNTAMED_CHEATS_REPORT names a file that gets the codes whose items the player owns, however they came to them, and MONEY when
// the purse is full. The app tells the player from it.

#include "cheats.h"

#include <atomic>
#include <cstdio>
#include <cstdlib>
#include <span>
#include <string>
#include <string_view>
#include <vector>

#include <rex/logging/log_category.h>
#include <rex/ppc/hook.h>

#include "app_layer.h"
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

// Ours, not codes of the game. All that the shop sells, as the first and the last number of each stretch.
constexpr u32 kForSale[][2] = {
    {1,4}, {7,14}, {25,25}, {28,31}, {33,34}, {36,38}, {40,40}, {46,46}, {51,51}, {59,59}, {63,63}, {76,78},
    {80,81}, {83,84}, {90,90}, {92,92}, {97,97}, {99,100}, {103,103}, {107,107}, {111,112}, {114,114},
    {116,118}, {122,123}, {126,126}, {128,128}, {130,130}, {147,147}, {150,153}, {155,156}, {171,171},
    {174,174}, {176,177}, {179,183}, {185,187}, {190,200}, {214,214}, {219,220}, {223,226}, {228,230},
    {232,233}, {235,235}, {267,268}, {271,273}, {275,281}, {283,300}, {302,321}, {330,334}, {336,340},
    {358,359}, {361,362}, {364,368}, {370,370}, {372,376}, {379,379}, {381,384}, {386,390}, {392,395},
    {397,400}, {402,402}, {404,408}, {419,419}, {421,425}, {440,441}, {444,445}, {458,460}, {462,466},
    {468,472}, {474,476}, {478,481}, {483,489}, {534,545}, {555,555}, {557,558}, {561,561}, {565,569},
    {571,573}, {575,577}, {579,582}, {584,588}, {590,594}, {596,596}, {598,601}, {603,607}, {609,615},
    {617,617}, {619,622}, {624,626}, {628,632}, {634,636}, {682,684}, {703,703}, {708,728}, {736,752},
    {755,781}, {786,799}, {803,807}, {809,813}, {815,817}, {819,839}, {846,853}, {856,860}, {862,866},
    {868,870}, {872,877}, {879,884}, {886,891}, {893,900}, {911,912}, {914,917}, {919,923}, {925,929},
    {934,950}, {952,960}, {962,964}, {967,968}, {970,972}, {974,976}, {978,979}, {982,984}, {986,988},
    {990,997}, {999,1002}, {1004,1008}, {1010,1012}, {1014,1016}, {1018,1021}, {1023,1031}, {1033,1039},
    {1041,1041}, {1043,1043}, {1045,1048}, {1050,1051}, {1054,1056}, {1059,1061}, {1063,1074}, {1076,1076},
    {1078,1079}, {1081,1082}, {1084,1086}, {1088,1090}, {1092,1096}, {1102,1110}, {1112,1130}, {1132,1135},
    {1137,1140}, {1142,1144}, {1147,1154}, {1157,1159}, {1175,1177}, {1180,1181}, {1186,1190}, {1195,1197},
    {1212,1216}, {1243,1243}, {1245,1266}, {1269,1278}, {1280,1280}, {1282,1297}, {1299,1311}, {1313,1334},
    {1336,1342}, {1344,1346}, {1348,1352}, {1354,1361}, {1363,1366}, {1477,1477}};
// The vehicles that the shop hides: ten golden and two platinum ones.
constexpr u32 kGold[] = {
    1452, 1453, 1454, 1455, 1456, 1457, 1458, 1459, 1466, 1467, 1469, 1471};
// The series of the career.
constexpr u32 kSeries[] = {
    64, 65, 66, 67, 68, 69, 70, 71, 72, 73, 74, 170, 246, 247, 248, 249, 250, 251, 252, 253, 254, 255, 256, 257,
    258, 259, 260, 261, 262, 263, 264, 265, 266, 842, 843, 903, 904, 1191, 1192, 1193, 1194};

std::span<const u32> ForSale() {
  static const std::vector<u32> items = [] {
    std::vector<u32> list;
    for (const auto& [first, last] : kForSale) {
      for (u32 item = first; item <= last; ++item) list.push_back(item);
    }
    return list;
  }();
  return items;
}

struct Cheat {
  std::string_view code;
  std::span<const u32> items;
};
const Cheat kCheats[] = {
    {"SOARING", kMonsterTruck},
    {"CRAZYLIKEA", kRiderGear},
    {"STICKERS", kGraphics},
    {"NOHANDS", kHandlebars},
    {"EVERYTHING", ForSale()},
    {"GOLD", kGold},
    {"SERIES", kSeries},
};

constexpr u32 kPlayerTables = 0x828BC894;  // one of 44 bytes for each of the four players
constexpr u32 kStore = 0x828D6524;         // address of the store's object
constexpr u32 kSaves = 0x828D5A98;         // reads and writes the saves
constexpr u32 kUsers = 4;

// MONEY is ours, not one of the game's codes: the shop has things for about 2.5 million.
constexpr std::string_view kMoney = "MONEY";
constexpr i32 kFullPurse = 9'999'999;
constexpr u32 kRiderTable = 0x8200EA00;  // "PlayerRider", which has one row for each player
constexpr u32 kBalance = 0x82027B38;     // "AccountBalance"

// Whether the save of a player in memory is the one in the file. Set by the thread that reads and writes saves.
std::atomic<bool> g_is_loaded[kUsers];

/** True while the game reads or writes a player's save, or is about to. */
bool IsBusy(u8* base, u32 user) {
  const u32 state = kSaves + user * 80;
  // A read that was asked for, a save that waits to be written, one that was read and waits to be taken over.
  return REX_LOAD_U32(state + 20) || REX_LOAD_U32(state + 24) || REX_LOAD_U32(state + 28);
}

/** True once the game has made the tables of a player: a list of addresses from +8 to +12. */
bool HasTables(u8* base, u32 user) {
  // Not sub_821940D0, which tells whether one of them has changed since the last save.
  const u32 tables = kPlayerTables + user * 44, first = REX_LOAD_U32(tables + 8);
  return first && first != REX_LOAD_U32(tables + 12);
}

/** Calls a function of the game from within another, whose registers stay as they are. */
u32 Call(PPCFunc* function, const PPCContext& from, u8* base, u32 a = 0, u32 b = 0, u32 c = 0, u32 d = 0) {
  PPCContext ctx = from;
  ctx.r3.u64 = a;
  ctx.r4.u64 = b;
  ctx.r5.u64 = c;
  ctx.r6.u64 = d;
  function(ctx, base);
  return ctx.r3.u32;
}

/** The game's own question before it sells an item. */
bool IsMissing(const PPCContext& ctx, u8* base, u32 user, u32 item) {
  return Call(sub_82199FF8, ctx, base, Call(sub_82192C50, ctx, base), user, item) == 0;
}

bool IsChosen(std::string_view code) {
  return ("," + untamed::ChosenCheats() + ",").find("," + std::string(code) + ",") != std::string::npos;
}

/** Fills up the player's money, as the shop takes it: with the game's own tables. True if it was not full. */
bool FillPurse(const PPCContext& from, u8* base, u32 user) {
  // Room for a value and one of the game's strings, which holds these short names in itself.
  PPCContext ctx = from;
  ctx.r1.u32 -= 256;
  REX_STORE_U32(ctx.r1.u32, from.r1.u32);
  const u32 value = ctx.r1.u32 + 128, name = ctx.r1.u32 + 144;

  Call(sub_8211C468, ctx, base, name, kRiderTable);
  const u32 found = Call(sub_8211C3C8, ctx, base, kPlayerTables + user * 44, name);
  if (!found) return false;
  const u32 table = found + 4;
  Call(sub_8211C468, ctx, base, name, kBalance);
  const u32 column = Call(sub_8211C330, ctx, base, table, name);
  if (column == ~0u) return false;
  const i32 had = static_cast<i32>(REX_LOAD_U32(Call(sub_82194E80, ctx, base, table, 0, column)));
  if (had >= kFullPurse) return false;
  REX_STORE_U32(value, kFullPurse);
  Call(sub_821ACB58, ctx, base, table, 0, column, value);
  REXLOG_INFO("cheats: money from {} to {}", had, kFullPurse);
  return true;
}

void Apply(const PPCContext& ctx, u8* base, u32 user) {
  const u32 store = REX_LOAD_U32(kStore);
  if (!store || !HasTables(base, user)) return;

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
  const bool is_richer = IsChosen(kMoney) && FillPurse(ctx, base, user);
  if (IsChosen(kMoney)) owned.append(kMoney).append("\n");
  if (given || is_richer) {
    // What the game does after a code: tells its screens, then saves.
    Call(sub_823DDB00, ctx, base, Call(sub_821729B0, ctx, base), user);
    Call(sub_822717D0, ctx, base, Call(sub_82291790, ctx, base), user);
    if (given) REXLOG_INFO("cheats: gave {} items", given);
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

// Quiet frames that it takes to believe that the game is not about to read or write the save.
constexpr int kQuiet = 30;
// In the menus of the single player modes, not in an event. Nothing is given while one runs.
bool g_is_in_menus = false;
// A page opened or the choice changed since the last look at what the player has.
bool g_is_due = false;
int g_quiet_frames = 0;
int g_frames_waited = 0;
std::string g_choice;

bool IsOn() {
  static const bool on = std::getenv("UNTAMED_CHEATS") || std::getenv("UNTAMED_CHEATS_REPORT");
  return on;
}

}  // namespace

void CheatsOnEvent(std::string_view event) {
  if (event == "ModeMenu" || event == "GotoFrontEndModeMenuPage") {
    g_is_in_menus = true;
  } else if (event == "GotoInGameHud" || event == "TitleScreen") {
    g_is_in_menus = g_is_due = false;
  } else if (g_is_in_menus && event == "PageTransition_Start_Done") {
    // Players do not wait on the first page, so any page will do.
    g_is_due = true;
    g_quiet_frames = 0;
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
  if (!g_is_in_menus || !IsOn()) return;
  if (std::string choice = ChosenCheats(); choice != g_choice) {
    g_choice = std::move(choice);
    g_is_due = true;
  }
  if (!g_is_due) return;
  const u32 user = Call(sub_822E3678, ctx, base);
  const bool is_quiet = user < kUsers && g_is_loaded[user] && !IsBusy(base, user);
  g_quiet_frames = is_quiet ? g_quiet_frames + 1 : 0;
  if (g_quiet_frames < kQuiet) {
    // Once every ten seconds or so, for the game log.
    if (++g_frames_waited % 600 == 0) {
      const u32 state = kSaves + (user < kUsers ? user : 0) * 80;
      REXLOG_INFO("cheats: waiting for the save, player={} loaded={} state={:X} {:X} {:X}", static_cast<i32>(user),
                  user < kUsers && g_is_loaded[user], REX_LOAD_U32(state + 20), REX_LOAD_U32(state + 24),
                  REX_LOAD_U32(state + 28));
    }
    return;
  }
  g_frames_waited = 0;
  g_is_due = false;
  g_quiet_frames = 0;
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
