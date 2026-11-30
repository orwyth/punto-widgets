package pe.punto.widgets

import android.graphics.Bitmap

/** Apariencia completa de un widget. Los colores null se calculan solos. */
class Style(
    val background: Int = 0xFF101012.toInt(),
    val opacity: Int = 100,                  // del fondo, 0..100
    val accent: Int = 0xFFD71921.toInt(),
    val photo: Bitmap? = null,
    val background2: Int? = null,            // segundo color: degradado
    val background3: Int? = null,            // tercer color del degradado
    val direction: Int = 0,                  // 0 vertical, 1 horizontal, 2 diagonal
    val borderColor2: Int? = null,           // borde en degradado
    val borderColor: Int? = null,
    val borderWidth: Int = 1,                // dp, 0 = sin borde
    val borderOpacity: Int = 15,             // 0..100, independiente del fondo
    val radius: Int = -1,                    // dp, -1 = automático
    textColor: Int? = null,
    val plate: Boolean = true,               // contenedor interior (auriculares, carátula)
    plateColor: Int? = null,
    val margin: Int = 100,                   // margen interior en %
    val dot: Boolean = true,                 // punto de acento decorativo
    val labels: Boolean = true,              // textos secundarios
    val cover: Boolean = true,               // carátula en música
) {
    /** true si el fondo es claro y conviene dibujar en oscuro */
    val light: Boolean = photo == null && opacity >= 40 &&
        listOfNotNull(background, background2, background3).map { luma(it) }.average() > 150

    val fg: Int = textColor ?: if (light) 0xFF141416.toInt() else 0xFFF2F2F2.toInt()
    val dim: Int = withAlpha(fg, 62)
    val off: Int = withAlpha(fg, 15)
    val plateColor: Int = plateColor ?: 0xFF1C1C20.toInt()

    companion object {
        fun withAlpha(color: Int, percent: Int) =
            (color and 0x00FFFFFF) or ((percent.coerceIn(0, 100) * 255 / 100) shl 24)

        private fun luma(c: Int) = (((c shr 16) and 255) * 299 + ((c shr 8) and 255) * 587 + (c and 255) * 114) / 1000
    }
}
