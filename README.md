# maud

Android all-day voice recorder with chunked capture, AssemblyAI transcription + speaker diarization, and Gemini 3.1 Flash-Lite summaries.

## What’s in this repo

| Path | Purpose |
|------|---------|
| `android/` | Native Kotlin / Jetpack Compose app (API 26+) |
| `server/` | Railway API proxy — keeps AssemblyAI + Gemini keys off-device |

## Architecture (v1 path)

1. Foreground recording service writes ~50s AAC/M4A chunks
2. On-device silence gate (`MediaRecorder.getMaxAmplitude`) skips near-silent chunks — AssemblyAI bills full uploaded duration, so this cuts cost on all-day recordings with almost no CPU overhead
3. WorkManager uploads speechy chunks to `POST /v1/transcribe`
4. Server calls AssemblyAI Universal + speaker diarization
5. When a session finishes and chunks are done, `POST /v1/summarize` runs Gemini `gemini-3.1-flash-lite`
6. Room stores recordings, segments, and summaries locally

Firebase sync is intentionally deferred.

## Server

```bash
cd server
cp .env.example .env   # fill ASSEMBLYAI_API_KEY + GEMINI_API_KEY locally only
npm install
npm start
```

Endpoints:

- `GET /health`
- `POST /v1/transcribe` multipart field `audio`
- `POST /v1/summarize` JSON `{ "transcript": "..." }`

## Android

```bash
cd android
./gradlew :app:assembleDebug
```

APK: `android/app/build/outputs/apk/debug/app-debug.apk`

Set the Railway API URL at build time:

```bash
./gradlew :app:assembleDebug -Pmaud.apiBaseUrl=https://api-production-f7e8.up.railway.app
```

Emulator default is `http://10.0.2.2:3000`.

## Secrets

Never commit API keys. Set them as Railway variables:

- `ASSEMBLYAI_API_KEY`
- `GEMINI_API_KEY`
