# TikTok Like Loop — Install & Use

The app file is **TikTokLikeLoop.apk** (1.6 MB). It taps the like spot on a
TikTok LIVE over and over until you tell it to stop. It makes no network
calls and never sees your TikTok login.

## Install (one time)

1. Get `TikTokLikeLoop.apk` onto the phone (download it from the Muse chat,
   or copy it over USB) and tap the file to open it.
2. If the phone asks, allow **Files** (or Chrome) to "Install unknown apps,"
   then tap **Install**.
3. Open the **TikTok Like Loop** app. It walks you through 3 steps:
   - **Step 1 — Accessibility:** tap the button, find "TikTok Like Loop" in
     the list, and turn it **On**.
     - If the switch is greyed out (common on newer Android for apps
       installed from a file): go to **Settings → Apps → TikTok Like Loop**,
       tap the **⋮** menu (top right), choose **Allow restricted settings**,
       then go back and turn the Accessibility switch on.
   - **Step 2 — Floating controls:** tap the button and allow it to
     "display over other apps."
   - **Step 3 — Show floating controls:** tap it. A small panel appears and
     stays on top of other apps.

## Use it on a LIVE

1. Open TikTok and join the LIVE stream.
2. In the floating panel, tap **START LIKING**. The counter shows how many
   likes it has sent.
3. Tap **STOP** when done. Tap **Hide controls** to make the panel go away
   (reopen the app and tap Step 3 to bring it back).

## Changing streamers (v1.3)

While liking is running, the app watches for two things: you leaving
TikTok, or the streamer name at the top of the LIVE changing (you swiped
to someone else). When either happens, liking **pauses** and the panel
asks: **"Stop liking now?"**

- **YES — STOP LIKING:** the loop stops.
- **NO — KEEP LIKING:** liking resumes, and if you swiped to a new
  streamer, it now watches that one instead.

It cannot ask *before* you swipe — it asks the moment it notices, and
because liking is paused while it asks, the new streamer gets few or
no likes in between.

## Split screen (v1.5)

The app finds TikTok's actual window on screen — full screen, a split
pane, or a floating window — and aims its taps inside that window. So
TikTok can sit in one half of a split screen while another app is used
in the other half, and the likes still land in TikTok. The "you left
TikTok" prompt now only appears when no TikTok window is visible
anywhere on screen. Tap spot presets (Right side / Center) are relative
to TikTok's window, not the whole screen.

## Rest breaks (v1.4)

After a random number of likes — somewhere between **450 and 600** each
time — the app rests for about **20 seconds**, then picks a new random
number and starts again. The panel shows **⏸ Resting… Ns** counting down
while it rests. This is automatic; there is nothing to tap.

## Settings (in the app)

- **Tap speed:** Slower / Faster buttons. Range 300ms–2000ms, default 500ms.
  TikTok limits how fast likes count, so the fastest setting does not
  necessarily give more likes.
- **Tap position:** "Right side" (default, where the LIVE heart area is) or
  "Center" (double-tap-to-like spot). If likes aren't registering, switch
  to Center and try again.

## Notes

- The phone screen must stay on and unlocked while it runs.
- If a different app comes to the front, the app skips taps while it can
  tell it is not TikTok.
- Untested on a real phone before first delivery — first run, watch the
  counter and the LIVE hearts to confirm the tap spot lands.
