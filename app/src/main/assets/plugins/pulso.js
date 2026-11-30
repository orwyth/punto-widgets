export default {
    id: 'punto.pulso',
    name: 'Pulso',
    author: 'Punto',
    version: 1,
    category: 'sistema',
    description: 'Monitor de pulso: la onda y el número siguen tu batería',
    permissions: ['bateria'],
    tap: 'bateria',
    layouts: ['Monitor', 'Mínimo'],

    script: (w, data, theme) => {
        var level = data.bateria === undefined ? 0 : data.bateria;
        var W = w.width, H = w.height;
        var pad = Math.min(14, H * 0.12);
        var minimal = w.layout === 2;

        if (!minimal) {
            // cuadrícula de fondo
            for (var x = pad; x < W - pad; x += 14) {
                for (var y = pad; y < H - pad; y += 14) w.circle(x, y, 0.8, { color: theme.off });
            }
            w.text('PULSO', pad, pad + 9, { size: 11, color: theme.dim });
        }
        w.dots(level + '%', pad, pad + (minimal ? 0 : 14), W - 2 * pad, H * 0.28, { align: 'right' });

        // la onda: más alta cuanta más batería
        var base = H * 0.72;
        var amp = H * 0.2 * (0.25 + level / 130);
        var shape = [0, 0, 0.12, -0.1, 0, 1, -0.55, 0, 0, 0.22, 0, 0];
        var points = [];
        var beats = Math.max(1, Math.round(W / 170));
        var step = (W - 2 * pad) / (shape.length * beats - 1);
        for (var i = 0; i < shape.length * beats; i++) {
            points.push([pad + i * step, base - shape[i % shape.length] * amp]);
        }
        w.path(points, { color: theme.accent, width: 2.5 });
        var last = points[points.length - 1];
        w.circle(last[0], last[1], 4, { color: theme.accent });
    }
}
