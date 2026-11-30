// Plantilla de plugin para Punto. Cambia "id" y "name", y dibuja lo que quieras.
// Las medidas van en dp: w.width y w.height son el tamaño del widget.
export default {
    id: 'tunombre.mi-widget',
    name: 'Mi widget',
    author: 'Tu nombre',
    version: 1,
    category: 'general',
    description: 'La batería a mi manera',
    permissions: ['bateria'],        // 'bateria', 'musica', 'auriculares'
    tap: 'bateria',                  // 'nada', 'reloj', 'calendario', 'bluetooth', 'bateria'
    layouts: ['Barras', 'Número'],   // opciones para forzar la forma (w.layout = 1, 2...; 0 = auto)

    script: (w, data, theme) => {
        var W = w.width, H = w.height;
        var pad = 14;
        var level = data.bateria;
        var onlyNumber = w.layout === 2 || (w.layout === 0 && H < 90);

        if (onlyNumber) {
            w.dots(level + '%', pad, pad, W - 2 * pad, H - 2 * pad, { align: 'center' });
            return;
        }

        w.dots(level + '%', pad, pad, W - 2 * pad, H * 0.3, { align: 'left' });
        w.text(data.diaSemana, pad, pad + H * 0.3 + 18, { size: 12, color: theme.dim });

        // barras verticales, encendidas según la batería
        var bars = 12;
        var step = (W - 2 * pad) / bars;
        for (var i = 0; i < bars; i++) {
            var tall = H * 0.12 + (H * 0.22) * (i / bars);
            var on = i < Math.round(level / 100 * bars);
            w.rect(pad + i * step, H - pad - tall, step * 0.6, tall, {
                color: on ? theme.accent : theme.off,
                radius: step * 0.3
            });
        }
    }
}
