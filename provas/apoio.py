"""Mãos e olhos das provas: toca, digita e lê a tela do Android emulado."""
import re, subprocess, time
import xml.etree.ElementTree as ET

APP = FOTOS = ""


def adb(*a, ok=True):
    r = subprocess.run(["adb", *a], capture_output=True, text=True, timeout=180)
    if ok and r.returncode: raise SystemExit(f"adb {a[:3]}: {r.stdout}{r.stderr}")
    return r.stdout + r.stderr


def tela():
    for _ in range(8):
        adb("shell", "uiautomator", "dump", "/sdcard/t.xml", ok=False)
        bruto = subprocess.run(["adb", "exec-out", "cat", "/sdcard/t.xml"], capture_output=True).stdout.decode("utf-8", "replace")
        if bruto.startswith("<?xml"):
            nos = list(ET.fromstring(bruto).iter("node"))
            espera = next((n for n in nos if n.get("text") == "Wait"), None)  # o emulador, sem placa gráfica, às vezes reclama
            if espera is None: return nos
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", espera.get("bounds")))
            adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
        time.sleep(2)
    foto("falha-tela")
    print(adb("shell", "uiautomator", "dump", "/sdcard/t.xml", ok=False)[-500:])
    print("\n".join(l for l in adb("logcat", "-d", "-t", "4000", ok=False).splitlines() if re.search(r"AndroidRuntime|ANR|kouran|Kouran|Skipped|DEBUG", l))[-7000:])
    print(adb("shell", "top", "-b", "-n", "1", "-H", "-m", "12", ok=False)[-1800:])
    pid = adb("shell", "pidof", APP, ok=False).strip()
    if pid: adb("root", ok=False); time.sleep(3); print(adb("shell", "debuggerd", "-j", pid, ok=False)[:6000])
    raise SystemExit("A tela não pôde ser lida.")


def achar(texto, rolar=True, exato=False, espera=0):
    prazo = time.time() + espera
    volta = 0
    while volta < 8 or time.time() < prazo:
        volta += 1
        for no in tela():
            if texto in (no.get("text"), no.get("content-desc")) if exato else texto in (no.get("text") or ""): return no
        if rolar and not espera: adb("shell", "input", "swipe", "500", "1500", "500", "900", "300")
        time.sleep(1)
    raise SystemExit("Não apareceu na tela: " + texto + "\n" + "\n".join(n.get("text") for n in tela() if n.get("text")))


def tocar(texto):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", achar(texto, exato=True).get("bounds")))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(1.5)


def escrever(texto, campo=None):
    """O comando de digitar do emulador às vezes engole o final. Digita aos poucos, confere e repete se faltar algo."""
    for _ in range(4):
        for i, palavra in enumerate(texto.split(" ")): adb("shell", "input", "text", ("%s" if i else "") + palavra); time.sleep(.6)
        time.sleep(1)
        if any(n.get("text") == texto and (campo is None or n.get("class", "").endswith("EditText")) for n in tela()): return
        adb("shell", "input", "keyevent", "123"); adb("shell", "input", "keyevent", *["67"] * (len(texto) + 5)); time.sleep(.5)
    raise SystemExit("Não consegui digitar: " + texto)


def foto(nome):
    with open(f"{FOTOS}/{nome}.png", "wb") as f: f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


def abrir():
    adb("shell", "am", "force-stop", APP); adb("shell", "am", "start", "-W", "-n", APP + "/.TelaPrincipal"); time.sleep(3)


def tempo_passa(): adb("shell", "input", "keyevent", "111"); time.sleep(.5)
