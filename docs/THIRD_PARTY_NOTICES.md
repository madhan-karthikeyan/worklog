# Third-party components

Worklog uses Kotlin, Kotlin coroutines/serialization, Compose Multiplatform, and AndroidX Room/SQLite/lifecycle/navigation libraries. Their published artifacts retain upstream license notices. The Linux distribution includes the JRE's own `legal/` notices.

The native runtime is llama.cpp at commit `074f1f3f730c1d17f34645d62c1859c74bedbdd8`. Its MIT license is copied alongside the packaged application. The pinned upstream source includes its ggml/vendor notices; consult those files when changing native build options or redistributing additional components.

The optional, separately downloaded Qwen2.5 1.5B Instruct GGUF model comes from `Qwen/Qwen2.5-1.5B-Instruct-GGUF` revision `91cad51170dc346986eccefdc2dd33a9da36ead9`. The download script preserves its upstream Apache 2.0 license in `models/LICENSE.Qwen.txt` and verifies the selected file hash. The model is not part of the APK or desktop archive.

- [Kotlin license](https://github.com/JetBrains/kotlin/blob/master/license/LICENSE.txt)
- [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform/blob/master/LICENSE.txt)
- [AndroidX license](https://android.googlesource.com/platform/frameworks/support/+/androidx-main/LICENSE.txt)
- [llama.cpp pinned license](https://github.com/ggml-org/llama.cpp/blob/074f1f3f730c1d17f34645d62c1859c74bedbdd8/LICENSE)
- [Selected model and license](https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/tree/91cad51170dc346986eccefdc2dd33a9da36ead9)
