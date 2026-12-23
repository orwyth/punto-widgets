"""Prepara las capturas del README: quita la barra de estado, redondea las esquinas y las reduce.
Uso: python3 galeria.py capturas docs/capturas"""
import os
import sys

from PIL import Image, ImageDraw

ORIGEN, DESTINO = sys.argv[1], sys.argv[2]
ANCHO = 400
BARRA = 110  # alto de la barra de estado del emulador, con la hora, que cambia en cada prueba

# las que van al README, y las que forman la portada (en este orden)
USAR = [
    "pestana-0", "pestana-1", "pestana-2", "pestana-3", "editor-CLOCK", "editor-CLOCK-Colores",
    "editor-CLOCK-Forma", "editor-MUSIC", "editor-IMAGE", "selector-paleta", "codigo", "tamanos-final",
    "plugins", "iconos-lista", "iconos-diseno", "inicio", "creditos",
]
PORTADA = os.environ.get("PORTADA", "pestana-0,editor-CLOCK-Colores,editor-IMAGE,tamanos-final").split(",")


def redondear(im, radio):
    mascara = Image.new("L", im.size, 0)
    ImageDraw.Draw(mascara).rounded_rectangle([0, 0, im.width - 1, im.height - 1], radio, fill=255)
    out = im.convert("RGBA")
    out.putalpha(mascara)
    return out


def preparar(nombre):
    ruta = os.path.join(ORIGEN, nombre + ".png")
    if not os.path.exists(ruta):
        return None
    im = Image.open(ruta).convert("RGB")
    im = im.crop((0, BARRA, im.width, im.height))
    im = im.resize((ANCHO, round(im.height * ANCHO / im.width)), Image.LANCZOS)
    return redondear(im, 26)


os.makedirs(DESTINO, exist_ok=True)
hechas = {}
for nombre in USAR:
    im = preparar(nombre)
    if im:
        im.save(os.path.join(DESTINO, nombre + ".png"), optimize=True)
        hechas[nombre] = im

piezas = [hechas[n] for n in PORTADA if n in hechas]
if piezas:
    hueco, margen = 28, 36
    alto = max(p.height for p in piezas)
    lienzo = Image.new("RGBA", (margen * 2 + sum(p.width for p in piezas) + hueco * (len(piezas) - 1), alto + margen * 2), (16, 16, 18, 255))
    x = margen
    for p in piezas:
        lienzo.alpha_composite(p, (x, margen))
        x += p.width + hueco
    lienzo.convert("RGB").save(os.path.join(DESTINO, "portada.png"), optimize=True)
print("capturas:", sorted(hechas))
