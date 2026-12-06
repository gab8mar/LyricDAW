# LyricDAW

Estación de trabajo musical ligera, gratuita, open-source (Licencia MIT) y 100% **offline-first** enfocada en compositores, cantantes y productores para Android.  
Basada en **RFD-001** — Autor: **Gabriel Omar Parreño Delgado**.

---

## Instalación Directa en Android (1 clic)

1. Entra a **[Releases en GitHub](https://github.com/gab8mar/LyricDAW/releases/latest)**.
2. Descarga el archivo **`LyricDAW-*.apk`** directamente desde los assets de la última versión.
3. Ábrelo en tu teléfono Android (8.0+) y acepta la instalación.

---

## Funcionalidades Implementadas

- **Perfil Inicial y Roles (`OnboardingScreen`):** Selección múltiple entre **Cantante**, **Compositor** y **Productor** (uno, varios o los tres), con nombre de usuario o enlace a cuenta Google.
- **Estudios Virtuales con Aislamiento (`HomeScreen`):**
  - Crea estudios virtuales, añade colaboradores en distintos roles y mantén proyectos estrictamente separados por estudio (más espacio **Personal** fuera de estudio).
  - Lista agrupada por estudio, y menú por proyecto para **Mover de estudio**, **Copiar a estudio**, **Renombrar**, **Exportar (.zip)** o **Eliminar**.
  - Creación rápida eligiendo estudio, nombre y pista opcional (puedes empezar a escribir antes de tener pista).
- **Detector Automático de BPM y Tono (`AudioAnalyzer` en C++17):** Al importar una pista (`.mp3`, `.m4a`, `.wav`, `.aac`, `.ogg`, `.flac`), detecta BPM y tonalidad musical y alinea/segmenta automáticamente las estrofas ya escritas por ciclos musicales.
- **Estudio Interactivo (`StudioScreen`):**
  - Recuadro editable de **BPM y Tono** arriba a la derecha.
  - **Recuadro inferior de composición:** abre el teclado y escribe; cada salto de línea (`Enter`) cierra la estrofa y espera el siguiente ciclo musical debajo de la pista. Incluye dictado de voz (`SpeechRecognizer`).
  - Arrastre táctil libre o con rejilla (`1/4`, `1/8`, `Libre`), vúmetros, Mute/Solo, formas de onda y cabezal a 60 FPS.
- **Compartir / Exportar Mezcla:** Guarda en local o comparte directamente por **WhatsApp / Apps** en formato **Audio (.wav)** o **Video (.mp4) con portada/imagen personalizada**.

---

## Arquitectura Modular

```text
LyricDAW/
├── :app             # Onboarding, Estudios Virtuales, HomeScreen, StudioScreen, ShareHelper
├── :core:database   # Room v3 (UserProfile, VirtualStudio, StudioMember, Project, Track, LyricBlock)
└── :core:audio      # Motor C++17 Oboe, DSP, AudioAnalyzer, AudioImporter, OfflineWavMixer, Mp4VideoExporter
```

## Licencia

Distribuido bajo la licencia **MIT**. Consulta el archivo [`LICENSE`](LICENSE).
