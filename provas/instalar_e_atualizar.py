"""Prova em um Android de verdade: instala, guarda dados, derruba o app, mede, atualiza por cima e confere que nada se perdeu."""
import importlib.util, sys, time

V1, V2, OUTRA = sys.argv[1:4]
base = importlib.util.spec_from_file_location("apoio", __file__.replace("instalar_e_atualizar", "apoio")); a = importlib.util.module_from_spec(base); base.loader.exec_module(a)
a.APP, a.FOTOS = "ai.kouran.pessoal", sys.argv[4]


def aparelho():
    for vez in range(3):
        try: a.abrir_ate("Abrir menu", "Configurações"); a.abrir_ate("Configurações", "Guardar nome"); a.achar("Este aparelho"); a.abrir_ate("Este aparelho", "Copiar diagnóstico"); a.achar("Diagnóstico"); return
        except SystemExit:
            if vez == 2: raise
            a.abrir()


a.adb("install", V1); a.abrir(); time.sleep(5); a.foto("1-primeira-abertura")
aparelho()
a.tocar("Sua anotação"); time.sleep(1); a.escrever("nada se perde")
a.adb("shell", "input", "keyevent", "111"); time.sleep(1)
a.tocar("Guardar anotação"); time.sleep(1)

# O Android derruba o app de propósito. O diagnóstico precisa contar depois.
a.adb("shell", "am", "crash", a.APP); time.sleep(3); a.abrir(); aparelho()
a.tocar("Copiar diagnóstico"); a.achar("Última falha"); a.foto("2-diagnostico-com-falha")

# A medição inteira, no Android emulado. Os números daqui não valem; vale chegar ao fim sem cair.
a.adb("shell", "pm", "grant", a.APP, "android.permission.RECORD_AUDIO")
for _ in range(20): a.adb("shell", "input", "keyevent", "24")
a.abrir(); aparelho(); a.tocar("Começar medição"); time.sleep(4); a.foto("4-medindo-animacao"); time.sleep(16); a.foto("5-medindo-microfone")
for _ in range(60):
    textos = [n.get("text") or "" for n in a.tela()]
    if "Não ouvi" in textos: a.tocar("Não ouvi")
    if any("Medição pronta" in t for t in textos): break
    time.sleep(3)
a.tocar("Copiar diagnóstico"); a.achar("Voz do Android:")
print("\n".join(n.get("text") for n in a.tela() if "Medições" in (n.get("text") or "")))
a.foto("6-medicao-pronta")

recusa = a.adb("install", "-r", OUTRA, ok=False)
assert "INSTALL_FAILED_UPDATE_INCOMPATIBLE" in recusa, "uma chave diferente deveria ser recusada: " + recusa
a.adb("install", "-r", V2); a.abrir(); aparelho()
a.achar("nada se perde"); a.achar("Este app já foi atualizado"); a.foto("3-depois-de-atualizar")
print("::notice title=Prova no Android::Instalou, guardou, registrou a queda, recusou outra chave, atualizou por cima e manteve tudo.")
