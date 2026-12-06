# LyricDAW

Estación de trabajo musical ligera, gratuita, open-source (Licencia MIT) y 100% **offline-first** enfocada en compositores, cantantes y productores para Android.  
Basada en **RFD-001** — Autor: **Gabriel Omar Parreño Delgado**.

---

## Instalación Directa en Android (1 clic)

1. Entra a **[Releases en GitHub](https://github.com/gab8mar/LyricDAW/releases/latest)**.
2. Descarga el archivo **`LyricDAW-*.apk`** directamente desde los assets de la última versión.
3. Ábrelo en tu teléfono Android (8.0+) y acepta la instalación.

---

## Funcionalidades Implementadas (`v0.5.0`)

- **Identidad Visual Verde Esmeralda:** Paleta moderna en verde esmeralda sobre fondo oscuro/claro de estudio e ícono adaptativo minimalista (micrófono con audífonos).
- **Perfil, Menú Lateral y Estudios Públicos / Privados (`HomeScreen`):**
  - Selección de roles (**Cantante**, **Compositor**, **Productor**), foto de perfil, usuario o enlace Google y cierre/cambio de cuenta conservando todos los proyectos locales.
  - Apartado **Estudios** en el menú lateral (ícono de domo) para crear y administrar **Estudios Públicos** (colaborativos con permisos *Editar* / *Solo escuchar*) y **Estudios Privados** (solo tú).
  - Menú **Compartir** en cada tarjeta de proyecto para enviar por WhatsApp/Apps o guardar en local como **proyecto (.zip)**, **audio (.wav)** o **video (.mp4) con imagen**.
- **Estudio Interactivo (`StudioScreen`):**
  - Barra de tiempos legible con línea vertical esmeralda arrastrable y auto-scroll siguiendo la reproducción.
  - Bloques de letra estilo FL Studio: arrastra para mover, estira/encoge desde el borde derecho y mantén presionado (o toca) para editar texto, etiqueta o dividir.
  - Pistas enumeradas por color: mantén presionado cualquier canal para volumen, paneo, **Eliminador de Ruido (85 Hz + puerta vocal)** y **Nube de Efectos de Voz**.
  - **Modo Carro / Bluetooth en vivo (`Carro/BT`):** escucha la pista por Bluetooth en tu carro o audífonos mientras grabas tu voz encima con cancelación de eco y reductor de ruido.
  - Botón **`+ Añadir`** con **Pista de audio** (auto BPM y tono), **Nube SFX**, **Nube de Efectos de Voz**, **Grabación de voz** y **Texto**, más dictado de voz con `SpeechRecognizer`.

## Licencia

Distribuido bajo la licencia **MIT**. Consulta el archivo [`LICENSE`](LICENSE).
