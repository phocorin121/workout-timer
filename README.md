# Workout Timer — Android

Native Kotlin / Jetpack Compose implementation of [prototype v9](prototype/Workout_Timer_v9.html), following [the implementation brief](ANDROID_IMPLEMENTATION_BRIEF.md). The approved HTML is retained unchanged.

## Build and install

JDK 17 and Android SDK 35 are required. Open this repository in Android Studio or run:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
./gradlew connectedDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows use `gradlew.bat`. GitHub Actions uploads `workout-timer-debug` (debug-signed APK), JVM test/lint reports and emulator reports/screenshots. This is an installable development build, not a signed release AAB.

## Behavior

- Immediate large quick START; the four v9 presets and custom timer creation, editing, duplication, ordering and confirmed deletion.
- Preparation 0–300 s, workout 1–3600 s, rest and optional cycle break 0–1800 s, 1–100 rounds and 1–50 cycles. No final-round rest or final-cycle break.
- Circular countdown; unboxed ROUND/CYCLE and remaining metrics; pause/resume, skip, previous, confirmed reset and confirmed end. Reset button says Reset, not End.
- Timer state belongs to the application/service, not the screen. Calendar/settings navigation and activity recreation preserve countdown and pause state.
- Monotonic elapsed-realtime deadlines, catch-up across delayed ticks, foreground service, silent persistent notification with pause/resume and a partial wake lock only while running. Android 13+ notification permission is requested at start; denial does not block the timer. The notification may be hidden by Android when denied.
- Process recreation restores a boot-scoped session checkpoint. Reboot discards it rather than interpreting an obsolete monotonic deadline. Force-stop prevents background execution; reopen to catch up on the same boot. There is no boot auto-start.
- Five synthesized electronic sound sets and preview, volume/on-off, last-five-second ticks, spoken 3–2–1 and phase/completion announcements, optional vibration, speech speed, Japanese/English UI and TTS.
- Voice choices use actual installed offline TTS voice names. Android does not reliably expose gender, so the app does not label arbitrary voices male/female. Missing voice data is shown in settings. No BGM.
- Room stores custom timers and all workout outcomes. Only natural completion earns calendar dots, monthly totals and streaks; early exit and skipping the final interval are uncompleted history entries. Each category has its own dot, including v9's Other category. Tap a day for details; browse months.
- DataStore persists settings. Completion writes are checkpointed before asynchronous Room insertion and deduplicated by session token, with retry on next launch.

## Accessibility

Dark background is exactly `#101010`. Metadata, labels, ROUND, CYCLE, remaining rounds/cycles and total remaining use full-opacity `#FFFFFF` (contrast about 19:1). Light mode uses `#102032` on `#F0F4F8`. Metrics have no surrounding cards. Dynamic/system colors and disabled text styling cannot override these values. Scrollable screens support compact displays and larger fonts.

## Verification and limits

Automated tests cover segment ordering, zero durations, boundaries, maximum plans, pause/resume, catch-up, skip/previous/reset/end, restored deadlines, streaks, Room reopen/deduplication, DataStore persistence, boot invalidation and notification channel/actions. Compose instrumentation saves dark/light screenshots and checks rendered metadata foreground pixels.

CI status and outstanding device checks are reported in the pull request. Emulator screenshots verify the runner; they are not physical-device verification. Physical device audio/TTS engine availability, screen lock/Doze behavior on manufacturer ROMs, very large font settings and notification denial need device acceptance testing. Android's specialUse foreground-service declaration needs review for any future Play distribution. No signed release AAB or Play publication is included.

Architecture: pure `TimerEngine` → application `TimerController` → `TimerService` and Compose screens. Persistence is in `Storage.kt`; device cues in `AudioCue.kt`.

References: [foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types), [Compose compiler plugin setup](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler).
