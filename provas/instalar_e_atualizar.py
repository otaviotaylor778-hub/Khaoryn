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
        if bruto.startswith("<?xml"): return list(ET.fromstring(bruto).iter("node"))
        time.sleep(2)
    raise SystemExit("A tela não pôde ser lida.")


def achar(texto, rolar=True):
    for _ in range(8):
        for no in tela():
            if texto in (no.get("text") or ""): return no
        if rolar: adb("shell", "input", "swipe", "500", "1500", "500", "900", "300")
        time.sleep(1)
    raise SystemExit("Não apareceu na tela: " + texto + "\n" + "\n".join(n.get("text") for n in tela() if n.get("text")))


def tocar(texto):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", achar(texto).get("bounds")))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(1.5)


def foto(nome):
    with open(f"{FOTOS}/{nome}.png", "wb") as f: f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


def abrir():
    adb("shell", "am", "force-stop", APP); adb("shell", "am", "start", "-W", "-n", APP + "/.TelaPrincipal"); time.sleep(3)


adb("install", V1); abrir(); foto("1-primeira-abertura")
tocar("Sua anotação"); adb("shell", "input", "text", "nada%sse%sperde")
# O emulador pode demorar a entregar as letras. Se alguma se perder de vez, a prova falha aqui.
achar("nada se perde", rolar=False)
adb("shell", "input", "keyevent", "111"); time.sleep(1)
tocar("Guardar anotação"); achar("Anotação guardada")

# O Android derruba o app de propósito. O diagnóstico precisa contar depois.
adb("shell", "am", "crash", APP); time.sleep(3); abrir()
tocar("Copiar diagnóstico"); achar("Última falha"); foto("2-diagnostico-com-falha")

recusa = adb("install", "-r", OUTRA, ok=False)
assert "INSTALL_FAILED_UPDATE_INCOMPATIBLE" in recusa, "uma chave diferente deveria ser recusada: " + recusa
adb("install", "-r", V2); abrir()
achar("nada se perde"); achar("0.1.0 (1) → 0.1.0-prova (2)"); foto("3-depois-de-atualizar")
print("::notice title=Prova no Android::Instalou, guardou, registrou a queda, recusou outra chave, atualizou por cima e manteve tudo.")
