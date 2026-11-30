export default {
    id: 'punto.orbita',
    name: 'Órbita',
    author: 'Punto',
    version: 1,
    category: 'reloj',
    description: 'La hora en el centro y el avance del día en órbita',
    permissions: [],
    tap: 'reloj',

    script: (w, data, theme) => {
        var cx = w.width / 2;
        var cy = w.height / 2;
        var r = Math.min(cx, cy) - 10;
        w.ring(cx, cy, r, data.porcentajeDia, { count: 48, size: 2.2, color: theme.dim, accent: theme.dim });
        var angle = (data.porcentajeDia / 100) * 2 * Math.PI - Math.PI / 2;
        w.circle(cx + r * Math.cos(angle), cy + r * Math.sin(angle), 5, { color: theme.accent });
        w.dots(`${data.hora}:${data.minuto}`, cx - r * 0.7, cy - r * 0.28, r * 1.4, r * 0.42, { align: 'center' });
        w.text(`${data.diaSemanaCorto} ${data.dia}`, cx, cy + r * 0.5, { size: Math.max(8, r * 0.17), color: theme.dim, align: 'center' });
    }
}
