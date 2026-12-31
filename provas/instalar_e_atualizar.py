"""Prova em um Android de verdade: instala, guarda dados, derruba o app, atualiza por cima e confere que nada se perdeu."""
import re, subprocess, sys, time
import xml.etree.ElementTree as ET

APP, V1, V2, OUTRA, FOTOS = "ai.kouran.pessoal", *sys.argv[1:5]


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
    raise SystemExit("A tela não pôde ser lida.")


def achar(texto, rolar=True, exato=False):
    for _ in range(8):
        for no in tela():
            if texto in (no.get("text"), no.get("content-desc")) if exato else texto in (no.get("text") or ""): return no
        if rolar: adb("shell", "input", "swipe", "500", "1500", "500", "900", "300")
        time.sleep(1)
    raise SystemExit("Não apareceu na tela: " + texto + "\n" + "\n".join(n.get("text") for n in tela() if n.get("text")))


def tocar(texto):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", achar(texto, exato=True).get("bounds")))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(1.5)


def escrever(texto):
    """O comando de digitar do emulador às vezes engole o final. Digita aos poucos, confere e repete se faltar algo."""
    for _ in range(4):
        for i, palavra in enumerate(texto.split(" ")): adb("shell", "input", "text", ("%s" if i else "") + palavra); time.sleep(.6)
        time.sleep(1)
        if any(n.get("text") == texto for n in tela()): return
        adb("shell", "input", "keyevent", "123"); adb("shell", "input", "keyevent", *["67"] * (len(texto) + 5)); time.sleep(.5)
    raise SystemExit("Não consegui digitar: " + texto)


def foto(nome):
    with open(f"{FOTOS}/{nome}.png", "wb") as f: f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


def aparelho(): tocar("Este aparelho")


def abrir():
    adb("shell", "am", "force-stop", APP); adb("shell", "am", "start", "-W", "-n", APP + "/.TelaPrincipal"); time.sleep(3)


adb("install", V1); abrir(); time.sleep(5); foto("1-primeira-abertura")
tocar("Ensaio"); 
for i, nome in enumerate(["Ouvindo", "Falando"]): tocar(nome); time.sleep(3); foto(f"nucleo-{i}-{nome}")
abrir(); aparelho()
tocar("Sua anotação"); time.sleep(1); escrever("nada se perde")
adb("shell", "input", "keyevent", "111"); time.sleep(1)
tocar("Guardar anotação"); time.sleep(1)

# O Android derruba o app de propósito. O diagnóstico precisa contar depois.
adb("shell", "am", "crash", APP); time.sleep(3); abrir(); aparelho()
tocar("Copiar diagnóstico"); achar("Última falha"); foto("2-diagnostico-com-falha")

# A medição inteira, no Android emulado. Os números daqui não valem; vale chegar ao fim sem cair.
adb("shell", "pm", "grant", APP, "android.permission.RECORD_AUDIO")
for _ in range(20): adb("shell", "input", "keyevent", "24")
abrir(); aparelho(); tocar("Começar medição"); time.sleep(4); foto("4-medindo-animacao"); time.sleep(16); foto("5-medindo-microfone")
for _ in range(60):
    textos = [n.get("text") or "" for n in tela()]
    if "Não ouvi" in textos: tocar("Não ouvi")
    if any("Medição pronta" in t for t in textos): break
    time.sleep(3)
tocar("Copiar diagnóstico"); achar("Voz do Android:")
print("\n".join(n.get("text") for n in tela() if "Medições" in (n.get("text") or "")))
foto("6-medicao-pronta")

recusa = adb("install", "-r", OUTRA, ok=False)
assert "INSTALL_FAILED_UPDATE_INCOMPATIBLE" in recusa, "uma chave diferente deveria ser recusada: " + recusa
adb("install", "-r", V2); abrir(); aparelho()
achar("nada se perde"); achar("Este app já foi atualizado"); foto("3-depois-de-atualizar")
print("::notice title=Prova no Android::Instalou, guardou, registrou a queda, recusou outra chave, atualizou por cima e manteve tudo.")
