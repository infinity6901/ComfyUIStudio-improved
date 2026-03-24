# ComfyUI Studio — Native Android App

A fully native Android frontend for ComfyUI, built with Jetpack Compose + Kotlin.
No WebView. No HTML. 100% native Compose UI.

## Requirements
- Android Studio Ladybug (2024.2.1) or newer
- Android SDK 35
- Kotlin 2.0
- Minimum Android 8.0 (API 26)

## How to Build
1. Open Android Studio → File → Open → select this `ComfyNative/` folder
2. Let Gradle sync (it downloads all dependencies automatically)
3. Build → Generate Signed Bundle/APK → APK → debug
4. Or press ▶ Run

## Architecture
```
Native Kotlin/Compose — no WebView, no HTML

Jetpack Compose       → All UI
ViewModel + StateFlow → State management  
Room                  → Gallery persistence (SQLite)
DataStore Preferences → Settings persistence
OkHttp                → HTTP API + WebSocket
Coil                  → Image loading/caching
Gson                  → JSON serialization
```

## Features
- **15 Pipelines**: txt2img, img2img, upscale, video, depth, animation, bg remove, animatediff, SDXL, SD3, Flux, Lumina2, Z-Turbo, Qwen Edit, Qwen t2i
- **3 Workflow Modes**: AUTO (build from settings), JSON (load API-format file), LIVE (use open workflow)
- **Model Management**: Fetch checkpoints, VAE, TE/CLIP, GGUF/UNET, LoRA, ControlNet, upscale models
- **Multi-LoRA stack** with per-lora strength sliders
- **Real-time progress** via WebSocket (falls back to HTTP polling)
- **Gallery** with search, filter by model/date, batch select/delete, image details
- **Feed** — live stream of generated images
- **Presets** — save/load full generation configs
- **Prompt history** — last 30 prompts
- **Image upload** for img2img/inpaint/Qwen edit (uploads via `/upload/image`)
- **Dark/light theme** matching original ComfyUI Studio design

## Connecting to ComfyUI
Start ComfyUI with `--listen 0.0.0.0`:
```
python main.py --listen 0.0.0.0 --port 8188
```
Then set the URL in the app's Settings tab to your PC's local IP:
`http://192.168.1.100:8188`

## Project Structure
```
app/src/main/java/com/comfyui/studio/
├── MainActivity.kt           ← Entry point, navigation shell
├── data/
│   ├── api/ComfyApi.kt       ← HTTP client (ping, queue, models, upload)
│   ├── api/WsManager.kt      ← WebSocket real-time progress
│   ├── db/AppDatabase.kt     ← Room DB for gallery
│   ├── model/Models.kt       ← All data models & enums
│   └── prefs/AppPrefs.kt     ← DataStore preferences
├── ui/
│   ├── theme/Theme.kt        ← Colors matching HTML CSS tokens
│   ├── components/Common.kt  ← Reusable Compose components
│   └── screens/
│       ├── GenerateScreen.kt ← Main generation UI
│       ├── GalleryScreen.kt  ← Image gallery
│       └── OtherScreens.kt   ← Feed, Presets, Settings
├── viewmodel/MainViewModel.kt ← Full app state + business logic
└── workflow/WorkflowBuilders.kt ← All 15 pipeline workflow builders
```
