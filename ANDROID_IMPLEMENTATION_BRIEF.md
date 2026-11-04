# Workout Timer — Android implementation handoff

## Status
- Browser prototype v9: approved by product owner (not yet committed to this repository).
- Native Android implementation: NOT STARTED.
- Build, tests, Android runtime verification: NOT VERIFIED.
- Critical known issue: secondary text was repeatedly too low-contrast in browser prototype. Fix in native implementation and verify screenshots.

## Product requirements
Build a native Android application with Kotlin and Jetpack Compose. Japanese and English UI. Minimal dark interface inspired by the owner's simple spirit-level app, but use an original layout. Show a large START button immediately on launch. Settings accessed via top-right gear. No BGM.

Timer configuration: preparation 0–300 s (default 10), workout 1–3600 s (default 30), rest 0–1800 s (default 10), rounds 1–100 (default 8), cycles 1–50 (default 1), optional inter-cycle rest. One cycle contains all rounds. Do not add rest after final round. Show phase countdown, round and cycle numbers, remaining rounds/cycles, and total remaining time. Start/pause/resume/skip/previous/reset/end must work. Reset and end must have explicit confirmation with buttons correctly labeled.

Audio: 5 selectable electronic beep sound sets (standard, high game, low pulse, retro 8-bit, urgent alert). Preview in settings; volume control, on/off, countdown ticks, spoken 3-2-1 and phase announcements, Japanese/English TTS, voice selection only when supported by device, optional vibration. No music or BGM.

Navigation: while a timer is active, navigating to calendar/settings and back to Timer MUST return to the active countdown, preserving pause/run state. Implement lifecycle/background behavior appropriately using a monotonic clock and foreground service where required.

Calendar: completed workouts only; no mark for early exit or skipped-to-finish. Colored dots by workout category: HIIT green, strength yellow, stretch blue, Tabata purple. Multiple categories on same day show multiple dots; tap date for workout details. Show monthly completion count and consecutive-day streak above calendar. Display Japanese notice: 「※トレーニングは完了しないと丸は付きません。」 Store records persistently with Room or equivalent.

Visual accessibility: all timer metadata, ROUND, CYCLE, remaining rounds/cycles and total time must be bright white (#FFFFFF) on near-black (#101010), no reduced opacity or disabled styling. Ensure sufficient contrast in light mode too. No surrounding cards for round/cycle counts.

Saved custom timers, presets, editing, duplication, deletion, history-backed calendar. DataStore for settings, Room for workouts. Proper permission handling and test coverage for transitions, pause/resume, cycle calculations, persistence, and notifications.

## Acceptance and delivery
1. Create the native Android project in this repository, without replacing approved behavior.
2. Include Gradle wrapper, README, GitHub Actions build/test workflow.
3. Generate debug APK as workflow artifact when possible.
4. Report separately: source committed, CI build status, emulator testing, physical device testing, signed release AAB.
5. Never claim untested functionality is complete.
6. Preserve prototype v9 design and behavior where possible. Ask for the v9 HTML file if unavailable to Codex.
