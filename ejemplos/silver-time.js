// Silver Time, de Orwyth. Fondo propio plateado que se adapta a cualquier tamaño.
export default {
    id: 'orwyth.silver-time',
    name: 'Silver Time',
    author: 'Orwyth',
    version: 2,
    category: 'reloj',
    description: 'Reloj Dot Matrix con acabado plateado y detalles metálicos.',
    permissions: [],
    tap: 'reloj',
    layouts: ['Vertical', 'Horizontal'],
    background: 'plugin',

    script: (w, data, theme) => {
        var W = w.width, H = w.height;
        var own = w.ownBackground;

        // plata fija sobre su propio fondo; si la persona lo apaga, se usan sus colores
        var bright = own ? '#F8FAFC' : theme.fg;
        var silver = own ? '#E5E7EB' : theme.fg;
        var mid = own ? '#AEB4BE' : theme.dim;
        var muted = own ? '#8A919C' : theme.dim;
        var dark = own ? '#555B66' : theme.off;

        var hour = data.hora || '--';
        var minute = data.minuto || '--';
        var time = hour + ':' + minute;
        var date = (data.diaSemanaCorto || '') + '  ' + (data.diaDelMes || '--') + ' ' + (data.mesCorto || '');
        var city = (data.ciudad || '').toUpperCase();

        var tiny = W < 130 && H < 130;
        var strip = !tiny && H < 110;
        var horizontal = !tiny && (strip || w.layout === 2 || (w.layout === 0 && W > H * 1.35));

        w.fill(['#2B3038', '#0F1115'], { direction: horizontal ? 'horizontal' : 'vertical' });
        w.border(['#D9DDE4', '#4A505B'], { width: 1.2 });

        var pad = Math.max(9, Math.min(17, Math.min(W, H) * 0.1), w.radius * 0.35);
        var inner = W - pad * 2;

        // una línea de texto que nunca se sale: se encoge si hace falta
        function label(text, x, y, size, color, align) {
            var room = align === 'center' ? inner : W - pad - x;
            w.text(text, x, y, { size: size, color: color, align: align, maxWidth: room, fit: true });
        }

        function jewel(x, y, r) {
            w.circle(x, y, r, { color: bright });
        }

        if (tiny) {
            // 1×1: la hora en dos filas
            var half = (H - pad * 2 - 4) / 2;
            w.dots(hour, pad, pad, inner, half, { color: bright, align: 'center' });
            w.dots(minute, pad, pad + half + 4, inner, half, { color: mid, align: 'center' });
            return;
        }

        if (horizontal) {
            var size = Math.max(10, Math.min(14, H * 0.12));
            var side = Math.max(w.measure(date, { size: size }), w.measure(city, { size: size - 2 }));
            side = Math.min(side, inner * 0.4);
            var gap = Math.max(12, W * 0.05);

            if (inner - side - gap < 95) {
                // poco ancho (2×1): hora arriba y fecha debajo
                // "20:47" mide 25 puntos de ancho por 7 de alto: se centra el conjunto
                var tall = Math.min(inner / 25, (H - pad * 2 - size - 6) / 7) * 7;
                var y = (H - tall - size - 6) / 2;
                w.dots(time, pad, y, inner, tall, { color: bright, align: 'center' });
                label(date, W / 2, y + tall + 6 + size * 0.85, size, silver, 'center');
                return;
            }

            var titled = H >= 110;
            var top = pad;
            if (titled) {
                label('P U N T O  /  SILVER', pad, pad + 8, 9, mid, 'left');
                jewel(W - pad - 3, pad + 4, 3);
                top = pad + 16;
            }
            var column = W - pad - side;
            var middle = (top + H - pad) / 2;
            w.dots(time, pad, top, inner - side - gap, H - pad - top, { color: bright, align: 'center' });
            label(date, column, middle - 3, size, silver, 'left');
            label(city, column, middle + size + 2, size - 2, muted, 'left');
            if (titled) {
                var rule = middle + size + 14;
                w.line(column, rule, W - pad, rule, { color: dark, width: 1 });
                jewel(column, rule, 2);
            }
            return;
        }

        // vertical: título, hora, separador, fecha y ciudad
        label(W < 150 ? 'PUNTO' : 'ORWYTH  /  PUNTO', W / 2, pad + 8, 9, mid, 'center');
        if (W >= 150) jewel(W - pad - 3, pad + 4, 3);

        var dateSize = Math.max(10, Math.min(13, W * 0.07));
        var cityY = H - pad;
        var dateY = cityY - 15;
        var lineY = dateY - dateSize - 8;
        var from = pad + 18;
        var room = lineY - 8 - from;

        if (H > W * 1.4) {
            // alto y estrecho: horas sobre minutos
            var row = (room - 8) / 2;
            w.dots(hour, pad, from, inner, row, { color: bright, align: 'center' });
            w.dots(minute, pad, from + row + 8, inner, row, { color: silver, align: 'center' });
        } else {
            w.dots(time, pad, from, inner, room, { color: bright, align: 'center' });
        }

        w.line(pad + 4, lineY, W - pad - 4, lineY, { color: dark, width: 1 });
        jewel(pad + 4, lineY, 2);
        jewel(W - pad - 4, lineY, 2);
        label(date, W / 2, dateY, dateSize, silver, 'center');
        label(city, W / 2, cityY, 9, muted, 'center');
    }
};
