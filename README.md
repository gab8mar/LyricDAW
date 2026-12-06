# LyricDAW

Estación de trabajo musical ligera, gratuita, open-source (Licencia MIT) y 100% **offline-first** enfocada en compositores para Android.  
Basada en **RFD-001** — Autor: **Gabriel Omar Parreño Delgado**.

---

## Instalación Directa en Android (1 clic)

1. Entra a **[Releases en GitHub](https://github.com/gab8mar/LyricDAW/releases/latest)**.
2. Descarga el archivo **`LyricDAW-*.apk`** directamente desde los assets de la última versión.
3. Ábrelo en tu teléfono Android (8.0+) y acepta la instalación.

---

## Funcionalidades Implementadas

- **Gestor de Borradores (`HomeScreen`):** Creación (40–240 BPM, compás `4/4`, `3/4`, `6/8`), renombrado, duplicación, eliminación y respaldo portable en `.zip` (`project.json` + `.wav`) vía Storage Access Framework.
- **Detector Automático de BPM y Tono (`AudioAnalyzer` en C++17):** Al importar una pista de audio (`.mp3`, `.m4a`, `.wav`, `.aac`, `.ogg`, `.flac`), analiza automáticamente el tempo (BPM) y la tonalidad musical (Krumhansl-Schmuckler sobre cromagrama Goertzel) y asigna los valores al proyecto.
- **Motor Nativo C++17 + Google Oboe (`:core:audio`):** Mezcla multipista en baja latencia (`LowLatency` + `Exclusive`), cadenas DSP sin asignaciones en tiempo real (EQ 3 bandas, compresor vocal, Freeverb), grabación overdub con compensación de latencia y formas de onda.
- **Estudio y Timeline Interactivo (`StudioScreen`):**
  - Pistas con forma de onda, controles Mute/Solo y cabezal a 60 FPS con modo teleprompter.
  - **Recuadro inferior de composición:** Toca para abrir el teclado y escribir líneas que se acomodan secuencialmente en el timeline debajo de las pistas.
  - **Arrastre táctil:** Mueve cualquier bloque de letra con el dedo sobre la línea de tiempo (con ajuste a rejilla `1/4`, `1/8` o `Libre`) o tócalo para editar texto, etiqueta de sección o dividirlo.
  - **Dictado de Voz a Texto:** Botón de micrófono con `SpeechRecognizer` para transcribir directamente al timeline.

---

## Arquitectura Modular

```text
LyricDAW/
├── :app             # UI Jetpack Compose (HomeScreen, StudioScreen), SpeechRecognizer, DI
├── :core:database   # Room v2 (projects + musicalKey, tracks, lyric_blocks), backup .zip
└── :core:audio      # Motor C++17 Oboe, DSP, AudioAnalyzer (BPM/Tono), AudioImporter, JNI
```

## Requisitos de Compilación Local

- Android Studio Ladybug+ (AGP `8.7.3`)
- JDK `17`
- Android SDK Platform `35`, NDK `27.0.12077973` y CMake `3.22.1`
- `git` en el `PATH` (para `FetchContent` de Google Oboe `1.9.3`)

## Licencia

Distribuido bajo la licencia **MIT**. Consulta el archivo [`LICENSE`](LICENSE).
