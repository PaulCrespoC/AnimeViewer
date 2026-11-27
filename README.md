# AnimeViewer 📺

App de **Android TV** gratuita y de código abierto para ver anime en español, pensada para usarse **solo con el control remoto** (D-pad). Funciona incluso en televisores de gama baja.

> **Descarga directa:** ve a [Releases](../../releases/latest) y baja el archivo `AnimeViewer-vX.Y.apk`.

---

## ✨ Funciones

- **Inicio**: continuar viendo, recién agregados, top de la semana, en emisión, donghuas.
- **Directorio** completo con filtros.
- **Búsqueda** con historial de búsquedas recientes y coincidencias entre proveedores.
- **Horario** semanal de estrenos.
- **Mi lista**: guarda animes para encontrarlos rápido.
- **Progreso de visualización**: retoma donde lo dejaste y marca episodios como vistos.
- **Reproductor** basado en ExoPlayer (Media3) con varios servidores, reintento y "siguiente episodio".
- **Varias fuentes** de contenido (AnimeFLV, JKAnime) y URL base configurable en Ajustes.
- Gestión de caché desde Ajustes.

## 📥 Instalación en tu TV

El APK está firmado y listo para instalar. Requiere **Android 10 (API 29) o superior**.

### Opción A: app *Downloader* (la más fácil)
1. En tu TV instala **Downloader** (by AFTVnews) desde Google Play.
2. Ajustes de la TV → Seguridad → permite **instalar apps de fuentes desconocidas** para Downloader.
3. Abre Downloader y escribe la URL del APK que aparece en la página de [Releases](../../releases/latest).
4. Instala y abre **AnimeViewer** desde el launcher.

### Opción B: ADB desde tu PC
```bash
adb connect <IP-de-tu-TV>:5555
adb install -r AnimeViewer-v1.0.apk
```

### Opción C: USB / Send Files to TV
Copia el APK a un USB o envíalo con *Send Files to TV* y ábrelo con un explorador de archivos.

> Las actualizaciones se instalan encima de la versión anterior sin perder tu lista ni tu progreso.

## 🛠️ Compilar desde el código

Requisitos: Android Studio (o JDK 17+) y Android SDK 36.

```bash
git clone https://github.com/PaulCrespoC/AnimeViewer.git
cd AnimeViewer
./gradlew assembleRelease
# APK en app/build/outputs/apk/release/
```

Sin configuración extra el release se firma con la **clave debug**. Para firmar con tu propia clave crea `keystore.properties` en la raíz (está en `.gitignore`, nunca se sube):

```properties
ANIMEVIEWER_STORE_FILE=app/mi-clave.keystore
ANIMEVIEWER_STORE_PASSWORD=...
ANIMEVIEWER_KEY_ALIAS=...
ANIMEVIEWER_KEY_PASSWORD=...
```

### Stack
Kotlin · Jetpack Compose for TV (`androidx.tv`) · Media3 ExoPlayer · OkHttp · Jsoup · Coil · kotlinx.serialization

## 🤖 Cómo se hizo

Este proyecto es un experimento de desarrollo asistido por IA:

1. **Primera versión** creada con **DeepSeek V4.1 Flash**.
2. **Refinada y pulida** con **Claude Opus 5.5** (Anthropic): arreglos de navegación con D-pad, reproductor, rendimiento en TVs de gama baja, seguridad del repo y empaquetado.

## ⚠️ Aviso legal

AnimeViewer **no aloja, sube ni distribuye ningún contenido**. Es solo un cliente que muestra información pública de sitios de terceros, igual que un navegador. Todos los derechos de las series pertenecen a sus respectivos dueños. El uso de la app es responsabilidad de cada usuario según las leyes de su país. Si te gusta un anime, apoya a sus creadores por los canales oficiales.

Este proyecto no está afiliado a ninguno de los sitios que consulta.

## 📄 Licencia

Código bajo licencia [MIT](LICENSE). Las fuentes Manrope y Outfit se distribuyen bajo la SIL Open Font License (ver `app/src/main/assets/licenses/`).

¿Encontraste un bug o una fuente dejó de funcionar? Abre un [issue](../../issues). ¡Los PR son bienvenidos!
