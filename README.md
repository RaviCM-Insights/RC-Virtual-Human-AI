# RC Communication Skills AI Academy Pro (V2.0)

An interactive Android communication coaching platform built with **Kotlin**, **Jetpack Compose**, **OpenGL ES 2.0**, **CameraX + ML Kit Pose Detection**, **Firebase AI Logic**, and **Cloud Firestore**. Learners practice conversation, interviews, presentations, daily routines, and body language alongside customizable 3D adult female virtual human mentors across 18 interactive environments.

> **Educational Simulation Notice:** Virtual mentors (**Ananya**, **Sarah**, and **Kavya**) are simulated AI educational coaches. They do not possess human consciousness, personal feelings, or private agency.

---

## Key Features

### 1. Full-Body 3D Virtual Human Engine
- **Real-Time OpenGL ES 2.0 Renderer (`VirtualHumanGLSurfaceView`)**: Articulated humanoid skeletal rig (`ProceduralPoseSolver`) with pelvis, spine, chest breathing, neck, head, eyelids/blinking, eyebrows, articulated jaw/lips, shoulders, elbows, wrists, hands, articulated counting/pointing fingers, legs, and dynamic hair sway.
- **Deterministic Animation State Machine (`AnimationStateMachine`)**: 16 validated states enforcing physical rules (e.g., standing up before walking from a seat, releasing held props before incompatible two-handed gestures, and transitioning immediately to attentive listening on interruption).
- **Emotional Expression Synchronization (`EmotionExpressionEngine`)**: Smooth blending across 16 simulated emotions (`Neutral`, `Happy`, `Excited`, `Calm`, `Caring`, `Concerned`, `Curious`, `Thinking`, `Surprised`, `Confused`, `Serious`, `Disappointed`, `Confident`, `Encouraging`, `Focused`, `Assertive`) with restrained intensity caps in professional contexts.
- **Behavioral Safety (`CharacterBehaviorEngine`)**: Converts structured Gemini JSON responses strictly into validated enum animation, posture, gesture, and navigation commands—never executing arbitrary generated code.

### 2. Three Customizable Mentors & Camera Studio
- **Mentors**:
  - **Ananya** — Executive Communication Coach
  - **Sarah** — Keynote & Stage Presence Coach
  - **Kavya** — Technical Interview & Leadership Advisor
- **Customization**: Outfit mode (`Professional` / `Casual`), hairstyle (`Layered Bob`, `Executive Bun`, `Soft Waves`, `Active Ponytail`), hair and eye colors, voice style, speaking speed, gesture intensity, expression intensity, and 5 graphics quality tiers (`ULTRA_LOW` static portrait fallback through `ULTRA` 3D).
- **Camera Controls**: 9 presets (`Close-up`, `Medium Shot`, `Full Body`, `Room Overview`, `Desk View`, `Interview View`, `Stage View`, `Board View`, `Home Tour`), touch orbit/tap picking, fixed-camera lock, and slow-motion animation toggle.

### 3. Multilingual Voice, Lip-Sync & Gemini Coaching
- **Languages**: **English (`en-US`)**, **Marathi (`mr-IN`)**, and **Hindi (`hi-IN`)**.
- **Voice & Lip-Sync (`VoiceController`, `LipSyncEngine`, `SessionTimeline`)**: Android `TextToSpeech` with `UtteranceProgressListener` word-range viseme synchronization, pause mouth closure, `SpeechRecognizer` voice input, and instant **Interrupt / Barge-In** cancellation.
- **Firebase AI Logic (`GeminiVirtualHumanService`)**: Structured JSON streaming via `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with automatic failover to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`) and Firebase App Check attestation (no client-side Gemini API key required).

### 4. Interactive 3D Worlds & Daily Routine
- **6 Virtual Home Rooms**: `Home Entrance`, `Study Room`, `Bedroom`, `Bathroom`, `Living Room`, `Kitchen`.
- **12 Professional Environments**: `Interview Room`, `Conference Room`, `Presentation Auditorium`, `Virtual Classroom`, `Data Analytics Office`, `Software Engineering Office`, `Customer Service Center`, `Virtual Networking Cafe`, `Business Exhibition Booth`, `Online Meeting Studio`, `Communication Training Lab`, `Public Speaking Stage`.
- **Navigation (`WorldNavigationEngine`)**: Waypoint movement, furniture collision avoidance, door/prop interactions, 3D tap selection, and safe-anchor recovery.
- **Simulated Daily Schedule (`DailyScheduleCatalog`)**: 10 configurable time slots (`07:00` Morning Preparation through `22:00` Night Reflection) with routine simulation toggle.

### 5. Body Language Academy & Posture Lab
- **8-Step Curriculum (`BodyLanguageAcademyCatalog`)**: Covers concept explanation, positive demonstration, unhelpful slumped habit demo, improved correction, guided practice, observable feedback, refinement retry, and final assessment.
- **Optional Webcam Posture Coach (`PostureCoachAnalyzer`)**: Uses CameraX + ML Kit Pose Detection on-device to measure strictly observable cues (shoulder alignment, head framing, torso openness, gesture visibility)—with no unsupported emotion or lie-detection claims—plus an **Accessible Self-Check Practice** fallback when camera permission is unavailable or declined.

### 6. Control Center, Auth & Cloud Persistence
- **Control Center (`ControlCenterScreen`)**: Real-time telemetry (character, emotion blend, behavior, animation state, room, navigation target, gesture, TTS/lip-sync delay, AI & ASR status, FPS, memory MB, latency), manual action triggers, and previews for all 16 emotions.
- **Security & Storage (`AcademyRepository`, `firestore.rules`)**: Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption`), per-user isolated Firestore collections (`profile`, resettable `characterMemories`, and `sessions`), and schema-validated security rules.

---

## Project Structure

```text
├── app/src/main/java/com/example/
│   ├── MainActivity.kt                      # App Check init, Google Auth gate, adaptive NavigationBar/Rail shell
│   ├── ui/
│   │   ├── auth/AuthScreen.kt               # Credential Manager Google Sign-In & silent auto sign-in
│   │   ├── screens/
│   │   │   ├── AcademyHomeScreen.kt         # 3D stage, camera presets, subtitles, voice/text chat
│   │   │   ├── WorldsAndRoutineScreen.kt    # 6 Home rooms, 12 Professional worlds, 10 daily slots
│   │   │   ├── BodyLanguageLabScreen.kt     # 8-step Body Language Academy + CameraX/ML Kit coach
│   │   │   ├── MentorsAndCustomizeScreen.kt # Roster, appearance/voice/quality customization, memory reset
│   │   │   └── ControlCenterScreen.kt       # Live telemetry & manual acceptance controls
│   │   └── theme/                           # Material 3 Editorial Studio palette, shapes & typography
│   ├── viewmodel/VirtualHumanViewModel.kt   # Coordinates engines, 3D pose loop, AI, voice & Firestore
│   └── virtualhuman/
│       ├── ai/GeminiVirtualHumanService.kt  # Firebase AI Logic streaming & failover
│       ├── data/                            # AppCheckInit, AcademyModels, AcademyRepository, FirestoreErrorHandler
│       ├── engine/                          # AnimationStateMachine, EmotionExpressionEngine, CharacterBehaviorEngine,
│       │                                    # LipSyncEngine, SessionTimeline, SkeletonRig
│       ├── model/VirtualHumanModels.kt      # Core enums, customization, telemetry & mentor catalog
│       ├── posture/                         # PostureCoachAnalyzer & BodyLanguageAcademyCatalog
│       ├── render/VirtualHumanGLSurfaceView.kt # OpenGL ES 2.0 3D scene & character renderer
│       ├── voice/VoiceController.kt         # TextToSpeech + SpeechRecognizer controller
│       └── world/                           # VirtualWorldCatalog, WorldNavigationEngine, DailyScheduleCatalog
├── app/src/test/java/com/example/
│   ├── VirtualHumanAcceptanceTest.kt        # Core engine, behavior, navigation & lip-sync unit tests
│   └── ExampleRobolectricTest.kt            # Robolectric resource & config verification
├── firebase-blueprint.json                  # Firestore schema blueprint
├── firestore.rules                          # Zero-trust per-user Firestore security rules
├── firestore.test.js                        # Node/emulator security rules test suite
└── firebase.json                            # Single-database Firestore emulator config (port 8085)
```

---

## Build, Verification & Testing

### Android Build & Unit Tests
```bash
# Compile Kotlin debug sources
./gradlew :app:compileDebugKotlin

# Run local acceptance and unit tests
./gradlew :app:testDebugUnitTest --tests "com.example.VirtualHumanAcceptanceTest" --tests "com.example.ExampleUnitTest"

# Run full debug unit test suite (requires network access or cached Robolectric SDK jars)
./gradlew :app:testDebugUnitTest
```

### Firestore Security Rules Tests (with Firebase Emulator & Node.js)
```bash
# Start the Firestore emulator on port 8085
firebase emulators:start --only firestore --project demo-no-project

# Run the security rules test suite
FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
```
