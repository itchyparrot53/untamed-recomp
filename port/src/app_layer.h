#pragma once

#include <string>
#include <string_view>

#include <rex/hid/pad.h>
#include <rex/types.h>

// What the app lays over the game: the touch controls and a menu. Android's side is in GameActivity.java, and
// src/android_glue.cpp passes its calls on. All of it may be called from any thread.
namespace untamed {

/** The touch controls as they are now. Player 1 gets them on top of the controller. */
void SetTouch(const rex::hid::PadState& state);

/** With the menu open the game gets no input, and hears that the console's own menu is up, at which it pauses. */
void SetMenuOpen(bool is_open);

/**
 * Changes a setting of the running game: "max_fps", "scenery", "cheats", or one of the engine's by its full name.
 *
 * @return False if there is no such setting or it refuses the value.
 */
bool ChangeSetting(std::string_view name, const std::string& value);

/** The most frames a second, 0 for no limit. */
int FrameLimit();

/** How far away trees and grass are drawn, in percent of what the game wants. */
int SceneryDistance();

/** The game says when a track is there to ride on, and when it is left. */
void SetOnTrack(bool is_on_track);
bool IsOnTrack();

/** The codes of the chosen cheats, with commas. */
std::string ChosenCheats();

/** Puts the touch controls into what the game reads as a user's controller (XINPUT_STATE, console order). */
void AddTouch(u8* base, u32 user, u32 state);

}  // namespace untamed
