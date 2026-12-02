# Cómo crear un plugin para Punto

Hay dos formas. Las dos se instalan en **Plugins > Importar archivo** y muestran sus permisos antes de instalarse.

| | Con código (`.js`) | Solo datos (`.json`) |
|---|---|---|
| Para qué | dibujar lo que quieras, con lógica propia | diseños sencillos sin programar |
| Dónde editar | en la app: **Plugins > Crear con código** | en cualquier editor |

## Pedírselo a una IA

1. En la app: **Plugins > Copiar guía para IA** (es la [ficha completa](app/src/main/assets/guia-ia.md)).
2. Pégala en el asistente y describe tu widget: qué muestra, en qué tamaños y con qué colores.
3. Pega la respuesta en **Plugins > Crear con código**, toca **Probar** y luego **Tamaños**.
4. Si hay un error, toca el mensaje, **Cópialo** y envíaselo a la IA.

Sin la ficha, una IA tiene que adivinar la API y suele equivocarse.

---

# Tutorial: plugins con código

## Paso 1. Lo mínimo

```js
export default {
    id: 'tunombre.primero',
    name: 'Primero',

    script: (w, data, theme) => {
        w.dots(data.hora + ':' + data.minuto, 14, 14, w.width - 28, w.height - 28, { align: 'center' });
    }
}
```

`id` identifica el plugin (reinstalar el mismo `id` lo actualiza) y `script` dibuja. La app llama a `script`
cada vez que debe redibujar el widget:

- `w`: el lienzo. Se mide en **dp**, desde la esquina superior izquierda.
- `data`: la hora, la fecha y los datos que permita la persona.
- `theme`: los colores que la persona eligió para ese widget.

## Paso 2. Colores y texto

```js
export default {
    id: 'tunombre.fecha-clara',
    name: 'Fecha clara',

    script: (w, data, theme) => {
        var pad = Math.min(14, w.height * 0.12);
        var wide = w.width - 2 * pad;
        w.text(data.diaSemana, pad, pad + 10, { size: 11, color: theme.dim, maxWidth: wide, fit: true });
        w.dots(data.dia, pad, pad + 16, wide, w.height - 2 * pad - 34, { color: theme.fg });
        w.text(data.mesNombre, pad, w.height - pad,
            { size: 13, color: theme.accent, bold: true, maxWidth: wide, fit: true });
    }
}
```

En `w.text` la `y` es la **línea base** (la parte de abajo de las letras); en `w.dots` se indica una caja.
Usa `theme` para que el widget combine con la personalización de cada persona.
Los colores propios se escriben `'#RGB'`, `'#RRGGBB'` o `'#AARRGGBB'` (la transparencia va primero).

## Paso 3. Datos con permiso

```js
export default {
    id: 'tunombre.carga',
    name: 'Carga',
    permissions: ['bateria'],
    tap: 'bateria',

    script: (w, data, theme) => {
        var level = data.bateria === undefined ? 0 : data.bateria;
        var pad = 14;
        w.dots(level + '%', pad, pad, w.width - 2 * pad, w.height - 2 * pad - 20, { align: 'center' });
        var full = w.width - 2 * pad;
        w.rect(pad, w.height - pad - 10, full, 10, { color: theme.off, radius: 5 });
        w.rect(pad, w.height - pad - 10, full * level / 100, 10, { color: theme.accent, radius: 5 });
    }
}
```

La persona aprueba los permisos al instalar y puede retirarlos cuando quiera. Un dato sin permiso o no
disponible llega como `undefined`: prevé siempre ese caso.

## Paso 4. Adaptarse a cada tamaño

Un widget puede medir desde 80×80 hasta ocupar media pantalla. No uses posiciones fijas y, cuando falte
sitio, **quita** elementos en vez de encogerlos.

| Forma | Condición orientativa | Receta |
|---|---|---|
| 1×1 | `W < 130 && H < 130` | un solo dato, centrado |
| tira (2×1, 4×1) | `H < 110` | una fila: lo principal y, si cabe, un detalle a la derecha |
| apaisado (4×2) | `W >= H * 1.5` | dos columnas |
| cuadrado o alto | el resto | apilado en columna |

```js
export default {
    id: 'tunombre.adaptable',
    name: 'Adaptable',
    layouts: ['Columna', 'Fila'],

    script: (w, data, theme) => {
        var W = w.width, H = w.height;
        var pad = Math.max(8, Math.min(14, H * 0.12), w.radius * 0.3);
        var time = data.hora + ':' + data.minuto;
        var date = data.diaSemanaCorto + ' ' + data.diaDelMes;
        var row = w.layout === 2 || (w.layout === 0 && W >= H * 1.5);

        if (row) {
            var side = w.measure(date, { size: 13 });
            var showDate = W - 2 * pad - side - 12 > 100;
            var room = showDate ? W - 2 * pad - side - 12 : W - 2 * pad;
            w.dots(time, pad, pad, room, H - 2 * pad, { align: showDate ? 'left' : 'center' });
            if (showDate) w.text(date, W - pad, H / 2 + 5, { size: 13, color: theme.dim, align: 'right' });
        } else {
            w.dots(time, pad, pad, W - 2 * pad, H - 2 * pad - 24, { align: 'center' });
            w.text(date, W / 2, H - pad, { size: 13, color: theme.dim, align: 'center', maxWidth: W - 2 * pad, fit: true });
        }
    }
}
```

Tres herramientas para que nada se monte ni se salga:

- `w.measure(texto, { size, font, bold })` devuelve el ancho que tendrá un texto.
- `maxWidth` corta con `…`; añadiendo `fit: true` primero encoge el texto (hasta la mitad).
- `w.radius` es el redondeo de las esquinas: un margen de al menos `w.radius * 0.3` evita que corten el contenido.

`w.layout` vale `0` si la persona deja la forma automática, o `1`, `2`... según lo que elija de `layouts`
en **Forma > Distribución**.

## Paso 5. Fondo propio

Por defecto la app pinta el fondo y el borde. Si dibujas encima tu propio panel, se verán **dos fondos**.
Para un diseño con colores propios declara `background: 'plugin'`:

```js
export default {
    id: 'tunombre.plata',
    name: 'Plata',
    background: 'plugin',

    script: (w, data, theme) => {
        var own = w.ownBackground;
        w.fill(['#2C3038', '#101216'], { direction: 'vertical' });
        w.border(['#C9CED8', '#4A505B'], { width: 1.5 });
        var pad = Math.max(10, w.radius * 0.3);
        w.dots(data.hora + ':' + data.minuto, pad, pad, w.width - 2 * pad, w.height - 2 * pad,
            { color: own ? '#F8FAFC' : theme.fg, align: 'center' });
    }
}
```

- `w.fill` cubre todo el widget y respeta sus esquinas; `w.border` las sigue.
- Si no llamas a `w.fill`, el widget queda transparente.
- La persona conserva el control: puede cambiar la opacidad y el redondeo, o apagar **Fondo del plugin** para
  usar el suyo. En ese caso `w.ownBackground` es `false` y `fill` y `border` no hacen nada.

## Paso 6. Probar y depurar

- **Probar** dibuja el widget y muestra el error con su número de línea.
- `console.log('ancho', w.width)` escribe mensajes bajo la vista previa; tócalos para verlos todos.
- **Tamaños** enseña tu widget en 2×1, 2×2, 4×1, 4×2, alto y 1×1 a la vez.

## Reglas

1. Máximo 64 KB por archivo y 1500 órdenes de dibujo.
2. El código debe terminar en menos de 0,7 segundos.
3. Sin Internet, sin archivos y sin acceso a Java ni al teléfono: solo recibe `w`, `data` y `theme`.
4. Los datos protegidos se declaran en `permissions`.
5. Usa solo dibujos y textos propios o con licencia que permita compartirlos.

## Qué JavaScript admite

El motor es [Rhino](https://github.com/mozilla/rhino), que no tiene todo el JavaScript moderno. Funcionan
`var`, `let`, funciones, funciones flecha, plantillas con `${...}`, arreglos, objetos, `for...of`,
desestructuración, `padStart`, `Math` y `JSON`.
**No** uses `class`, `async`/`await`, `import`, `...`, valores por defecto en parámetros, `?.`, `??`, ni
`const` dentro de bucles.

## Referencia completa

Todos los métodos, opciones y datos están en la [ficha de la API](app/src/main/assets/guia-ia.md).
Hay un ejemplo avanzado en [`ejemplos/silver-time.js`](ejemplos/silver-time.js).

---

# Plugins de datos (JSON)

Un archivo `.json` que describe un diseño, sin código. En **Plugins > Plantillas** obtienes un ejemplo editable.

## Reglas
1. Máximo 64 KB, de 1 a 6 diseños y de 1 a 60 elementos por diseño.
2. Solo los colores `texto`, `tenue`, `apagado` y `acento`: así se respetan el fondo y el acento que elija cada persona.
3. **Un solo elemento con acento** por diseño.
4. Todo dato protegido debe declararse en `permisos`. La persona lo aprueba al instalar y puede retirarlo luego.
5. Las cajas deben quedar dentro del widget (0 a 100).
6. Usa solo dibujos y textos propios o con licencia que permita compartirlos.

Si algo no cumple, la app rechaza el archivo y dice dónde está el error.

## Estructura
```json
{
  "formato": 1,
  "id": "tunombre.mi-widget",
  "nombre": "Mi widget",
  "autor": "Tu nombre",
  "version": 1,
  "descripcion": "Qué muestra",
  "permisos": ["bateria"],
  "tocar": "bateria",
  "disenos": [
    { "elementos": [ { "tipo": "puntos", "x": 0, "y": 0, "ancho": 100, "alto": 100, "texto": "{bateria}%" } ] }
  ]
}
```

| Campo | Valores |
|---|---|
| `id` | único; minúsculas, números, `.`, `-`, `_` (3 a 60). Reimportar el mismo `id` lo reemplaza |
| `permisos` | `bateria`, `musica`, `auriculares`, `calendario`, `almacenamiento`, `notificaciones`, `pasos` |
| `tocar` | `nada`, `reloj`, `calendario`, `bluetooth`, `bateria` |
| `proporcionMinima` | por diseño: se usa el mayor valor que no supere ancho ÷ alto del widget. `1.7` = diseño apaisado |
| `nombre` (del diseño) | opcional; aparece en **Forma > Distribución** para forzarlo |

## Elementos
Todos llevan `tipo`, `x`, `y`, `ancho`, `alto` y opcionalmente `color`.

| `tipo` | Qué dibuja | Campos propios |
|---|---|---|
| `puntos` | texto en matriz de puntos (letras, números, `: % - . / ° ! ?`) | `texto`, `alinear` |
| `texto` | etiqueta normal | `texto`, `alinear`, `negrita` |
| `barra` | fila de puntos de 0 a 100 | `valor`, `cantidad` (2–60), `actual` |
| `anillo` | círculo de puntos de 0 a 100 | `valor`, `cantidad` (8–90), `actual` |
| `rejilla` | cuadrícula donde se resalta un punto | `valor`, `total` (hasta 400), `columnas` (1–53), `actual` |
| `punto` | un punto | |
| `matriz` | tu propio dibujo | `filas`: lista de textos, `#` = punto encendido (máx. 32×32) |
| `icono` | auriculares (requiere ese permiso) | `nombre`: `auriculares` |

`alinear`: `izquierda`, `centro`, `derecha`. `actual` es el color del último punto encendido.

## Datos disponibles
Escríbelos entre llaves, por ejemplo `"{hora}:{minuto}"`. Si un dato no está disponible se muestra `--`.

| Permiso | Variables |
|---|---|
| ninguno | `hora` `minuto` `ampm` `dia` `diaDelMes` `mes` `año` `diaSemana` `diaSemanaCorto` `mesNombre` `mesCorto` `diasDelMes` `diaDelAño` `diasDelAño` `semana` `porcentajeDia` `porcentajeAño` `ciudad` |
| `bateria` | `bateria` `cargando` (⚡ o vacío) |
| `musica` | `cancion` `artista` `progresoMusica` |
| `auriculares` | `audifonos` `audifonosBateria` |
| `calendario` | `evento` `eventoHora` `eventoDia` `eventosHoy` |
| `almacenamiento` | `almacenamientoLibre` `almacenamientoTotal` `almacenamientoUso` `memoriaLibre` `memoriaUso` |
| `notificaciones` | `notificaciones` |
| `pasos` | `pasos` |

`calendario` y `pasos` necesitan además el permiso de Android, que la persona activa en **Ajustes**. La zona horaria la elige cada persona en su widget. Los plugins se actualizan cada minuto y cuando cambian
sus datos; con música sonando, cada cinco segundos.
