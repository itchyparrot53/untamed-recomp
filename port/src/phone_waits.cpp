// Waits that sleep. Only in the phone build (and its test build for the PC, scripts/build-test.ps1).
//
// The console gave the game all its hardware threads, so the game waits by asking again at once. On a phone that
// keeps big cores at full speed, and the heat takes the clocks away from the threads that work and from the GPU.

#include "generated/default/untamed_funcs.h"

#include "app_layer.h"
#include "phone_waits.h"

#include <algorithm>
#include <chrono>
#include <cstdlib>
#include <filesystem>
#include <format>
#include <fstream>
#include <map>
#include <sstream>
#include <string>
#include <vector>

#ifdef __ANDROID__
#include <sched.h>
#include <unistd.h>
#endif

#include <rex/logging/log_category.h>
#include <rex/platform/thread.h>
#include <rex/ppc/hook.h>

// One round of Direct3D's waits for the GPU: (state of the wait) -> 1 to go on waiting. It checks the console's
// clock itself, so a round may take any time below its 5 s limit for a hang.
REX_EXTERN(__imp__sub_824122F0);
REX_HOOK_RAW(sub_824122F0) {
  rex::platform::SleepFor(std::chrono::microseconds(100));
  __imp__sub_824122F0(ctx, base);
}

// Sleep(milliseconds). The game's worker threads call it with 0 while they have nothing to do.
REX_EXTERN(__imp__sub_827C6290);
REX_HOOK_RAW(sub_827C6290) {
  if (ctx.r3.u32 == 0) {
    rex::platform::SleepFor(std::chrono::microseconds(200));
    return;
  }
  __imp__sub_827C6290(ctx, base);
}

namespace {

using Clock = std::chrono::steady_clock;

int ReadNumber(const char* variable) {
  const char* text = std::getenv(variable);
  return text ? std::atoi(text) : 0;
}

#ifdef __ANDROID__
// Logs which threads used the processor, as percent of one core. The names are the engine's.
void ReportThreads() {
  static std::map<int, long> before;
  static Clock::time_point since;
  const auto now = Clock::now();
  const double ticks = std::chrono::duration<double>(now - since).count() * double(sysconf(_SC_CLK_TCK));
  std::vector<std::pair<long, std::string>> used;
  std::map<int, long> seen;
  long all = 0;
  std::error_code error;
  for (const auto& entry : std::filesystem::directory_iterator("/proc/self/task", error)) {
    std::ifstream file(entry.path() / "stat");
    std::string line;
    if (!std::getline(file, line)) continue;
    const size_t open = line.find('('), close = line.rfind(')');
    if (open == std::string::npos || close == std::string::npos) continue;
    std::istringstream rest(line.substr(close + 2));
    std::string skipped;
    for (int i = 0; i < 11; ++i) rest >> skipped;
    long user = 0, system = 0;
    rest >> user >> system;
    const int id = std::atoi(line.c_str());
    seen[id] = user + system;
    const auto old = before.find(id);
    const long spent = user + system - (old == before.end() ? 0 : old->second);
    all += spent;
    used.emplace_back(spent, line.substr(open + 1, close - open - 1));
  }
  before = std::move(seen);
  const bool is_first = since == Clock::time_point{};
  since = now;
  if (is_first) return;
  std::sort(used.rbegin(), used.rend());
  std::string text;
  for (size_t i = 0; i < used.size() && i < 10 && used[i].first * 100 >= ticks; ++i)
    text += std::format(" [{}] {:.0f}", used[i].second, used[i].first * 100 / ticks);
  REXLOG_INFO("threads: {:.0f} % of one core in all:{}", all * 100 / ticks, text);
}

// The processor's cores by speed. Phones have slow cores that Android likes to give to a game's threads, and one or two
// that are faster than all others.
struct Cores {
  cpu_set_t best, good, all_but_best;
  int best_count = 0, good_count = 0;

  Cores() {
    CPU_ZERO(&best);
    CPU_ZERO(&good);
    CPU_ZERO(&all_but_best);
    std::vector<std::pair<int, int>> speeds;
    for (int core = 0; core < int(sysconf(_SC_NPROCESSORS_CONF)); ++core) {
      std::ifstream file(std::format("/sys/devices/system/cpu/cpu{}/cpufreq/cpuinfo_max_freq", core));
      int speed = 0;
      if (file >> speed) speeds.emplace_back(speed, core);
    }
    if (speeds.empty()) return;
    const int fastest = std::max_element(speeds.begin(), speeds.end())->first;
    const int slowest = std::min_element(speeds.begin(), speeds.end())->first;
    if (fastest == slowest) return;
    for (const auto& [speed, core] : speeds) {
      if (speed != fastest) CPU_SET(core, &all_but_best);
      if (speed == fastest) {
        CPU_SET(core, &best);
        ++best_count;
      } else if (speed != slowest) {
        CPU_SET(core, &good);
        ++good_count;
      }
    }
    // Two kinds of cores only: the fast ones are for everything.
    if (good_count < 2) good = best, good_count = best_count;
  }
};

// Gives the thread that reads the console's drawing commands the fastest core for itself, as every frame waits for it,
// and the game's other threads the fast ones. The threads that prepare new graphics may use the slow ones too, so that
// a new track is complete sooner. New threads start where the one that made them is, so this looks again.
void PlaceThreads() {
  static const Cores cores;
  if (!cores.good_count) return;
  static std::map<int, const cpu_set_t*> placed;
  std::error_code error;
  for (const auto& entry : std::filesystem::directory_iterator("/proc/self/task", error)) {
    const int id = std::atoi(entry.path().filename().c_str());
    std::ifstream file(entry.path() / "comm");
    std::string name;
    if (id == getpid() || !std::getline(file, name)) continue;
    const cpu_set_t* const place = name.starts_with("GPU Commands")      ? &cores.best
                                   : name.starts_with("Vulkan Pipeline") ? &cores.all_but_best
                                                                          : &cores.good;
    if (const auto known = placed.find(id); known != placed.end() && known->second == place) continue;
    if (sched_setaffinity(id, sizeof(cpu_set_t), place) == 0) placed[id] = place;
  }
  static bool is_logged = false;
  if (!is_logged) REXLOG_INFO("cores: {} for drawing, {} for the game", cores.best_count, cores.good_count);
  is_logged = true;
}
#endif

}  // namespace

// UNTAMED_MAX_FPS holds it to that many a second, because a phone that draws
// more than the eye needs is only hotter. UNTAMED_REPORT is how often to log the threads, in seconds.
void untamed::FinishFrame() {
  const int limit = FrameLimit();
  if (limit > 0) {
    static Clock::time_point next = Clock::now();
    const auto step = std::chrono::nanoseconds(1'000'000'000 / limit);
    const auto now = Clock::now();
    next += step;
    if (next > now) {
      rex::platform::SleepFor(std::chrono::duration_cast<std::chrono::microseconds>(next - now));
    } else if (now - next > step) {
      next = now;  // too late to catch up
    }
  }
#ifdef __ANDROID__
  static const bool does_place = ReadNumber("UNTAMED_PLACE_THREADS") > 0;
  static Clock::time_point placed;
  if (does_place && Clock::now() - placed >= std::chrono::seconds(3)) {
    placed = Clock::now();
    PlaceThreads();
  }
  static const int every = ReadNumber("UNTAMED_REPORT");
  static Clock::time_point last;
  if (every > 0 && Clock::now() - last >= std::chrono::seconds(every)) {
    last = Clock::now();
    ReportThreads();
  }
#endif
}
