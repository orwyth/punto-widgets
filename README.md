<div align="center">

# Punto

**Widgets de matriz de puntos para Android, hechos a tu manera.**

[![Compilar APK](https://github.com/orwyth/punto-widgets/actions/workflows/apk.yml/badge.svg)](https://github.com/orwyth/punto-widgets/actions/workflows/apk.yml)
![Android 12+](https://img.shields.io/badge/Android-12%2B-3ddc84)
![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7f52ff)
![Sin Internet](https://img.shields.io/badge/Internet-no%20lo%20pide-d71921)

<img src="docs/capturas/portada.png" alt="Punto: galería de widgets, editor de colores, widgets en la pantalla de inicio y diseñador de iconos" width="100%">

</div>

Punto es una app ligera (poco más de 1 MB) con widgets pintados con puntos, con una estética inspirada en
[dotline-widgets](https://github.com/oceansde012/dotline-widgets). Cada widget tiene su propio fondo, colores,
bordes y tamaño, y se puede ampliar con plugins escritos en JavaScript. No pide permiso de Internet.

## Qué incluye

| Widget | Qué muestra |
|---|---|
| **Hora** | Reloj en puntos, en cualquier zona horaria (cientos de ciudades, buscables por nombre) |
| **Fecha** | El día y el mes enteros en puntos |
| **Música** | Lo que suena en otra app, con controles |
| **Auriculares** | Nombre y batería de los auriculares conectados |
| **Imagen** | Una foto tuya en matriz de puntos o normal |
| **Plugins** | Los que importes o crees tú |

Además: iconos de apps en puntos, fuentes propias y animaciones que puedes apagar.

## Capturas

<table>
  <tr>
    <td align="center"><img src="docs/capturas/pestana-0.png" width="220"><br><sub><b>Galería</b><br>elige un widget</sub></td>
    <td align="center"><img src="docs/capturas/editor-CLOCK.png" width="220"><br><sub><b>Editor</b><br>vista previa en cada tamaño</sub></td>
    <td align="center"><img src="docs/capturas/editor-CLOCK-Colores.png" width="220"><br><sub><b>Colores</b><br>fondo, degradado y opacidad</sub></td>
    <td align="center"><img src="docs/capturas/selector-paleta.png" width="220"><br><sub><b>Selector de color</b><br>cualquier color</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/capturas/editor-IMAGE.png" width="220"><br><sub><b>Widget Imagen</b><br>puntos o normal</sub></td>
    <td align="center"><img src="docs/capturas/iconos-diseno.png" width="220"><br><sub><b>Iconos de apps</b><br>acceso directo en puntos</sub></td>
    <td align="center"><img src="docs/capturas/codigo.png" width="220"><br><sub><b>Plugins con código</b><br>editor y prueba</sub></td>
    <td align="center"><img src="docs/capturas/tamanos-final.png" width="220"><br><sub><b>Todos los tamaños</b><br>de un vistazo</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/capturas/inicio.png" width="220"><br><sub><b>En la pantalla de inicio</b></sub></td>
    <td align="center"><img src="docs/capturas/plugins.png" width="220"><br><sub><b>Plugins</b><br>con permisos</sub></td>
    <td align="center"><img src="docs/capturas/pestana-3.png" width="220"><br><sub><b>Ajustes</b><br>permisos, fuentes y animaciones</sub></td>
    <td align="center"><img src="docs/capturas/creditos.png" width="220"><br><sub><b>Créditos</b></sub></td>
  </tr>
</table>

> Las capturas las genera automáticamente la prueba en un teléfono virtual, así que siempre muestran la última versión.

## Características

- **Personalización por widget:** fondo (color, degradado o foto), borde, opacidad, esquinas, colores de texto y
  acento, contenedor interior, zona horaria y fuente de los textos. Hay temas, combinación al azar y selector de
  cualquier color.
- **Se adapta al tamaño:** cada diseño se acomoda al espacio y puedes forzar otra distribución. El editor muestra
  cómo quedará en 2×1, 2×2, 4×1, 4×2, alto y 1×1.
- **Widget Imagen:** foto de tu galería en puntos (con detalle, colores originales e invertir) o normal; girar,
  voltear, recortar, esquinas y opacidad propias.
- **Iconos de apps:** crea un acceso directo a cualquier app con su icono convertido a puntos.
- **Plugins:** en JavaScript (con editor, prueba en todos los tamaños y fondo propio) o en JSON. Piden permisos que
  la persona aprueba y puede retirar: batería, música, auriculares, calendario, almacenamiento y memoria,
  notificaciones (solo cuántas) y pasos.
- **Fuentes propias:** importa archivos `.ttf` u `.otf` para los textos normales.
- **Animaciones nativas:** completas, sutiles o ninguna; también respeta el ajuste del teléfono.
- **Privado:** sin Internet, sin cuentas y sin analíticas. La foto del widget Imagen y tus fuentes se guardan solo en
  la app.

## Instalar

1. Abre la pestaña [**Actions**](https://github.com/orwyth/punto-widgets/actions/workflows/apk.yml) y entra en la
   última ejecución en verde de **Compilar APK**.
2. Descarga el artefacto `punto-widgets-apk` (un zip con el APK).
3. Instala el APK en el teléfono y permite "instalar apps desconocidas" cuando lo pida.
4. Mantén pulsada la pantalla de inicio, elige **Widgets** y busca **Punto**; o abre la app y toca **Añadir a inicio**.

Requiere Android 12 o superior.

## Crear plugins

Los plugins se instalan desde **Plugins > Importar archivo** o se escriben en la propia app (**Plugins > Crear con
código**). Hay un tutorial paso a paso en [PLUGINS.md](PLUGINS.md), un ejemplo avanzado en
[`ejemplos/silver-time.js`](ejemplos/silver-time.js) y una ficha de la API para pedírselo a una IA: botón **Copiar
guía para IA** (es [esta ficha](app/src/main/assets/guia-ia.md)).

## Compilar con GitHub Actions

La app se compila solo en GitHub Actions; no hace falta instalar nada en tu computadora.

1. Haz un *fork* o crea un repositorio y sube el contenido de este (incluida la carpeta oculta `.github`).
2. Pestaña **Actions** > **Compilar APK**. Si no arrancó solo, pulsa **Run workflow**.
3. Al terminar en verde, descarga el artefacto `punto-widgets-apk`.

El flujo hace tres cosas: **compila** el APK, ejecuta las **pruebas del motor** de plugins (con Rhino, sobre todos
los ejemplos de las guías) y abre la app en un **teléfono virtual** que recorre las pantallas, instala un plugin y
añade widgets. Esa última deja las capturas en el artefacto `capturas`.

### Firma (recomendado para poder actualizar)

Sin firma propia, cada compilación usa una clave temporal distinta: hay que **desinstalar la versión anterior**
antes de instalar la nueva. Para evitarlo, crea una clave una sola vez:

    keytool -genkeypair -v -keystore release.jks -alias punto -keyalg RSA -keysize 2048 -validity 10000
    base64 -w0 release.jks

Y guarda en *Settings > Secrets and variables > Actions*: `SIGNING_KEYSTORE_B64` (la salida de `base64`, en una sola
línea), `SIGNING_PASSWORD` y `SIGNING_ALIAS` (`punto`). No subas el archivo `.jks` al repositorio y guarda una copia
en un lugar seguro: si lo pierdes, no podrás actualizar sobre lo instalado. La compilación dice en sus anotaciones
si firmó con tu clave.

### Actualizar las capturas del README

En **Actions > Compilar APK > Run workflow** (rama `main`) se ejecuta una tarea extra que guarda las capturas de la
última prueba en `docs/capturas`. Solo corre a mano para no llenar el historial de imágenes.

## Notas

- **Música** no reproduce: muestra y controla lo que suena en otra app. Requiere acceso a notificaciones (la app no
  lee su contenido).
- **Auriculares:** Android no tiene API pública para su batería. Según el equipo se verá un porcentaje general,
  izquierda/derecha/estuche o ningún dato.
- **Calendario** y **pasos** piden además un permiso de Android, que se activa en **Ajustes**. Los pasos cuentan
  desde que se activa el permiso.
- **Iconos de apps:** el icono original sigue instalado (Android no permite cambiar el de otra app); el acceso
  directo nuevo lo sustituye en tu pantalla de inicio. Algunos launchers añaden una insignia de Punto en la
  esquina; hay un método alternativo que la evita, pero no todos lo aceptan.
- **Pantalla de bloqueo:** que un widget aparezca allí lo decide el fabricante y la versión de Android, no la app.

## Créditos

Proyecto de [Syllkom](https://github.com/Syllkom) y [Orwyth](https://github.com/Orwyth), inspirado en la estética de
[dotline-widgets](https://github.com/oceansde012/dotline-widgets) (MIT, © 2026 oceansde012). Reutiliza su dibujo de
auriculares y su tabla de glifos: ver [THIRD_PARTY.md](THIRD_PARTY.md). El motor de plugins usa
[Rhino](https://github.com/mozilla/rhino) (MPL 2.0).
