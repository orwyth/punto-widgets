# Cómo crear un plugin para Punto

Un plugin es **un archivo `.json`** que describe un diseño. No ejecuta código ni usa Internet.
Se instala en la app: **Plugins > Importar**. Con **Guardar plantilla** obtienes un ejemplo editable.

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
