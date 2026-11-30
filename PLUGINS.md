# Cómo crear un plugin para Punto

Hay dos formas. Las dos se instalan en **Plugins > Importar archivo** y muestran sus permisos antes de instalarse.

| | Con código (`.js`) | Solo datos (`.json`) |
|---|---|---|
| Para qué | dibujar lo que quieras, con lógica propia | diseños sencillos sin programar |
| Dónde editar | en la app: **Plugins > Crear con código** | en cualquier editor |

---

# Plugins con código (JavaScript)

```js
export default {
    id: 'tunombre.mi-widget',
    name: 'Mi widget',
    author: 'Tu nombre',
    version: 1,
    category: 'general',
    description: 'La batería a mi manera',
    permissions: ['bateria'],
    tap: 'bateria',
    layouts: ['Barras', 'Número'],

    script: (w, data, theme) => {
        w.dots(data.bateria + '%', 14, 14, w.width - 28, w.height / 3, { align: 'center' });
        w.rect(14, w.height - 24, (w.width - 28) * data.bateria / 100, 10, { color: theme.accent, radius: 5 });
    }
}
```

La app llama a `script` cada vez que debe dibujar el widget. `script` no devuelve nada: dibuja con `w`.

## Datos del plugin
| Campo | Valores |
|---|---|
| `id` | obligatorio y único; minúsculas, números, `.`, `-`, `_` (3 a 60). El mismo `id` reemplaza al anterior |
| `name` | obligatorio (hasta 40) |
| `author`, `version`, `description`, `category` | opcionales |
| `permissions` | `'bateria'`, `'musica'`, `'auriculares'` |
| `tap` | `'nada'`, `'reloj'`, `'calendario'`, `'bluetooth'`, `'bateria'` |
| `layouts` | hasta 6 nombres. La persona puede forzar uno en **Forma > Distribución** |
| `script` | obligatorio: `(w, data, theme) => { ... }` |

## `w`: el lienzo
Medidas en **dp**, con el origen arriba a la izquierda. Lo que se salga del widget se recorta.

- `w.width`, `w.height`: tamaño actual. Úsalos para que tu diseño se acomode.
- `w.layout`: `0` automático; `1`, `2`... el elegido de `layouts`.

| Método | Opciones |
|---|---|
| `w.rect(x, y, ancho, alto, op)` | `color`, `radius`, `stroke` (solo contorno), `width` (grosor) |
| `w.circle(x, y, r, op)` | `color`, `stroke`, `width` |
| `w.line(x1, y1, x2, y2, op)` | `color`, `width` |
| `w.arc(x, y, r, inicio, barrido, op)` | grados, 0 = derecha; `color`, `width` |
| `w.path([[x, y], ...], op)` | `color`, `width`, `fill`, `close` (hasta 500 puntos) |
| `w.gradient(x, y, ancho, alto, [c1, c2], op)` | `horizontal`, `radius` |
| `w.text(texto, x, y, op)` | `y` es la línea base; `size`, `color`, `align`, `bold`, `font` (`'mono'`, `'sans'`, `'serif'`), `maxWidth` |
| `w.dots(texto, x, y, ancho, alto, op)` | texto en matriz de puntos; `color`, `align` |
| `w.matrix(filas, x, y, ancho, alto, op)` | tu dibujo de puntos: `#` encendido; `color`, `off`, `colors: { r: '#FF0000' }` por letra (máx. 48×48) |
| `w.ring(x, y, r, porcentaje, op)` | anillo de puntos; `count`, `size`, `color`, `off`, `accent` (último punto) |
| `w.earbuds(x, y, ancho, alto, op)` | auriculares; `style` (0 tallo, 1 redondos, 2 diadema), `connected` |

`align` es `'left'` (por defecto), `'center'` o `'right'`.
Los colores son `'#RGB'`, `'#RRGGBB'` o `'#AARRGGBB'`.

## `theme`: los colores que eligió la persona
`theme.fg` (texto), `theme.dim` (tenue), `theme.off` (apagado), `theme.accent`, `theme.bg`, `theme.plate`.
Úsalos para que tu widget combine con su personalización. El fondo y el borde los pinta la app.

## `data`: la información
| Permiso | Datos |
|---|---|
| ninguno | `hora` `minuto` `ampm` `dia` `diaDelMes` `mes` `año` `diaSemana` `diaSemanaCorto` `mesNombre` `mesCorto` `diasDelMes` `diaDelAño` `diasDelAño` `semana` `porcentajeDia` `porcentajeAño` `ciudad` |
| `bateria` | `bateria` (número) `cargando` (`'⚡'` o vacío) |
| `musica` | `cancion` `artista` `progresoMusica` (número) |
| `auriculares` | `audifonos` `audifonosBateria` (número) |

Son números: `bateria`, `audifonosBateria`, `progresoMusica`, `porcentajeDia`, `porcentajeAño`, `diaDelMes`,
`diasDelMes`, `diaDelAño`, `diasDelAño`, `semana`, `año`. El resto es texto.
Un dato sin permiso o no disponible llega como `undefined`: compruébalo (`data.cancion || 'Sin música'`).

## Reglas
1. Máximo 64 KB por archivo y 1500 órdenes de dibujo.
2. El código debe terminar en menos de 0,8 segundos.
3. Sin Internet, sin archivos y sin acceso a Java ni al teléfono: solo recibe `w`, `data` y `theme`.
4. Los datos protegidos se declaran en `permissions`; la persona puede retirarlos cuando quiera.
5. Usa solo dibujos y textos propios o con licencia que permita compartirlos.

Si algo falla, el widget muestra el error con su número de línea.

## Qué JavaScript admite
El motor es [Rhino](https://github.com/mozilla/rhino). Funcionan `var`, funciones, funciones flecha,
plantillas con `${...}`, arreglos, objetos y `Math`.
**No** uses `async`/`await`, `class`, `import`, ni desestructurar parámetros como `({ x, y }) =>`.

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
| `permisos` | `bateria`, `musica`, `auriculares` |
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

La zona horaria la elige cada persona en su widget. Los plugins se actualizan cada minuto y cuando cambian
sus datos; con música sonando, cada cinco segundos.
