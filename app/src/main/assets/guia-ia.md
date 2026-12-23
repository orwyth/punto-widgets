# Ficha para escribir plugins de Punto (para asistentes de IA)

Vas a escribir un **widget de Android** para la app **Punto**. Es un único archivo JavaScript.
Esta ficha es la API **completa**: si algo no aparece aquí, **no existe**. No inventes métodos, opciones,
datos ni permisos. No es un navegador ni Node: no hay `document`, `window`, `canvas`, CSS, imágenes,
fuentes externas, red, archivos, `setTimeout` ni módulos.

Antes de escribir, si la persona no lo dijo, pregúntale: qué debe mostrar, en qué tamaños lo usará,
y si los colores son fijos o deben seguir los que ella elija en la app. Responde con el archivo completo.

## 1. Estructura

```js
export default {
    id: 'autor.nombre-del-widget',
    name: 'Nombre del widget',
    author: 'Autor',
    version: 1,
    description: 'Una frase corta',
    permissions: [],
    tap: 'reloj',
    layouts: [],
    background: 'app',

    script: (w, data, theme) => {
        w.dots(data.hora + ':' + data.minuto, 14, 14, w.width - 28, w.height - 28, { align: 'center' });
    }
}
```

| Campo | Regla |
|---|---|
| `id` | obligatorio; 3 a 60 caracteres: minúsculas, números, `.` `-` `_`; empieza con letra o número |
| `name` | obligatorio, hasta 40 caracteres |
| `author` | opcional, hasta 40 |
| `version` | opcional, número |
| `description` | opcional, hasta 160 |
| `permissions` | lista con ninguno, alguno o todos: `'bateria'`, `'musica'`, `'auriculares'`, `'calendario'`, `'almacenamiento'`, `'notificaciones'`, `'pasos'` |
| `tap` | al tocar abre: `'nada'`, `'reloj'`, `'calendario'`, `'bluetooth'`, `'bateria'` |
| `layouts` | hasta 6 nombres de distribuciones que la persona puede forzar (hasta 18 letras cada uno) |
| `background` | `'app'` (la app pinta el fondo y el borde) o `'plugin'` (los pintas tú) |
| `script` | obligatorio: `(w, data, theme) => { ... }`. No devuelve nada: dibuja llamando a `w` |

`export default` aparece una sola vez, al inicio de una línea. Antes puedes declarar funciones y variables
propias. No hay `import` ni otros `export`.

## 2. El lienzo `w`

Medidas en **dp**, origen arriba a la izquierda, `y` crece hacia abajo. Lo que se sale se recorta.

| Propiedad | Contenido |
|---|---|
| `w.width`, `w.height` | tamaño actual. **Nunca supongas un tamaño fijo** |
| `w.layout` | `0` = automático; `1`, `2`... = posición elegida de `layouts` |
| `w.radius` | redondeo de las esquinas del widget |
| `w.ownBackground` | `true` si ahora mismo tu plugin pinta el fondo |

| Método | Opciones (todas opcionales) |
|---|---|
| `w.rect(x, y, ancho, alto, op)` | `color`, `radius`, `stroke: true` (solo contorno), `width` (grosor) |
| `w.circle(x, y, r, op)` | `color`, `stroke`, `width` |
| `w.line(x1, y1, x2, y2, op)` | `color`, `width` |
| `w.arc(x, y, r, inicio, barrido, op)` | solo trazo; grados, 0 = derecha, sentido horario; `color`, `width` |
| `w.path([[x, y], ...], op)` | `color`, `width`, `close`, `fill`; de 2 a 500 puntos, solo rectas |
| `w.gradient(x, y, ancho, alto, [c1, c2, ...], op)` | de 2 a 8 colores; `direction`: `'vertical'`, `'horizontal'`, `'diagonal'`; `radius` |
| `w.text(texto, x, y, op)` | `y` es la **línea base**; `size` (14), `color`, `align`, `bold`, `font`, `maxWidth`, `fit` |
| `w.dots(texto, x, y, ancho, alto, op)` | texto en matriz de puntos dentro de una caja; `color`, `align` |
| `w.matrix(filas, x, y, ancho, alto, op)` | dibujo propio: lista de textos, `#` = encendido; `color`, `off`, `colors: { r: '#FF0000' }` por carácter; máximo 48×48 |
| `w.ring(x, y, r, porcentaje, op)` | anillo de puntos de 0 a 100; `count` (36; 4 a 120), `size` (radio de cada punto), `color`, `off`, `accent` (color del último punto encendido) |
| `w.earbuds(x, y, ancho, alto, op)` | dibujo de auriculares; `style`: 0 tallo, 1 redondos, 2 diadema; `connected` |
| `w.fill(color o lista, op)` | **solo con `background: 'plugin'`**: fondo de todo el widget; `direction` como en `gradient` |
| `w.border(color o lista, op)` | **solo con `background: 'plugin'`**: borde que sigue las esquinas; `width` (1), `direction` |
| `w.measure(texto, op)` | devuelve el **ancho** en dp que tendrá ese texto; `size`, `font`, `bold` iguales que en `text` |

- `align`: `'left'` (por defecto), `'center'`, `'right'`. En `text` se refiere al punto `x`; en `dots`, a la caja.
- `font`: `'mono'`, `'sans'`, `'serif'` o el nombre de una fuente que la persona haya añadido (por ejemplo `'Mi Fuente'`; si no existe se usa la predeterminada). Si no indicas `font`, se usa la que la persona eligió para ese widget. No dependas de fuentes propias: pueden no estar instaladas.
- `maxWidth`: si el texto no cabe, se corta con `…`. Con `fit: true` primero se encoge (hasta la mitad).
- Un texto es una sola línea: no hay saltos de línea automáticos.

### `w.dots`
Caracteres disponibles: `A-Z`, `Ñ`, `0-9`, espacio y `: . , - + % ° / ! ? ( ) ' _ = ·`.
Las minúsculas y tildes se convierten solas; cualquier otro carácter (emojis, `⚡`) **no se dibuja**.
Máximo 40 caracteres. Cada carácter mide 7 puntos de alto y se escala para caber en la caja.
Ancho en puntos de cada carácter: `: . , ! ' ·` miden 2; `- ° ( )` y el espacio, 4; los demás, 6. Al total se le resta 1
(`"20:47"` ocupa 25 × 7, o sea unas 3.6 veces más ancho que alto).

## 3. Colores

Solo texto en formato `'#RGB'`, `'#RRGGBB'` o `'#AARRGGBB'`. **La transparencia va primero**
(`'#80FFFFFF'` es blanco al 50 %). No existen nombres (`'red'`), `rgb()` ni `rgba()`. Un color mal escrito
se ignora sin avisar.

`theme` contiene lo que la persona eligió en la app: `theme.fg` (texto), `theme.dim` (texto tenue),
`theme.off` (puntos apagados), `theme.accent` (detalle), `theme.bg` (fondo elegido), `theme.plate` (placas).
Si no indicas `color`, se usa `theme.fg`.

## 4. Fondo

- `background: 'app'`: la app ya pintó el fondo y el borde. **No dibujes tu propio panel o marco encima**
  (se verían dos fondos). Usa los colores de `theme`.
- `background: 'plugin'`: la app no pinta nada. Usa `w.fill` (ocupa todo el widget y respeta sus esquinas)
  y, si quieres, `w.border`. Si no llamas a `w.fill`, el widget queda transparente.
  No dejes un margen alrededor del fondo. Si tus colores de fondo son fijos, usa también colores fijos
  para el texto. La persona puede apagar tu fondo: entonces `w.ownBackground` es `false`, `fill` y `border`
  no hacen nada y conviene usar los colores de `theme`.

## 5. Datos (`data`)

| Permiso | Dato | Tipo y ejemplo |
|---|---|---|
| ninguno | `hora`, `minuto` | texto de dos cifras: `'08'`, `'05'` (respeta 12/24 h) |
| ninguno | `ampm` | `'AM'` o `'PM'` |
| ninguno | `dia`, `mes` | texto de dos cifras: `'01'`, `'12'` |
| ninguno | `diaDelMes`, `año`, `diasDelMes` | número |
| ninguno | `diaDelAño`, `diasDelAño`, `semana` | número |
| ninguno | `porcentajeDia`, `porcentajeAño` | número de 0 a 100 |
| ninguno | `diaSemana`, `diaSemanaCorto` | mayúsculas: `'MIÉRCOLES'`, `'MIÉ'` |
| ninguno | `mesNombre`, `mesCorto` | mayúsculas: `'DICIEMBRE'`, `'DIC'` |
| ninguno | `ciudad` | ciudad de la zona horaria elegida: `'Lima'` |
| `bateria` | `bateria` | número de 0 a 100 |
| `bateria` | `cargando` | `'⚡'` si carga, `''` si no |
| `musica` | `cancion`, `artista` | texto |
| `musica` | `progresoMusica` | número de 0 a 100 |
| `auriculares` | `audifonos` | nombre en mayúsculas |
| `auriculares` | `audifonosBateria` | número de 0 a 100 |
| `calendario` | `evento` | título del próximo evento (hasta 40 letras) |
| `calendario` | `eventoHora` | `'15:30'`, `'3:30 PM'` o `'TODO EL DÍA'` |
| `calendario` | `eventoDia` | `'HOY'`, `'MAÑANA'` o día corto: `'VIE'` |
| `calendario` | `eventosHoy` | número de eventos que quedan hoy |
| `almacenamiento` | `almacenamientoLibre`, `memoriaLibre` | texto con un decimal, en GB: `'48.2'` |
| `almacenamiento` | `almacenamientoTotal` | texto, en GB: `'128'` |
| `almacenamiento` | `almacenamientoUso`, `memoriaUso` | número de 0 a 100 |
| `notificaciones` | `notificaciones` | número de notificaciones sin leer (nunca su contenido) |
| `pasos` | `pasos` | número de pasos de hoy (cuenta desde que se activó el permiso) |

Un dato sin permiso o no disponible (nada sonando, sin auriculares) llega como `undefined`: **siempre**
prevé ese caso. `calendario` y `pasos` además necesitan el permiso de Android (la persona lo activa en Ajustes). No hay segundos, clima ni ningún otro dato.
El widget se redibuja cada minuto y cuando cambian los datos (con música, cada 5 segundos): no hay animación.

## 6. JavaScript admitido

Usa estilo sencillo: `var` o `let`, funciones, funciones flecha, plantillas `` `${x}` ``, arreglos, objetos,
`for`, `for...of`, desestructuración, `Math`, `JSON`, `Array.map/filter/forEach/find/includes`, `padStart`.

**No uses:** `class`, `async`/`await`, `import`, operador `...` (spread), valores por defecto en parámetros,
`?.`, `??`, `const` dentro de bucles (este motor no le crea un valor nuevo en cada vuelta: usa `var` o `let`).
Para dos cifras: `('0' + n).slice(-2)`.

## 7. Límites

- Archivo de 64 KB como máximo.
- 1500 órdenes de dibujo por ejecución.
- El código debe terminar en menos de **0,7 segundos**.
- Textos de 200 caracteres como máximo.

## 8. Depurar

`console.log(...)`, `console.warn(...)` y `console.error(...)` aparecen en el editor de la app
(**Plugins > Crear con código > Probar**). Los errores muestran el número de línea.

## 9. Adaptarse al tamaño

Los tamaños cambian según el teléfono. Referencias en dp: 1×1 80×80, 2×1 170×80, 2×2 170×170,
4×1 340×80, 4×2 340×170, alto 110×220. Decide por proporción:

```js
var W = w.width, H = w.height;
var pad = Math.max(8, Math.min(14, H * 0.12), w.radius * 0.3);  // que las esquinas no corten nada
var tiny = W < 130 && H < 130;          // 1×1: un solo dato
var strip = !tiny && H < 110;           // 2×1 y 4×1: una sola fila
var wide = !tiny && !strip && W >= H * 1.5;
// en cualquier otro caso: cuadrado o alto, apilado en columna
```

Reglas de diseño: calcula posiciones a partir de `pad`, `W` y `H`; en tamaños pequeños **quita** elementos
en vez de encogerlos; el texto menor de 8 dp no se lee; comprueba con `w.measure`, o usa `maxWidth` y
`fit`, para que nada se monte ni se salga.

## 10. Ejemplo completo con fondo propio

```js
export default {
    id: 'ejemplo.noche',
    name: 'Noche',
    author: 'Punto',
    version: 1,
    description: 'Reloj con fondo propio que se adapta a cualquier tamaño',
    permissions: [],
    tap: 'reloj',
    background: 'plugin',

    script: (w, data, theme) => {
        var W = w.width, H = w.height;
        var pad = Math.max(8, Math.min(14, H * 0.12), w.radius * 0.3);
        var own = w.ownBackground;
        var ink = own ? '#F4F7FF' : theme.fg;
        var soft = own ? '#9FB0D0' : theme.dim;

        w.fill(['#1B2745', '#0A0F1E']);
        w.border('#33FFFFFF');

        var time = (data.hora || '--') + ':' + (data.minuto || '--');
        var date = data.diaSemanaCorto + ' ' + data.diaDelMes + ' ' + data.mesCorto;

        if (H < 110) {
            // una fila: la hora y, si hay sitio, la fecha a la derecha
            var dateWidth = w.measure(date, { size: 12 });
            var room = W - 2 * pad;
            var showDate = room - dateWidth - 12 > 110;
            var timeWidth = showDate ? room - dateWidth - 12 : room;
            w.dots(time, pad, pad, timeWidth, H - 2 * pad, { color: ink, align: showDate ? 'left' : 'center' });
            if (showDate) w.text(date, W - pad, H / 2 + 4, { size: 12, color: soft, align: 'right' });
            return;
        }

        var line = Math.max(9, Math.min(14, H * 0.08));
        w.dots(time, pad, pad, W - 2 * pad, H - 2 * pad - line * 2, { color: ink, align: 'center' });
        w.text(date, W / 2, H - pad - 2, { size: line, color: soft, align: 'center', maxWidth: W - 2 * pad, fit: true });
    }
}
```

## 11. Antes de responder, comprueba

1. Solo usas métodos, opciones, datos y permisos de esta ficha.
2. Cada dato protegido está en `permissions` y tiene un valor de reserva si es `undefined`.
3. Se ve bien en 80×80, 170×80, 170×170, 340×80, 340×170 y 110×220, sin textos montados ni cortados.
4. Con `'app'` no dibujas paneles de fondo; con `'plugin'` usas `w.fill`.
5. Colores en `#RGB`, `#RRGGBB` o `#AARRGGBB` (transparencia primero).
6. Nada de la lista «No uses».
