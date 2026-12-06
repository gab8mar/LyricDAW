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

- **Perfil Inicial, Menú Lateral y Cambio de Cuenta:**
  - Selección múltiple entre **Cantante**, **Compositor** y **Productor**, con nombre de usuario o enlace a cuenta Google.
  - Menú lateral desplegable (`Drawer`) para ver/editar foto de perfil, nombre, roles, importar respaldos `.zip` o cerrar sesión/cambiar cuenta conservando todos tus proyectos locales.
- **Estudios Virtuales con Aislamiento (`HomeScreen`):**
  - Botón `+ Estudio` para crear estudios virtuales y botón dedicado para **invitar colaboradores** con distintos puestos.
  - Proyectos separados por estudio (+ espacio **Personal** fuera de estudio), con opciones para **Mover**, **Copiar**, **Renombrar**, **Exportar (.zip)** o **Eliminar**.
  - Creación rápida eligiendo estudio, nombre y pista opcional (puedes empezar a escribir antes de tener pista).
- **Estudio Interactivo (`StudioScreen`):**
  - Canales enumerados (`#1`, `#2`, `#3`...) y resaltados por color único con forma de onda.
  - Botón **`+ Añadir`** para elegir entre **Pista de audio**, **Nube de Efectos de Sonido (SFX)** integrada offline, **Grabación de voz** o **Texto / Estrofa**.
  - **Detector Automático de BPM y Tono (`AudioAnalyzer` en C++17):** segmenta automáticamente tus estrofas al importar pista y permite edición manual en la píldora superior derecha (`BPM · Tono`).
  - **Recuadro inferior de composición:** cada salto de línea (`Enter`) cierra la estrofa y espera al siguiente ciclo. Dictado de voz con `SpeechRecognizer` (`<queries>` Android 11+ y respaldo por diálogo del sistema).
- **Compartir / Exportar Mezcla:** Guarda en local o comparte directamente por **WhatsApp / Apps** en **Audio (.wav)** o **Video (.mp4) con portada/imagen personalizada**.

## Licencia

Distribuido bajo la licencia **MIT**. Consulta el archivo [`LICENSE`](LICENSE).
