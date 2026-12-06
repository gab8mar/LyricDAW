# LyricDAW

Estación de trabajo musical ligera, gratuita y 100% **offline-first** enfocada en compositores para Android.  
Basada en **RFD-001** — Autor: **Gabriel Omar Parreño Delgado**.

---

## Stack Tecnológico

- **Lenguaje UI y Lógica:** Kotlin 2.1.0 + Coroutines & StateFlow (MVI / Clean Architecture)
- **Interfaz:** Jetpack Compose + Material 3 Adaptive (`WindowSizeClass`)
- **Motor de Audio DSP:** C++17 + Google Oboe `1.9.3` (vía CMake `FetchContent`) + puente JNI
- **Persistencia:** Room (SQLite) + Kotlinx Serialization + respaldo portable `.zip` (SAF)
- **Inyección de Dependencias:** Hilt
- **SDK:** Min SDK `26` (Android 8.0) · Target/Compile SDK `35`

---

## Arquitectura Modular

```text
LyricDAW/
├── :app             # UI Jetpack Compose (HomeScreen), ViewModels MVI, DI, ciclo de vida
├── :core:database   # Room (projects, tracks, lyric_blocks), DAOs, Repositorio, backup .zip
└── :core:audio      # Motor C++17 Oboe, cadena DSP (EQ 3 bandas, Compresor, Freeverb), JNI, MusicalTimeConverter
```

---

## Requisitos de Compilación Local

- Android Studio Ladybug+ (o AGP `8.7.3`)
- JDK `17`
- Android SDK Platform `35`
- Android NDK `27.0.12077973` y CMake `3.22.1`
- `git` en el `PATH` (necesario para descargar Google Oboe con CMake `FetchContent`)

---

## Modelo de Ramas

- `main`: rama estable de lanzamientos.
- `develop`: rama principal de integración y desarrollo activo.

---

## Estado Actual (Fase 1 — Base)

- [x] Estructura multi-módulo Gradle Kotlin DSL + Version Catalog + CMake/Oboe
- [x] Capa `:core:database` completa (esquema RFD §5.2, split/merge de letras, duplicación, exportación/importación `.zip` con validación contra path traversal)
- [x] Motor nativo `:core:audio` en C++17 + Oboe (`LowLatency` + `Exclusive`), gestión de pistas lock-free estilo RCU en `onAudioReady`, cadena DSP por pista (EQ 3 bandas, Compresor, Freeverb), grabación overdub con ring buffer SPSC y compensación de latencia, vúmetros, extractor de forma de onda y `MusicalTimeConverter`
- [x] Gestor de borradores `HomeScreen` responsivo (`Compact` vs `Medium`/`Expanded`), creación (40–240 BPM, `4/4`, `3/4`, `6/8`), renombrado, duplicación, eliminación y respaldo `.zip` vía SAF
- [x] Integración de ciclo de vida (`AudioLifecycleObserver`) y permisos (`RECORD_AUDIO`)

## Hoja de Ruta (Siguientes Fases — RFD-001)

- [ ] **StudioScreen y Timeline Lírico Interactivo (RF-05):** Lienzo `Canvas` a 60–120 FPS con zoom/scroll/drag & drop, snap-to-grid, formas de onda, vúmetros en vivo, teleprompter y modal de edición/división/unión de bloques.
- [ ] **Dictado de Voz a Texto (RF-04):** Interfaz `SpeechToTextProvider` con implementación `Android SpeechRecognizer` y soporte futuro offline con `whisper.cpp`.
- [ ] **Exportación de Mezcla Final / Bounce (RF-06):** Renderizado offline de todas las pistas activas con efectos a `.wav` / `.m4a`.
- [ ] **Autoguardado Periódico (RNF-03):** Guardado transaccional en Room cada 5 segundos durante la edición.
- [ ] **Distribución (CI/CD):** Compilación automática de APK firmado en tags de release vía GitHub Releases.
