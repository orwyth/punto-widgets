// Plantilla de plugin para Punto. Cambia "id" y "name", y dibuja lo que quieras.
// Las medidas van en dp: w.width y w.height son el tamaño del widget.
// La API completa está en el botón "Copiar guía para IA".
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
    background: 'app',               // 'plugin' para pintar tu propio fondo con w.fill y w.border

    script: (w, data, theme) => {
        var W = w.width, H = w.height;
        var pad = Math.max(8, Math.min(14, H * 0.12), w.radius * 0.3);
        var level = data.bateria === undefined ? 0 : data.bateria;
        console.log('tamaño', W + ' x ' + H);   // los mensajes salen bajo la vista previa
        var onlyNumber = w.layout === 2 || (w.layout === 0 && H < 90);

        if (onlyNumber) {
            w.dots(level + '%', pad, pad, W - 2 * pad, H - 2 * pad, { align: 'center' });
            return;
        }

        w.dots(level + '%', pad, pad, W - 2 * pad, H * 0.3, { align: 'left' });
        w.text(data.diaSemana, pad, pad + H * 0.3 + 18,
            { size: 12, color: theme.dim, maxWidth: W - 2 * pad, fit: true });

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
