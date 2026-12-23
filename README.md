# Punto Widgets

Widgets de matriz de puntos para Android 12 o superior, en Kotlin. La única librería externa es Rhino,
el motor de JavaScript de los plugins.
Widgets: Hora, Fecha, Música, Auriculares, Imagen y los que añadan los [plugins](PLUGINS.md).

- Cada widget tiene su propio fondo (color, degradado, foto, opacidad), borde, esquinas, colores de texto
  y acento, contenedor interior y zona horaria. Hay temas, combinación al azar y selector de cualquier color.
- Los diseños se acomodan al tamaño o se puede forzar una distribución; la app muestra cómo quedarán.
- Fuentes propias: añade archivos .ttf u .otf desde el editor y elige cuál usar en los textos normales de cada widget.
- Widget **Imagen**: una foto de tu galería en matriz de puntos (detalle, colores originales, invertir) o normal.
- Plugins en JavaScript (editor incluido, prueba en todos los tamaños y fondo propio) o en JSON, con permisos.
- Animaciones propias (nativas, sin librerías): títulos que se encienden punto por punto, transiciones entre
  pantallas y pestañas, interruptores y deslizadores con movimiento. En **Ajustes > Animaciones** pueden ser
  completas, sutiles o ninguna; también se respeta el ajuste del teléfono.
- Ficha de la API para pedir plugins a una IA: botón **Copiar guía para IA**.

## Compilar con GitHub Actions
1. Crea un repositorio vacío en GitHub.
2. Sube el contenido de esta carpeta (incluida la carpeta oculta `.github`).
3. Pestaña **Actions** > **Compilar APK**. Si no arrancó solo, pulsa **Run workflow**.
4. Al terminar en verde, descarga el artefacto `punto-widgets-apk` (un zip con el APK).
5. Instala el APK en el teléfono y permite "instalar apps desconocidas".

Tras compilar, la tarea **Prueba en teléfono virtual** abre las pantallas, instala un plugin y añade widgets
en un emulador; deja capturas en el artefacto `capturas`. **Pruebas del motor** ejecuta con Rhino todos los
ejemplos de las guías (`gradle testReleaseUnitTest`).

## Firma (recomendado para poder actualizar)
Sin firma propia, cada compilación usa una clave temporal distinta: hay que **desinstalar la versión
anterior** antes de instalar la nueva. Para evitarlo, crea una clave una sola vez:

    keytool -genkeypair -v -keystore release.jks -alias punto -keyalg RSA -keysize 2048 -validity 10000
    base64 -w0 release.jks

Y guarda en Settings > Secrets and variables > Actions: `SIGNING_KEYSTORE_B64`, `SIGNING_PASSWORD`
y `SIGNING_ALIAS` (`punto`). No subas el archivo `.jks` al repositorio.

## Notas
- **Música** no reproduce: muestra y controla lo que suena en otra app. Requiere acceso a notificaciones
  (la app no lee el contenido de las notificaciones).
- **Auriculares**: Android no tiene API pública para su batería. Según el equipo se verá un porcentaje
  general, izquierda/derecha/estuche o ningún dato.
- La app no pide permiso de Internet.

## Créditos
Proyecto propio inspirado en la estética de
[dotline-widgets](https://github.com/oceansde012/dotline-widgets) (MIT, © 2026 oceansde012).
Reutiliza su dibujo de auriculares y su tabla de glifos: ver [THIRD_PARTY.md](THIRD_PARTY.md).
