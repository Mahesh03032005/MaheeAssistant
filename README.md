# Mahee Assistant 🎤🎵

A voice assistant for Android, written in **Kotlin** and **Jetpack Compose**.
Tap the mic, say a command, and Mahee controls **YouTube Music** for you.

| Say | Mahee does |
|---|---|
| "play believer" | Finds *Believer* in YouTube Music and starts playing it |
| "pause" / "stop" | Pauses the music |
| "resume" / "continue" | Continues the music |
| "next" / "skip" | Skips to the next song |

The project is built so it can grow: a **"Hey Mahee"** wake word and a
**mode for blind and visually impaired users** are planned next.

---

## How it works

```
Mic button ─► SpeechRecognizer ─► CommandParser ─► Command ─► CommandExecutor ─► YouTube Music
 (UI)         (voice → text)      (text → intent)  (sealed)    (does the work)
```

| Layer | File | Android APIs |
|---|---|---|
| Screen | `ui/AssistantScreen.kt` | Jetpack Compose, runtime permissions |
| Voice → text | `speech/SpeechInput.kt`, `speech/AndroidSpeechInput.kt` | `SpeechRecognizer`, `RecognizerIntent` |
| Text → command | `command/Command.kt`, `command/CommandParser.kt` | Plain Kotlin (unit tested) |
| Run the command | `command/CommandExecutor.kt` | — |
| Play a song | `media/YouTubeMusicPlayer.kt` | Intents, deep links (`music.youtube.com/search`) |
| Press "Play" | `accessibility/MaheeAccessibilityService.kt` | `AccessibilityService` |
| Pause / resume / next | `media/MediaListenerService.kt` | `MediaSessionManager`, `MediaController` |

Each step sits behind an interface (`SpeechInput`, `MusicPlayer`), so parts can be
swapped. For example, a wake-word trigger or another music app can be added
without changing the rest of the code.

## Problems solved along the way

- **YouTube Music ignores "auto-play" requests from third-party apps.** It only
  shows search results. Mahee opens the search and an **Accessibility Service**
  presses the top result's Play button. The service only watches YouTube Music.
- **Free YouTube Music stops playing in the background.** For resume/next,
  Mahee brings YouTube Music to the front before sending the command.
- **Different YouTube Music builds behave differently.** Some ignore the
  standard "play from search" Intent, so Mahee uses a `music.youtube.com`
  search deep link, which every build handles.
- **Popups.** A YouTube Music Premium popup can cover the results. The service
  closes it with Back and never taps any purchase button.

## Privacy

Mahee asks for only one permission: the **microphone**. It has **no internet
permission**, so it cannot send data anywhere. Speech-to-text is handled by the
phone's own Google speech service.

## Setup

1. Open the project in **Android Studio** and run it on a phone (Android 8.0+)
   that has **YouTube Music** installed.
2. In the app, tap 🎤 and allow the microphone.
3. Tap **Turn on auto-play** → Accessibility → MaheeAssistant → On.
4. Tap **Allow music control** → MaheeAssistant → Allow.

## Tests

```
./gradlew testDebugUnitTest
```

`CommandParserTest` checks the command parser with many phrasings: case,
punctuation, "please …", "hey mahee …", "… on YouTube Music", and so on.

## Roadmap

- [x] Phase 1: tap-to-talk, play / pause / resume / next on YouTube Music
- [ ] Phase 2: "Hey Mahee" wake word (foreground service)
- [ ] Phase 3: blind-friendly mode: spoken replies (TextToSpeech), TalkBack support
