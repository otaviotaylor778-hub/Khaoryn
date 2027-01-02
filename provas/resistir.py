"""Ele não pode sumir sozinho: encerrado pelo celular, tirado da lista, com a tela girada, ele volta. Mandado embora, fica fora. E nada derruba o app."""
import importlib.util, os, re, sys, time


def trazer(nome):
    p = importlib.util.spec_from_file_location(nome, os.path.join(os.path.dirname(os.path.abspath(__file__)), nome + ".py")); m = importlib.util.module_from_spec(p); p.loader.exec_module(m)
    return m


a = trazer("apoio"); a.APP, a.FOTOS = "ai.kouran.pessoal.prova", sys.argv[2]
s = trazer("servico"); pedidos, modo = s.pedidos, s.modo
NUCLEO = "Núcleo do Khaoryn. Toque para abrir a janela, segure para ver as opções."; TRACO = "Tracinho do Khaoryn. Puxe para dentro para abrir a janela."


def quedas(): return [l for l in a.adb("logcat", "-d", "-b", "crash", ok=False).splitlines() if "FATAL EXCEPTION" in l or "Process: " + a.APP in l or "Fatal signal" in l]
def sem_quedas(onde):
    if quedas(): print(a.adb("logcat", "-d", "-b", "crash", ok=False)[-6000:]); a.foto("caiu"); raise SystemExit("o app caiu: " + onde)
def pid(): return a.adb("shell", "pidof", a.APP, ok=False).strip()
def mandar(texto, resposta):
    a.tocar("Mensagem"); time.sleep(1); a.escrever(texto, "Mensagem"); a.tocar("Enviar"); a.achar(resposta, espera=25)
def ver(o_que, seg):
    fim = time.time() + seg
    while time.time() < fim:
        if a.tem(o_que): return True
        time.sleep(2)
    return False


a.adb("install", "-g", sys.argv[1]); a.sem_teclado_da_tela(); a.adb("shell", "appops", "set", a.APP, "SYSTEM_ALERT_WINDOW", "allow"); a.abrir(); time.sleep(3)
a.abrir_ate("Adicionar uma chave grátis para conversar", "Adicionar e testar")
for _ in range(3):
    a.senha("Chave de API", "prova-abc"); a.tocar("Adicionar e testar"); time.sleep(6)
    if pedidos: break
a.achar("2 modelos grátis funcionam", espera=20); a.tocar("Entendi"); a.tocar("Voltar"); time.sleep(1)

# Combinado na conversa, sem ir ao modelo: saiu do app, ele vem junto.
antes = len(pedidos); mandar("quando eu fechar o app venha comigo em formato de icone", "eu continuo na tela"); mandar("desative o balao", "desligado"); assert len(pedidos) == antes, "ordem clara não deveria ir ao modelo"; a.foto("1-combinado")
a.adb("shell", "input", "keyevent", "3"); a.JANELAS = ["--windows"]; assert ver(NUCLEO, 30), "ele deveria vir junto"; a.foto("2-veio-junto"); sem_quedas("ao sair do app")

# O celular encerra o processo no meio, como a economia de bateria faz. Ele volta sozinho.
a.adb("root", ok=False); time.sleep(3); a.adb("wait-for-device"); a.adb("reverse", "tcp:8099", "tcp:8099", ok=False)
for vez in range(3):
    velho = pid(); assert velho, "o app deveria estar vivo"; a.adb("shell", "kill", "-9", *velho.split()); time.sleep(4)
    assert ver(NUCLEO, 75), f"encerrado pela {vez + 1}ª vez, ele deveria voltar"; assert pid() != velho; sem_quedas("ao voltar depois de encerrado")
a.foto("3-voltou")

# Tirado da lista de apps abertos.
tarefa = re.findall(r"taskId=(\d+)[^\n]*" + re.escape(a.APP), a.adb("shell", "am", "stack", "list", ok=False)) or re.findall(r"Task\{[^\n]*#(\d+)[^\n]*" + re.escape(a.APP), a.adb("shell", "dumpsys", "activity", "recents", ok=False))
if tarefa: a.adb("shell", "am", "stack", "remove", tarefa[0], ok=False); time.sleep(3)
assert ver(NUCLEO, 40), "fora da lista de apps, ele deveria continuar"; sem_quedas("ao sair da lista")

# Tela deitada, como em um jogo.
a.adb("shell", "settings", "put", "system", "accelerometer_rotation", "0"); a.adb("shell", "settings", "put", "system", "user_rotation", "1"); time.sleep(5); a.adb("shell", "am", "start", "-a", "android.settings.SETTINGS"); time.sleep(5)
no = next((n for n in a.tela() if n.get("content-desc") == NUCLEO), None); assert no is not None, "deitado, ele deveria continuar na tela"; x0, y0, x1, y1 = map(int, re.findall(r"-?\d+", no.get("bounds"))); assert y1 <= 1080 and x1 > 0 and x0 < 2400, ("fora da tela", no.get("bounds")); a.foto("4-deitado")
a.adb("shell", "settings", "put", "system", "user_rotation", "0"); time.sleep(4); sem_quedas("ao girar")

# Vira o tracinho, e o tracinho também volta.
a.adb("shell", "am", "start", "-W", "-n", a.APP + "/ai.kouran.pessoal.TelaPrincipal"); time.sleep(4); a.JANELAS = []; a.usar_teclado_de_prova(); mandar("vire um tracinho no canto da tela", "tracinho na beirada"); a.adb("shell", "input", "keyevent", "3"); a.JANELAS = ["--windows"]; assert ver(TRACO, 30); a.foto("5-tracinho")
a.adb("shell", "kill", "-9", *pid().split()); time.sleep(4); assert ver(TRACO, 75), "o tracinho deveria voltar"
x0, y0, x1, y1 = map(int, re.findall(r"-?\d+", next(n for n in a.tela() if n.get("content-desc") == TRACO).get("bounds"))); m = (y0 + y1) // 2; dentro = x0 - 320 if x0 > 500 else x1 + 320
a.adb("shell", "input", "swipe", str((x0 + x1) // 2), str(m), str(dentro), str(m), "350"); a.achar("Mensagem na janela", espera=20, rolar=False, exato=True); a.foto("6-puxado"); a.tocar("Minimizar"); time.sleep(2); assert ver(TRACO, 10); sem_quedas("no tracinho")

# Mandado embora, ele não volta sozinho.
a.adb("shell", "am", "start", "-W", "-n", a.APP + "/ai.kouran.pessoal.TelaPrincipal"); time.sleep(4); a.JANELAS = []; a.usar_teclado_de_prova(); a.tocar("Mensagem"); a.escrever("suma da tela", "Mensagem"); a.tocar("Enviar"); time.sleep(5)
a.adb("shell", "input", "keyevent", "3"); a.JANELAS = ["--windows"]; time.sleep(4); assert not a.tem(TRACO) and not a.tem(NUCLEO), "mandado embora, ele sai"
a.JANELAS = []

# A tela de funções: criar, editar e apagar à mão.
a.adb("shell", "am", "start", "-W", "-n", a.APP + "/ai.kouran.pessoal.TelaPrincipal"); time.sleep(4); a.usar_teclado_de_prova(); a.abrir_ate("Abrir menu", "Nova conversa"); a.tocar("Funções e botões"); a.achar("Criar função", espera=10); a.foto("7-funcoes"); a.tocar("Criar função"); a.tocar("Dizer a frase")
a.tocar("Qual frase"); a.escrever("modo foco", "Qual frase"); a.esconder_teclado(); a.tocar("Diga como se pedisse a ele"); a.escrever("desligue a memoria", "Diga como se pedisse a ele"); a.esconder_teclado(); a.foto("8-editor"); a.tocar("Guardar função"); a.achar("Dizer a frase “modo foco”", espera=10); a.foto("9-guardada"); sem_quedas("na tela de funções")

# Dedos aleatórios por todo o app, para achar o que ninguém pensou em testar.
a.adb("shell", "settings", "put", "secure", "show_ime_with_hard_keyboard", "0", ok=False)
saida = a.adb("shell", "monkey", "-p", a.APP, "-s", "77", "--pct-syskeys", "0", "--pct-appswitch", "4", "--pct-majornav", "4", "--throttle", "90", "--ignore-timeouts", "--ignore-security-exceptions", "3500", ok=False); print(saida[-600:]); time.sleep(3); a.foto("10-depois-dos-dedos"); sem_quedas("com toques aleatórios")
print("::notice title=Prova de resistência::Vem junto, volta depois de encerrado, tirado da lista e girado, traço fluido, vai embora só quando mandado, funções criadas à mão e 3.500 toques aleatórios sem cair.")
