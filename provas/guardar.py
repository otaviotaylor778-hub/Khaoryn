"""Cópia de segurança, painel, núcleo flutuante e leitura de tela em um Android emulado, com um serviço de mentira nesta máquina."""
import importlib.util, os, re, sys, time


def trazer(nome):
    p = importlib.util.spec_from_file_location(nome, os.path.join(os.path.dirname(os.path.abspath(__file__)), nome + ".py")); m = importlib.util.module_from_spec(p); p.loader.exec_module(m)
    return m


a = trazer("apoio"); a.APP, a.FOTOS = "ai.kouran.pessoal.prova", sys.argv[2]
s = trazer("servico"); pedidos, vozes, desenhos, modo = s.pedidos, s.vozes, s.desenhos, s.modo


def perguntar(texto):
    a.tocar("Mensagem"); time.sleep(1); a.escrever(texto, "Mensagem"); antes = len(pedidos)
    for _ in range(3):  # o emulador sobrecarregado às vezes perde o toque; conferir pela tela desligaria o serviço que a lê
        if not a.tem("Enviar"): return  # saiu entre uma olhada e outra
        a.tocar("Enviar")
        for _ in range(12):
            if len(pedidos) > antes or modo.get("sem_rede"): return
            time.sleep(1)
        if not a.tem("Enviar"): return
def botao_do_android(*nomes, espera=25):
    fim = time.time() + espera
    while time.time() < fim:
        for n in a.tela():
            if (n.get("text") or "").lower() in nomes or (n.get("content-desc") or "").lower() in nomes: a.tocar(n.get("text") or n.get("content-desc")); return
        time.sleep(1)
    a.foto("falha-android")
    raise SystemExit(f"o Android não mostrou {nomes}: " + ", ".join(n.get("text") for n in a.tela() if n.get("text")))


a.adb("install", sys.argv[1]); a.sem_teclado_da_tela(); a.abrir(); time.sleep(3)
a.abrir_ate("Adicionar uma chave grátis para conversar", "Adicionar e testar")
for _ in range(3):
    a.senha("Chave de API", "prova-abc"); a.tocar("Adicionar e testar"); time.sleep(6)
    if pedidos: break
a.achar("2 modelos grátis funcionam", espera=20); a.tocar("Entendi"); a.tocar("Voltar"); time.sleep(1)
perguntar("lembre que moro na Bahia"); a.achar("Fim da resposta", espera=25)

# Cópia com senha, em um arquivo do Android.
a.abrir(); a.abrir_ate("Abrir menu", "Configurações"); a.abrir_ate("Configurações", "Guardar nome"); a.achar("Proteção e cópia"); a.abrir_ate("Proteção e cópia", "Fazer cópia"); a.foto("p-guarda")
a.senha("Senha da cópia (8 letras ou mais)", "segredo123"); a.senha("Repita a senha", "segredo123"); a.tocar("Fazer cópia"); botao_do_android("save", "salvar"); a.achar("Cópia pronta", espera=40)

# Começa do zero e traz tudo de volta.
a.adb("shell", "pm", "clear", a.APP); a.abrir(); a.achar("Adicionar uma chave grátis")
a.abrir_ate("Abrir menu", "Configurações"); a.achar("Suas conversas aparecem aqui."); a.abrir_ate("Configurações", "Guardar nome"); a.achar("Proteção e cópia"); a.abrir_ate("Proteção e cópia", "Fazer cópia")
a.tocar("Trazer uma cópia"); time.sleep(3)
copia = next((n.get("text") for n in a.tela() if (n.get("text") or "").startswith("Khaoryn-")), None)
if copia is None:
    botao_do_android("show roots", "mostrar raízes"); botao_do_android("downloads"); time.sleep(2); copia = next(n.get("text") for n in a.tela() if (n.get("text") or "").startswith("Khaoryn-"))
a.tocar(copia); time.sleep(2)
a.senha("Senha usada na cópia", "errada123"); a.tocar("Substituir pelo que está na cópia"); a.achar("Senha errada", espera=30)
a.senha("Senha usada na cópia", "segredo123"); a.tocar("Substituir pelo que está na cópia"); time.sleep(12)
a.abrir(); a.abrir_ate("Abrir menu", "Configurações"); a.achar("lembre que moro na Bahia"); a.foto("q-de-volta"); a.abrir_ate("Configurações", "Guardar nome"); a.abrir_ate("Memória", "Usar a memória"); a.achar("moro na Bahia"); a.tocar("Voltar"); time.sleep(1); a.achar("Seu perfil"); a.tocar("Voltar")
antes = len(pedidos); perguntar("oi"); a.achar("Fim da resposta", espera=40); assert len(pedidos) > antes, "a chave deveria voltar junto"

# Uma voz natural de verdade, baixada e falada dentro do Android emulado.
a.abrir(); a.abrir_ate("Abrir menu", "Configurações"); a.abrir_ate("Configurações", "Guardar nome"); a.achar("Vozes naturais e escuta"); a.abrir_ate("Vozes naturais e escuta", "Vozes naturais"); a.foto("w-vozes")
fim = time.time() + 420
while time.time() < fim:
    if a.tem("Baixar Faber, 63 MB"): a.tocar("Baixar Faber, 63 MB")
    elif not a.tem("Cancelar"): break
    time.sleep(3)
a.tocar("Faber"); time.sleep(12); a.tocar("Voltar"); a.achar("Este aparelho"); a.abrir_ate("Este aparelho", "Copiar diagnóstico"); a.tocar("Copiar diagnóstico"); medida = a.achar("ms de som em").get("text"); print(next(l for l in medida.splitlines() if "ms de som em" in l))

# O painel por cima de outro app, com o texto que outro app compartilhou.
a.adb("shell", "input", "keyevent", "3"); time.sleep(2)
a.adb("shell", "am", "start", "-a", "android.intent.action.SEND", "-t", "text/plain", "--es", "android.intent.extra.TEXT", "compartilhado", "-n", a.APP + "/ai.kouran.pessoal.Painel"); time.sleep(5)
a.achar("compartilhado", rolar=False); a.foto("r-painel"); a.adb("shell", "input", "keyevent", "4"); a.adb("shell", "input", "keyevent", "4"); time.sleep(2)

# O núcleo flutuante por cima dos ajustes do Android, e a leitura da tela de baixo.
a.adb("shell", "appops", "set", a.APP, "SYSTEM_ALERT_WINDOW", "allow")
# Outro app tenta abrir o Khaoryn já ligando: sem o passe, só a tela normal aparece.
a.adb("shell", "am", "start", "-W", "-n", a.APP + "/ai.kouran.pessoal.TelaPrincipal", "--es", "acao", "ligar", "--es", "passe", "errado"); time.sleep(5); a.foto("r2-sem-passe"); assert not a.tem("Encerrar"), "outro app não pode iniciar uma ligação"
a.abrir(); a.abrir_ate("Abrir menu", "Configurações"); a.abrir_ate("Configurações", "Guardar nome"); a.achar("Fora do app"); a.abrir_ate("Fora do app", "Núcleo flutuante"); a.tocar_chave("Núcleo flutuante"); time.sleep(4); a.foto("s-fora")
# Forçar a parada do app desliga a leitura de tela, então ela é ligada só agora.
a.adb("shell", "settings", "put", "secure", "enabled_accessibility_services", a.APP + "/ai.kouran.pessoal.fora.Olho"); a.adb("shell", "settings", "put", "secure", "accessibility_enabled", "1")
# Os ajustes do Android escondem janelas flutuantes, então a prova usa o telefone.
a.adb("shell", "am", "start", "-W", "-a", "android.intent.action.DIAL", "-d", "tel:12345"); time.sleep(5); a.foto("t-flutuante")
print("leitura de tela:", re.findall(r"(?:Bound|Enabled) services:.*", a.adb("shell", "dumpsys", "accessibility"))[:2])
assert "NucleoFlutuante" in a.adb("shell", "dumpsys", "activity", "services", a.APP), "o núcleo flutuante deveria estar ligado"
partes = a.adb("shell", "dumpsys", "window", "windows").split("Window #"); bolha = next((p for p in partes if "appop=SYSTEM_ALERT_WINDOW" in p and a.APP in p), None)
assert bolha, "o núcleo flutuante deveria estar na tela"
x1, y1, x2, y2 = map(int, re.search(r"frame=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", bolha).groups()); time.sleep(8)
a.JANELAS = ["--windows"]
for _ in range(6):  # com o emulador sobrecarregado, o primeiro toque pode se perder
    a.adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2)); time.sleep(8)
    if a.tem("Mensagem na janela"): break
    a.travou()
a.foto("u-janela"); a.tocar("Opções do núcleo"); a.achar("Notificações", rolar=False); a.foto("u-opcoes"); a.tocar("Voltar na janela"); time.sleep(2)


def janela():
    """O lugar da janela livre: a maior das janelas do app por cima dos outros."""
    l = [tuple(map(int, re.search(r"frame=\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", p).groups())) for p in a.adb("shell", "dumpsys", "window", "windows").split("Window #") if "appop=SYSTEM_ALERT_WINDOW" in p and a.APP in p]
    return max(l, key=lambda q: (q[2] - q[0]) * (q[3] - q[1]))


# Tamanho livre: o canto da esquerda estica sem tirar a direita do lugar.
e, c, d, b = janela(); a.adb("shell", "input", "swipe", str(e + 25), str(b - 25), str(e - 15), str(b + 215), "900"); time.sleep(3); e2, c2, d2, b2 = janela(); a.foto("u-esticada")
assert b2 - c2 > b - c + 120 and e2 < e and abs(d2 - d) < 6 and c2 == c, f"deveria esticar: {(e, c, d, b)} -> {(e2, c2, d2, b2)}"
a.tocar("Mensagem na janela"); time.sleep(1); a.escrever("o que esta na tela", "Mensagem na janela"); a.tocar("Enviar da janela")
for _ in range(40):  # ler a tela com o uiautomator desliga o serviço por um instante: espera pelo servidor
    if any("Resultado de ver_tela" in str(p["messages"][-1]["content"]) for p in pedidos): break
    time.sleep(1)
time.sleep(8); a.achar("Li a tela", espera=30, rolar=False); a.foto("v-tela-lida"); a.tocar("Fechar janela"); time.sleep(2); assert not a.tem("Mensagem na janela"), "a janela deveria fechar"
print("::notice title=Prova de guardar e de fora do app::Cópia com senha, volta em app vazio, senha errada, painel, núcleo flutuante e leitura de tela.")
