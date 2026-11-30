# Punto Widgets

Widgets de matriz de puntos para Android 12 o superior, en Kotlin y sin dependencias externas.
Widgets: Hora, Fecha, Música, Auriculares y los que añadan los [plugins](PLUGINS.md).

- Cada widget tiene su propio fondo (color, foto, opacidad), acento y zona horaria.
- Los diseños se acomodan al tamaño; la app muestra cómo quedarán antes de añadirlos.

## Compilar con GitHub Actions
1. Crea un repositorio vacío en GitHub.
2. Sube el contenido de esta carpeta (incluida la carpeta oculta `.github`).
3. Pestaña **Actions** > **Compilar APK**. Si no arrancó solo, pulsa **Run workflow**.
4. Al terminar en verde, descarga el artefacto `punto-widgets-apk` (un zip con el APK).
5. Instala el APK en el teléfono y permite "instalar apps desconocidas".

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
