package pe.punto.widgets

import android.graphics.Bitmap

/** Apariencia compartida por todos los widgets. */
class Style(
    val background: Int,          // color opaco
    val opacity: Int,             // 0..100
    val accent: Int,
    val photo: Bitmap? = null,    // foto de fondo opcional
) {
    /** true si el fondo es claro y hay que dibujar en oscuro */
    val light: Boolean = photo == null && opacity >= 40 &&
        (((background shr 16) and 255) * 299 + ((background shr 8) and 255) * 587 + (background and 255) * 114) / 1000 > 150

    val fg: Int = if (light) 0xFF141416.toInt() else 0xFFF2F2F2.toInt()
    val dim: Int = if (light) 0xFF5C5C63.toInt() else 0xFF9A9AA0.toInt()
    val off: Int = if (light) 0x22000000 else 0x26FFFFFF
}
