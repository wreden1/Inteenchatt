# inteenchatt

Standalone Android character-chat test app. It does not share code with unapp2.

## Local AI
- llama.cpp through the pinned tensai-app/llama.kt Android binding.
- Qwen3 1.7B Q4_K_M GGUF, downloaded once from Hugging Face (about 1.11 GB).
- Model runs on-device after download; chat inference does not require internet access.
- Target ABI: arm64-v8a; minimum Android 10 (API 29).

The model is stored in the app's private files directory and checked with SHA-256 before use. First download requires internet and about 1.2 GB free storage.

## Build
Initialize submodules recursively, run the llama.kt bootstrap and OpenCL setup scripts, then build with JDK 21 and Android NDK 27.2.12479018.
