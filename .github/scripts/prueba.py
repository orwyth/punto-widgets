#!/usr/bin/env python3
"""Prueba de humo en un emulador: abre cada pantalla, instala un plugin con código y añade widgets."""
import glob
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = "pe.punto.widgets"
passed, failed, warned = [], [], []
os.makedirs("capturas", exist_ok=True)


def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True, errors="replace", timeout=240)


def sh(command):
    return adb("shell", command).stdout


def screenshot(name):
    with open(f"capturas/{name}.png", "wb") as out:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=out, timeout=60)


def nodes():
    for _ in range(4):
        sh("rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml")
        try:
            return list(ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml").stdout).iter("node"))
        except ET.ParseError:
            time.sleep(1.5)
    return []


def find(pattern):
    for node in nodes():
        if re.search(pattern, node.get("text", "")) or re.search(pattern, node.get("content-desc", "")):
            return node
    return None


def swipe_up():
    width, height = map(int, re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1])
    sh(f"input swipe {width // 2} {int(height * 0.72)} {width // 2} {int(height * 0.40)} 400")
    time.sleep(1)


def look(pattern, scrolls=0):
    for attempt in range(scrolls + 1):
        node = find(pattern)
        if node is not None:
            return node
        if attempt < scrolls:
            swipe_up()
    return None


def tap(pattern, scrolls=0, wait=2.0):
    node = look(pattern, scrolls)
    if node is None:
        return False
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    sh(f"input tap {(x1 + x2) // 2} {(y1 + y2) // 2}")
    time.sleep(wait)
    return True


def check(name, ok, detail=""):
    (passed if ok else failed).append(name + (f" ({detail})" if detail and not ok else ""))
    print(("OK    " if ok else "FALLO ") + name + " " + detail, flush=True)
    if not ok:
        screenshot("fallo-" + re.sub(r"\W+", "-", name))
    return ok


def start(activity, extras=""):
    sh(f"am start -W -S -n {PKG}/.{activity} {extras}")
    time.sleep(4)


def crashes():
    text = adb("logcat", "-d", "-b", "crash").stdout
    return text if PKG in text else ""


def alive(name):
    trace = crashes()
    if trace:
        check(name + ": sin cierres", False, " | ".join(trace.splitlines()[:25]))
        adb("logcat", "-b", "crash", "-c")


def widgets_of(provider):
    """cuántos widgets de ese tipo hay colocados"""
    dump = sh("dumpsys appwidget")
    placed = dump.split("\nWidgets:", 1)[-1].split("\nHosts:", 1)[0]
    return placed.count(f"{PKG}/{PKG}.{provider}")


def pin(provider, name):
    before = widgets_of(provider)
    if not tap(r"^Añadir a inicio$", wait=4):
        check(f"{name}: botón de añadir", False)
        return
    screenshot(f"dialogo-{provider}")
    if not tap(r"(?i)^(add automatically|add to home screen|add)$", wait=5):
        warned.append(f"{name}: no se encontró el botón del diálogo del sistema")
        sh("input keyevent KEYCODE_BACK")
        return
    check(f"{name}: widget añadido", widgets_of(provider) > before)
    alive(name)


def own_background():
    """copia el ejemplo Silver Time dentro de la app y comprueba su fondo propio"""
    folder = f"/data/data/{PKG}/files/plugins"
    adb("push", "ejemplos/silver-time.js", "/data/local/tmp/silver.js")
    sh(f"mkdir -p {folder}; cp /data/local/tmp/silver.js {folder}/orwyth.silver-time.js")
    owner = sh(f"stat -c %u:%g /data/data/{PKG}").strip()
    sh(f"chown -R {owner} /data/data/{PKG}/files; restorecon -R /data/data/{PKG}/files")
    editor = "--es kind PLUGIN --es plugin orwyth.silver-time"
    start("EditorActivity", editor)
    screenshot("silver-editor")
    tap(r"^Colores$")
    check("fondo propio: interruptor", look(r"Fondo del plugin") is not None)
    screenshot("silver-colores")
    tap(r"^Borde$")
    check("fondo propio: borde del plugin", look(r"pone su propio borde") is not None)
    tap(r"^Colores$")
    tap(r"Fondo del plugin")
    check("fondo propio: se puede apagar", look(r"^Color principal", scrolls=2) is not None)
    screenshot("silver-apagado")
    start("EditorActivity", editor)
    pin("PluginWidget", "Silver Time")
    alive("fondo propio")


def animations():
    """con las animaciones del teléfono activadas, recorre la app: nada debe fallar ni quedar a medias"""
    for name in ["window_animation_scale", "transition_animation_scale", "animator_duration_scale"]:
        sh(f"settings put global {name} 1")
    try:
        start("MainActivity", "--ei tab 0")
        time.sleep(2)
        for label in ["Míos", "Plugins", "Ajustes", "Widgets"]:
            check(f"animación: pestaña {label}", tap(rf"^{label}$", wait=1.5))
            alive(f"animación: pestaña {label}")
        tap(r"^Ajustes$", wait=1.5)
        check("Ajustes: permiso Calendario", look(r"^Calendario$", 4) is not None)
        check("Ajustes: permiso Pasos", look(r"^Pasos$", 4) is not None)
        for level in ["Sutiles", "Completas", "Ninguna", "Completas"]:
            check(f"animación: nivel {level}", tap(rf"^{level}$", scrolls=3, wait=1.5))
            alive(f"animación: nivel {level}")
        start("EditorActivity", "--es kind CLOCK")
        time.sleep(2)
        for label in ["Colores", "Borde", "Forma", "Temas"]:
            check(f"animación: editor {label}", tap(rf"^{label}$", wait=1.5))
        check("animación: tema al azar", tap(r"Combinar al azar", wait=1.5))
        check("animación: tamaño", tap(r"^4×2$", wait=1.5))
        alive("animación: editor")
        start("CodeActivity")
        time.sleep(2)
        check("animación: probar", tap(r"Probar$", wait=2))
        check("animación: tamaños", tap(r"^Tamaños$", wait=2))
        alive("animación: código")
        start("IconActivity")
        time.sleep(2)
        screenshot("iconos-lista")
        check("iconos: lista de apps", tap(r"^(Camera|Clock|Contacts|Phone|Messages|Settings|Chrome|Files|Calendar)$", scrolls=10, wait=2))
        check("iconos: diseñador", look(r"^Detalle$", 3) is not None)
        screenshot("iconos-diseno")
        check("iconos: invertir", tap(r"^Invertir$", scrolls=3, wait=1))
        check("iconos: añadir", tap(r"^Añadir a la pantalla de inicio$", scrolls=4, wait=2))
        sh("input keyevent KEYCODE_BACK")
        alive("iconos")
    finally:
        for name in ["window_animation_scale", "transition_animation_scale", "animator_duration_scale"]:
            sh(f"settings put global {name} 0")


def main():
    apk = glob.glob(os.path.join(sys.argv[1], "*.apk"))[0]
    result = adb("install", "-r", apk)
    if not check("instalación", "Success" in result.stdout, result.stdout + result.stderr):
        return
    sh(f"pm grant {PKG} android.permission.BLUETOOTH_CONNECT")
    sh(f"cmd notification allow_listener {PKG}/{PKG}.MediaService")
    adb("logcat", "-c")
    adb("logcat", "-b", "crash", "-c")
    adb("logcat", "-G", "8M")

    for tab, expected in enumerate(["Elige un widget", "Toca un widget", "Crear con código", "Permisos y datos"]):
        start("MainActivity", f"--ei tab {tab}")
        screenshot(f"pestana-{tab}")
        check(f"pestaña {tab}", look(expected) is not None)
        alive(f"pestaña {tab}")
    check("créditos Syllkom", look(r"github\.com/Syllkom", scrolls=5) is not None)
    check("créditos Orwyth", look(r"github\.com/Orwyth", scrolls=3) is not None)
    screenshot("creditos")

    for kind in ["CLOCK", "DATE", "MUSIC", "BUDS", "PLUGIN", "IMAGE"]:
        start("EditorActivity", f"--es kind {kind}")
        check(f"editor {kind}", look(r"^Añadir a inicio$") is not None)
        screenshot(f"editor-{kind}")
        for section in ["Colores", "Borde", "Forma"]:
            check(f"editor {kind}: {section}", tap(f"^{section}$"))
            screenshot(f"editor-{kind}-{section}")
        alive(f"editor {kind}")

    start("EditorActivity", "--es kind CLOCK")
    tap(r"^Temas$")
    check("combinar al azar", tap(r"Combinar al azar"))
    tap(r"^Colores$")
    if check("abrir selector de color", tap(r"^Color principal: elegir cualquier color$")):
        screenshot("selector-libre")
        check("paleta arcoíris", tap(r"Paleta"))
        screenshot("selector-paleta")
        check("usar color", tap(r"^Usar color$"))
    alive("selector de color")

    # el editor de código no es exportado: se abre como administrador del emulador
    adb("root")
    adb("wait-for-device")
    time.sleep(5)
    start("CodeActivity")
    screenshot("codigo")
    status = look(r"^[✓✗]")
    message = status.get("text") if status is not None else "sin mensaje"
    if check("motor de JavaScript: plantilla", message.startswith("✓"), message):
        if check("todos los tamaños: botón", tap(r"^Tamaños$", wait=4)):
            check("todos los tamaños: panel", look(r"^Todos los tamaños$") is not None)
            screenshot("tamanos")
            check("todos los tamaños: sin errores", look(r"^✗") is None)
            check("todos los tamaños: el último", look(r"^1×1", scrolls=5) is not None)
            screenshot("tamanos-final")
            sh("input keyevent KEYCODE_BACK")
            time.sleep(2)
        check("instalar plugin: botón", tap(r"^Instalar$"))
        screenshot("permisos")
        check("instalar plugin: permisos", tap(r"^Permitir e instalar$", wait=4))
        pin("PluginWidget", "plugin con código")
    alive("editor de código")

    start("MainActivity", "--ei tab 2")
    time.sleep(3)
    screenshot("plugins")
    check("copiar guía para IA", tap(r"^Copiar guía para IA$"))
    alive("copiar guía")
    own_background()
    for kind, provider in [("CLOCK", "ClockWidget"), ("MUSIC", "MusicWidget"), ("IMAGE", "ImageWidget")]:
        start("EditorActivity", f"--es kind {kind}")
        pin(provider, kind)
    sh("input keyevent KEYCODE_HOME")
    time.sleep(8)
    screenshot("inicio")

    animations()
    log = adb("logcat", "-d", "-s", "Punto").stdout
    check("efecto de títulos", "efecto: título" in log)
    check("acceso directo solicitado", "acceso directo solicitado" in log)
    for plugin in ["punto.orbita", "punto.pulso", "tunombre.mi-widget", "orwyth.silver-time"]:
        check(f"dibuja {plugin}", re.search(rf"plugin {re.escape(plugin)}: \d+ órdenes", log) is not None)
    problems = [line for line in log.splitlines() if re.search(r" [WE] Punto", line)]
    if problems:
        warned.append("avisos de la app: " + " | ".join(problems[:12]))
    alive("final")
    if f"ANR in {PKG}" in adb("logcat", "-d").stdout:
        check("sin bloqueos (ANR)", False)


def annotate(level, title, lines):
    if lines:
        text = "\n".join(lines).replace("%", "%25").replace("\r", "").replace("\n", "%0A")
        print(f"::{level} title={title}::{text[:6000]}")


try:
    main()
except Exception as error:  # la prueba misma falló
    failed.append(f"la prueba se interrumpió: {error!r}")
annotate("notice", f"Pruebas superadas ({len(passed)})", [", ".join(passed)])
annotate("warning", "Avisos", warned)
annotate("error", f"Pruebas fallidas ({len(failed)})", failed)
sys.exit(1 if failed else 0)
