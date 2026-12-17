# Jarvis (Fabric mod, Minecraft 1.21.11)

Hold **V**, say "Jarvis, what's 9 plus 10?", release. Jarvis answers out loud on your speakers (client-side only, nothing goes in chat and nobody else hears it).

## Build for 1.21.11 (no install needed): see BUILD-ON-GITHUB.txt

## Setup
1. Get an OpenAI API key (https://platform.openai.com/api-keys).
2. Build: install JDK 21, then in this folder run `gradle build`
   (or `./gradlew build` if you add the Gradle wrapper via `gradle wrapper`).
   The jar is in `build/libs/jarvis-1.0.0.jar` (not the `-sources` one).
3. Put the jar plus Fabric API in your `.minecraft/mods` folder (Fabric Loader 0.18.1+, Fabric API 0.141.3+1.21.11).
4. Launch once, then open `.minecraft/config/jarvis.json` and paste your key into `openai_api_key`
   (or set the `OPENAI_API_KEY` environment variable).

## Config (`config/jarvis.json`)
- `acknowledgement`: what Jarvis says when he hears his name (default "Yes, sir.")
- `chat_model`: default `gpt-4o-mini`
- `tts_voice`: alloy, ash, coral, echo, fable, onyx, nova, sage, shimmer
- `require_wake_word`: if true, speech must start with "Jarvis" (or "Hey Jarvis")
- `system_prompt`: Jarvis's personality

Change the key in Options > Controls > Jarvis.

## How it works
Mic (Java Sound) -> OpenAI Whisper transcription -> chat model -> OpenAI TTS -> played locally.
Each question costs a fraction of a cent. Errors show briefly above your hotbar and in the game log.
