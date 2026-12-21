# lunaReader

**lunaReader** es una aplicación Android nativa desarrollada en **Kotlin** y **Jetpack Compose** para leer libros **EPUB**, documentos **PDF**, cómics y manga en **CBR** (RAR4/RAR5) y **CBZ** (ZIP) almacenados localmente en el dispositivo.

---

## Características principales

### Lector de libros (EPUB)
- Motor basado en **Readium Kotlin Toolkit 3**.
- Animación de paso de página interactiva que sigue el dedo, con regulación de velocidad y opción de desactivarla.
- Temas de lectura (**Claro**, **Sepia** y **Oscuro negro puro `#000000`**) integrados con la barra de notificaciones y navegación.
- Tipografías integradas y soporte para **fuentes personalizadas (`.ttf` / `.otf`)**.
- Control de tamaño de fuente, interlineado, márgenes, alineación, guiones automáticos, brillo y bloqueo de orientación.
- **Capítulos, marcadores, frases destacadas con notas y búsqueda dentro del libro**.
- **Zoom táctil en ilustraciones** al tocar imágenes dentro de un EPUB.
- Paso de página con botones de volumen y teclas físicas de e-readers (`PAGE_UP` / `PAGE_DOWN`).

### Lector de cómics, manga y PDF
- Extracción nativa para **CBZ** (ZIP con soporte UTF-8 / ISO-8859-1), **CBR** (RAR4/RAR5 vía `libarchive`) y **PDF** (`PdfRenderer`).
- Zoom fluido con **Telephoto** y soporte para 3 modos de lectura: **Izq → Der**, **Manga (Der → Izq)** y **Vertical (Webtoon)**.
- **3 velocidades de desplazamiento** (*Lenta*, *Normal*, *Rápida*).
- **Doble página automática en horizontal** (ideal para tablets).
- **Recorte automático de márgenes blancos (*Auto-crop*)**.
- **Siguiente número automático** dentro de la misma colección/carpeta.
- Opción **Mantener pantalla encendida** e indicador de avance configurable (`% leído`, `Página`, `Páginas restantes`).

### Biblioteca, inicio y explorador
- **Inicio adaptable** a teléfonos y tablets con secciones separadas de **Libros**, **Cómics**, **Manga**, **Favoritos** (opcional), **Recién agregados** y **Recomendados**.
- **Biblioteca** con vistas independientes por categoría (**Colecciones**, **Carpetas**, **Cuadrícula**, **Lista**, **Carrusel**), tamaño de miniaturas y orden independientes, búsqueda en tiempo real y **etiquetas / estanterías personalizadas**.
- **Explorador de archivos integrado** usando Android **Storage Access Framework (SAF)**, sin permisos invasivos de almacenamiento, con sincronización y limpieza automática de archivos eliminados.
- Edición de metadatos con calificación por estrellas y búsqueda opcional en **Google Books** y **Open Library**.

### Personalización, modo E-Ink y productividad
- Temas **Automático**, **Claro**, **Oscuro**, **AMOLED** y **7 paletas de color de acento**.
- **Modo Tinta Electrónica (E-Ink):** interfaz blanco/negro puro de alto contraste, cero animaciones para evitar *ghosting*, caché de imágenes acotada con `RGB_565` y caché LRU automática.
- **Estadísticas de lectura** con racha diaria y meta configurable en minutos.
- **Respaldo y restauración local en JSON** y **exportación de frases destacadas y notas a Markdown (`.md`)**.
- Soporte de **«Abrir con lunaReader»** desde el explorador del sistema y **Widget de pantalla de inicio**.
- Disponible en **Español** e **Inglés**.

---

## Stack tecnológico

| Capa | Tecnología |
| --- | --- |
| Lenguaje y UI | Kotlin, Jetpack Compose, Material 3, Navigation Compose |
| Inyección de dependencias | Hilt + KSP |
| Persistencia | Room (SQLite) + Jetpack DataStore |
| Lector EPUB | Readium Kotlin Toolkit (`3.0.0`) |
| Lector CBR/CBZ/PDF | `libarchive-android` (`1.1.4`), `ZipInputStream`/`ZipFile`, Android `PdfRenderer` |
| Imágenes y Zoom | Coil 3 (`3.0.4`) + Telephoto (`0.14.0`) |

---

## Requisitos y compilación

- **Android mínimo:** Android 7.0 (API 24)
- **Target / Compile SDK:** Android 15 (API 35)
- **JDK:** Java 17

### Compilar APK de depuración
```bash
./gradlew assembleDebug
```
El archivo generado quedará en:
`app/build/outputs/apk/debug/app-debug.apk`

### Compilar App Bundle de producción (`.aab`)
```bash
./gradlew bundleRelease
```

---

## Estructura del proyecto

```text
app/src/main/java/com/lector/epubcomics/
├── core/
│   ├── database/        # Room (AppDatabase, Entities, DAOs)
│   ├── files/           # SAF, importador, metadatos online y respaldos JSON/MD
│   ├── model/           # Modelos de dominio
│   ├── reader/
│   │   ├── comic/       # Extractor CBR/CBZ, Auto-crop y renderizador PDF
│   │   └── epub/        # Módulo Readium, preferencias y teclas físicas
│   └── ui/              # Temas, paletas, modo E-Ink e internacionalización (ES/EN)
├── feature/
│   ├── comicreader/     # Lector de Cómics, Manga y PDF
│   ├── epubreader/      # Lector EPUB, animación de hoja y modales
│   ├── explorer/        # Explorador de archivos SAF
│   ├── library/         # Inicio, Biblioteca, Colecciones, Carpetas y Ajustes
│   └── stats/           # Estadísticas, racha y metas de lectura
└── widget/              # Widget de lectura actual para pantalla de inicio
```

---

## Privacidad y permisos

- **lunaReader** funciona 100% offline con tus archivos locales mediante SAF.
- Solo declara el permiso `INTERNET`, utilizado únicamente cuando el usuario solicita buscar metadatos/portadas en Google Books u Open Library.
- No incluye anuncios, analíticas ni rastreadores.

---

## Autor

Desarrollado por **Adrian Figueroa**.
