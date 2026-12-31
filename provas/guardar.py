"""Cópia de segurança, painel, núcleo flutuante e leitura de tela em um Android emulado, com um serviço de mentira nesta máquina."""
import importlib.util, os, sys, time


def trazer(nome):
    p = importlib.util.spec_from_file_location(nome, os.path.join(os.path.dirname(os.path.abspath(__file__)), nome + ".py")); m = importlib.util.module_from_spec(p); p.loader.exec_module(m)
    return m


a = trazer("apoio"); a.APP, a.FOTOS = "ai.kouran.pessoal.prova", sys.argv[2]
s = trazer("servico"); pedidos, vozes, desenhos, modo = s.pedidos, s.vozes, s.desenhos, s.modo


def perguntar(texto): a.tocar("Mensagem"); time.sleep(1); a.escrever(texto, "Mensagem"); a.tocar("Enviar")
def senha(campo, texto):
    for vez in range(6):
        a.esconder_teclado(); a.tocar(campo); time.sleep(2.5)
        if vez: a.adb("shell", "input", "keyevent", "123"); a.adb("shell", "input", "keyevent", *["67"] * 14); time.sleep(3)
        a.adb("shell", "input", "text", texto); time.sleep(3)
        cheio = [len(n.get("text") or "") for n in a.tela() if n.get("password") == "true"]
        if len(texto) in cheio and (campo != "Repita a senha" or cheio.count(len(texto)) == 2): a.esconder_teclado(); return
    a.foto("falha-senha"); raise SystemExit(f"a senha não entrou em {campo}: {cheio}")


def botao_do_android(*nomes, espera=25):
    fim = time.time() + espera
    while time.time() < fim:
        for n in a.tela():
            if (n.get("text") or "").lower() in nomes or (n.get("content-desc") or "").lower() in nomes: a.tocar(n.get("text") or n.get("content-desc")); return
        time.sleep(1)
    a.foto("falha-android")
    raise SystemExit(f"o Android não mostrou {nomes}: " + ", ".join(n.get("text") for n in a.tela() if n.get("text")))


a.adb("install", sys.argv[1]); a.abrir(); time.sleep(3)
a.abrir_ate("Adicionar uma chave grátis para conversar", "Adicionar e testar")
for _ in range(3):
    a.tocar("Chave de API"); time.sleep(2); a.adb("shell", "input", "text", "prova-abc"); time.sleep(2); a.tocar("Adicionar e testar"); time.sleep(6)
    if pedidos: break
a.achar("2 modelos grátis funcionam", espera=20); a.tocar("Voltar"); time.sleep(1)
perguntar("lembre que moro na Bahia"); a.achar("Fim da resposta", espera=25)

# Cópia com senha, em um arquivo do Android.
a.abrir(); a.abrir_ate("Abrir menu", "Configurações"); a.abrir_ate("Configurações", "Seu perfil"); a.achar("Proteção e cópia"); a.abrir_ate("Proteção e cópia", "Fazer cópia"); a.foto("p-guarda")
senha("Senha da cópia (8 letras ou mais)", "segredo123"); senha("Repita a senha", "segredo123"); a.tocar("Fazer cópia"); botao_do_android("save", "salvar"); a.achar("Cópia pronta", espera=40)

# Começa do zero e traz tudo de volta.
a.adb("shell", "pm", "clear", a.APP); a.abrir(); a.achar("Adicionar uma chave grátis")
a.abrir_ate("Abrir menu", "Configurações"); a.achar("Suas conversas aparecem aqui."); a.abrir_ate("Configurações", "Seu perfil"); a.achar("Proteção e cópia"); a.abrir_ate("Proteção e cópia", "Fazer cópia")
a.tocar("Trazer uma cópia"); time.sleep(3)
copia = next((n.get("text") for n in a.tela() if (n.get("text") or "").startswith("KouranAI-")), None)
if copia is None:
    botao_do_android("show roots", "mostrar raízes"); botao_do_android("downloads"); time.sleep(2); copia = next(n.get("text") for n in a.tela() if (n.get("text") or "").startswith("KouranAI-"))
a.tocar(copia); time.sleep(2)
senha("Senha usada na cópia", "errada123"); a.tocar("Substituir pelo que está na cópia"); a.achar("Senha errada", espera=30)
senha("Senha usada na cópia", "segredo123"); a.tocar("Substituir pelo que está na cópia"); time.sleep(12)
a.abrir(); a.abrir_ate("Abrir menu", "Memória"); a.achar("lembre que moro na Bahia"); a.foto("q-de-volta"); a.abrir_ate("Memória", "Usar a memória"); a.achar("moro na Bahia"); a.tocar("Voltar")
antes = len(pedidos); perguntar("oi"); time.sleep(8); assert len(pedidos) > antes, "a chave deveria voltar junto"

# Uma voz natural de verdade, baixada e falada dentro do Android emulado.
a.abrir(); a.abrir_ate("Abrir menu", "Configurações"); a.abrir_ate("Configurações", "Seu perfil"); a.achar("Vozes naturais e escuta"); a.abrir_ate("Vozes naturais e escuta", "Vozes naturais"); a.foto("w-vozes")
a.tocar("Baixar Faber, 63 MB"); fim = time.time() + 240
while time.time() < fim and a.tem("Baixar Faber, 63 MB") or a.tem("Cancelar"): time.sleep(3)
a.tocar("Faber"); time.sleep(12); a.tocar("Voltar"); a.achar("Este aparelho"); a.abrir_ate("Este aparelho", "Copiar diagnóstico"); a.tocar("Copiar diagnóstico"); medida = a.achar("ms de som em").get("text"); print(next(l for l in medida.splitlines() if "ms de som em" in l))

# O painel por cima de outro app, com o texto que outro app compartilhou.
a.adb("shell", "input", "keyevent", "3"); time.sleep(2)
a.adb("shell", "am", "start", "-a", "android.intent.action.SEND", "-t", "text/plain", "--es", "android.intent.extra.TEXT", "compartilhado", "-n", a.APP + "/ai.kouran.pessoal.Painel"); time.sleep(5)
a.achar("compartilhado", rolar=False); a.foto("r-painel"); a.adb("shell", "input", "keyevent", "4"); a.adb("shell", "input", "keyevent", "4"); time.sleep(2)

# O núcleo flutuante por cima dos ajustes do Android, e a leitura da tela de baixo.
a.adb("shell", "appops", "set", a.APP, "SYSTEM_ALERT_WINDOW", "allow")
a.adb("shell", "settings", "put", "secure", "enabled_accessibility_services", a.APP + "/ai.kouran.pessoal.fora.Olho"); a.adb("shell", "settings", "put", "secure", "accessibility_enabled", "1")
a.abrir(); a.abrir_ate("Abrir menu", "Configurações"); a.abrir_ate("Configurações", "Seu perfil"); a.achar("Fora do app"); a.abrir_ate("Fora do app", "Widget"); a.tocar_chave("Núcleo flutuante"); time.sleep(3); a.foto("s-fora")
a.adb("shell", "am", "start", "-W", "-a", "android.settings.SETTINGS"); time.sleep(4); a.foto("t-flutuante")
assert "NucleoFlutuante" in a.adb("shell", "dumpsys", "activity", "services", a.APP), "o núcleo flutuante deveria estar ligado"
janela = a.adb("shell", "dumpsys", "window", "windows"); assert "APPLICATION_OVERLAY" in janela.upper(), "o núcleo flutuante deveria estar na tela"
time.sleep(6); d = int(__import__("re").search(r"(\d+)", a.adb("shell", "wm", "density").splitlines()[-1]).group(1)) / 160
a.adb("shell", "input", "tap", str(int(38 * d)), str(int(500 + 38 * d))); time.sleep(5); a.foto("u-painel-flutuante")
perguntar("o que esta na tela"); a.achar("Li a tela", espera=30); a.foto("v-tela-lida")
print("::notice title=Prova de guardar e de fora do app::Cópia com senha, volta em app vazio, senha errada, painel, núcleo flutuante e leitura de tela.")
