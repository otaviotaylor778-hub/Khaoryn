"""Mexer em outros apps, chamar agente, criar habilidade e continuar conversa cheia, com apps e serviço de mentira."""
import re, importlib.util, os, sys, time


def trazer(nome):
    p = importlib.util.spec_from_file_location(nome, os.path.join(os.path.dirname(os.path.abspath(__file__)), nome + ".py")); m = importlib.util.module_from_spec(p); p.loader.exec_module(m)
    return m


a = trazer("apoio"); a.APP, a.FOTOS = "ai.kouran.pessoal.prova", sys.argv[2]
s = trazer("servico"); pedidos, modo = s.pedidos, s.modo


def perguntar(texto):
    a.tocar("Mensagem"); time.sleep(1); a.escrever(texto, "Mensagem"); antes = len(pedidos)
    for _ in range(3):  # o emulador sobrecarregado às vezes perde o toque; conferir pela tela desligaria o serviço que a lê
        if not a.tem("Enviar"): return  # saiu entre uma olhada e outra
        a.tocar("Enviar")
        for _ in range(12):
            if len(pedidos) > antes or modo.get("sem_rede"): return
            time.sleep(1)
        if not a.tem("Enviar"): return
def mandar(texto, espera):
    """Ordem que o app cumpre sozinho, sem chamar o servidor. Só olha a tela depois, para não desligar o serviço que a lê."""
    a.tocar("Mensagem"); time.sleep(1); a.escrever(texto, "Mensagem"); antes = len(pedidos); a.tocar("Enviar"); time.sleep(espera)
    assert len(pedidos) == antes, "ordem clara não deveria ir ao modelo"
def resultado(de): return next((m["content"] for p in reversed(pedidos) for m in reversed(p["messages"]) if isinstance(m["content"], str) and m["content"].startswith("Resultado de " + de)), "")


def esperar(de, seg=60):
    """Ler a tela com o uiautomator desliga o serviço de tela por um instante, então a espera é pelo lado do servidor."""
    antes = len(pedidos); fim = time.time() + seg
    while time.time() < fim:
        if any(isinstance(p["messages"][-1]["content"], str) and p["messages"][-1]["content"].startswith("Resultado de " + de) for p in pedidos[max(0, antes - 1):]): time.sleep(7); return resultado(de)
        time.sleep(1)
    a.foto("falha-" + de); raise SystemExit("não terminou: " + de)


def maos():
    """Parar o app à força desliga o serviço de tela: liga de novo."""
    a.adb("shell", "settings", "put", "secure", "enabled_accessibility_services", "null"); time.sleep(1)
    a.adb("shell", "settings", "put", "secure", "enabled_accessibility_services", a.APP + "/ai.kouran.pessoal.fora.Olho"); a.adb("shell", "settings", "put", "secure", "accessibility_enabled", "1"); time.sleep(3)


a.adb("install", sys.argv[1]); a.adb("install", sys.argv[3]); a.sem_teclado_da_tela(); a.abrir(); time.sleep(3)
a.abrir_ate("Adicionar uma chave grátis para conversar", "Adicionar e testar")
# Sem nada copiado, ou com um formato desconhecido, o app diz o que houve em vez de ficar calado.
a.senha("Chave de API", "chavedesconhecida123"); a.tocar("Adicionar e testar"); a.achar("De onde é esta chave?", espera=10); a.foto("1-de-onde")
for _ in range(5):
    if not a.tem("De onde é esta chave?"): break
    a.adb("shell", "input", "keyevent", "4"); time.sleep(3)
for _ in range(3):
    a.senha("Chave de API", "prova-abc"); a.tocar("Adicionar e testar"); time.sleep(6)
    if pedidos: break
a.achar("2 modelos grátis funcionam", espera=20); a.foto("2-chave"); a.tocar("Entendi"); a.tocar("Voltar"); time.sleep(1)
maos()

# Agente chamado pela conversa: ele entra sem o dono escrever mais nada.
modo["respostas"] = {"xame o planejadro pra conversa": "Oi, sou o Planejador."}
perguntar("xame o planejadro pra conversa"); a.achar("Oi, sou o Planejador", espera=20); a.achar("Planejador ·"); a.foto("3-agente")
assert "Planejador" in pedidos[-1]["messages"][0]["content"] and "acabou de chamar" in pedidos[-1]["messages"][0]["content"]
modo["respostas"] = {"crie uma habilidade de legenda": "[[usar: criar_habilidade | Legenda curta | quando pedir legenda de video | Escreva tres legendas com ate doze palavras.]]", "Resultado de criar_habilidade": "Criei a habilidade."}
modo["respostas"]["coringa."] = "[[usar: criar_habilidade | Coringa domestica | quando falar de caes | Escreva sobre caes.]]"; modo["respostas"]["Resultado de criar_habilidade"] = "Criei a habilidade."
perguntar("Coringa."); time.sleep(8); assert not a.tem("Posso fazer isso?") and "não pediu" in resultado("criar_habilidade"), "uma palavra solta não cria nada"
perguntar("crie uma habilidade de legenda"); a.achar("Criei a habilidade", espera=20); assert "criada" in resultado("criar_habilidade"), resultado("criar_habilidade")
perguntar("quero uma legenda para o video"); time.sleep(8); assert "tres legendas" in pedidos[-1]["messages"][0]["content"], "a habilidade criada deveria entrar sozinha"

# WhatsApp: a pessoa certa, o texto certo, enviado de verdade e sem perguntar de novo.
mandar("entre no meu whatsapp e envie um oi pra mestre splinter", 45); a.achar("Mensagem enviada no WhatsApp para Mestre Splinter: “oi”", espera=20); a.foto("5-enviada")
a.adb("shell", "input", "keyevent", "4"); time.sleep(3); a.achar("ENVIADA PARA Mestre Splinter: oi", rolar=False); a.foto("6-no-whatsapp")

# Ler as pendentes, e perguntar antes quando o texto não é o que o dono falou.
modo["respostas"] = {"veja as pendentes": "[[usar: whatsapp_ler]]", "Resultado de whatsapp_ler": "Li as pendentes.", "avise que vou atrasar": "[[usar: whatsapp_enviar | Ana Paula | vou atrasar]]", "Resultado de whatsapp_enviar": "Certo."}
a.adb("shell", "input", "keyevent", "3"); a.abrir(); maos(); perguntar("veja as pendentes"); esperar("whatsapp_ler"); a.achar("Li as pendentes", espera=10)
r = resultado("whatsapp_ler"); assert "Ana Paula" in r and "Família" in r and "Trabalho" not in r, r
perguntar("avise que vou atrasar"); a.achar("Ana Paula", espera=20); a.foto("7-pergunta"); a.tocar("Cancelar"); a.achar("Certo.", espera=20); assert "não autorizou" in resultado("whatsapp_enviar")
# Explicado uma vez, o apelido vale: a mensagem sai para o nome salvo, sem perguntar.
mandar("quando eu falar hamster é o mestre splinter", 6); a.achar("quando ele disser", espera=20); maos()
modo["respostas"]["manda um e ai pro hamster"] = "[[usar: whatsapp_enviar | hamster | e ai]]"; perguntar("manda um e ai pro hamster"); esperar("whatsapp_enviar", 90); assert "para Mestre Splinter: “e ai”" in resultado("whatsapp_enviar"), resultado("whatsapp_enviar")

# Sem placa gráfica, abrir já desenhando o corpo de um agente trava o Android emulado: daqui em diante, outra conversa.
a.abrir(); maos(); mandar("novo chat", 4)
# Próximo vídeo: o dedo vai para cima, e não para o lado.
modo["respostas"] = {"deslize dois videos pra mim": "[[usar: rolar_tela | baixo | 2]]", "Resultado de rolar_tela": "Passei dois."}
a.adb("shell", "am", "start", "-W", "-n", "com.whatsapp/prova.falso.Videos"); time.sleep(3)
a.adb("shell", "am", "start", "-n", a.APP + "/ai.kouran.pessoal.Painel"); time.sleep(5); perguntar("deslize dois videos pra mim"); esperar("rolar_tela"); a.achar("Passei dois", espera=10)
assert "Video 3" in resultado("rolar_tela"), resultado("rolar_tela")
mandar("rola a tela do tiktok pra baixo pro proximo video", 12); a.achar("Deslizei para baixo", espera=15); a.adb("shell", "input", "keyevent", "4"); time.sleep(3); a.achar("Video 4", rolar=False)
# Dizer que fez sem fazer não passa: o app cobra a ferramenta.
a.adb("shell", "input", "keyevent", "3"); a.abrir(); maos(); modo["respostas"] = {"me lembre de regar a horta": "Pronto, marquei o lembrete!", "você disse que fez": "[[usar: calcular | 2+2]]", "Resultado de calcular": "Agora sim."}
perguntar("me lembre de regar a horta"); a.achar("Agora sim", espera=40)

# Conversa cheia: avisa, e a nova já sabe do assunto.
modo["respostas"] = {"escreva muito": "palavra repetida " * 2_300}
a.adb("shell", "input", "keyevent", "3"); a.abrir(); maos(); perguntar("escreva muito"); a.achar("Esta conversa está cheia", espera=400); a.foto("8-cheia")
modo["respostas"] = {}; a.tocar("Continuar em um novo chat"); a.achar("Continuando “", espera=60); a.foto("9-continuacao")
antes = len(pedidos); perguntar("onde paramos"); time.sleep(8); assert len(pedidos) > antes and "já conversaram" in pedidos[-1]["messages"][0]["content"], "o resumo deve ir junto"
# Sair e voltar não cria conversa: outra só nasce quando o dono pede.
a.adb("shell", "input", "keyevent", "3"); time.sleep(35); a.adb("shell", "am", "start", "-W", "-n", a.APP + "/ai.kouran.pessoal.TelaPrincipal"); time.sleep(3); assert not a.tem("Seu assistente de IA avançado.\nComo posso te ajudar hoje?"), "a conversa deveria continuar"; a.foto("10-a-mesma")
perguntar("crie um botao pra voce voltar pro formato do game turbo"); a.achar("criei o botão", espera=20); a.foto("10b-botao-criado")
perguntar("sempre que eu te der dois toques, analise isso pra mim"); a.achar("Função criada", espera=20); perguntar("novo chat"); a.achar("Como posso te ajudar hoje", espera=10); a.foto("10c-nova-pedida")

# Chamar pela voz, com falas de uma voz sintética postas no lugar do microfone.
AQUI = os.path.join(os.path.dirname(os.path.abspath(__file__)), "falas"); LA = f"/sdcard/Android/data/{a.APP}/files/falas"
def dizer(*nomes):
    for n in nomes: a.adb("push", f"{AQUI}/{n}.pcm", f"/sdcard/{n}.pcm"); a.adb("shell", f"cp /sdcard/{n}.pcm {LA}/{n}.tmp; chmod 777 {LA}/{n}.tmp; mv {LA}/{n}.tmp {LA}/{n}.pcm")


a.adb("shell", f"mkdir -p {LA}; chmod -R 777 /sdcard/Android/data/{a.APP}", ok=False); a.adb("shell", "pm", "grant", a.APP, "android.permission.RECORD_AUDIO"); a.adb("shell", "pm", "grant", a.APP, "android.permission.POST_NOTIFICATIONS", ok=False); a.adb("shell", "appops", "set", a.APP, "SYSTEM_ALERT_WINDOW", "allow")
a.abrir_ate("Abrir menu", "Configurações"); a.abrir_ate("Configurações", "Guardar nome"); a.foto("11-ajustes"); a.abrir_ate("Aparência e personalidade", "Oceano"); a.tocar("Oceano"); a.foto("12-oceano"); a.tocar("Singularidade"); a.tocar("Voltar")
a.achar("Fora do app"); a.abrir_ate("Fora do app", "Núcleo flutuante"); a.achar("Ensinar a minha voz"); a.abrir_ate("Ensinar a minha voz", "Começar"); dizer(*[f"{i:02d}" for i in range(1, 11)]); a.tocar("Começar"); time.sleep(75); a.achar("Aprendi sua voz", espera=120); a.foto("13-aprendeu"); dizer("11"); a.tocar("Testar me chamando"); a.achar("Ouvi você", espera=40); a.tocar("Concluir"); time.sleep(2)
for _ in range(6):
    if a.tem("Ativação por voz"): break
    a.adb("shell", "input", "swipe", "500", "900", "500", "1400", "300"); time.sleep(1)
time.sleep(5); assert "fora.Escuta" in a.adb("shell", "dumpsys", "activity", "services", a.APP), "a escuta deveria estar ligada"
a.adb("shell", "input", "keyevent", "3"); time.sleep(3); a.JANELAS = ["--windows"]; antes = len(pedidos)
# O som do nome não basta: falando dele para um amigo, nada aparece.
modo["ouvido"] = "eu uso o Caorin todo dia no celular"; n = len(s.vozes); dizer("pedido"); time.sleep(14); assert len(s.vozes) > n, "a frase deveria ter sido conferida"; assert len(pedidos) == antes and not a.tem("Mensagem na janela"), "falar dele não é chamar"
modo["ouvido"] = "Caorin, analise isso pra mim"; modo["respostas"] = {"analise isso pra mim": "Analisei para voce."}
dizer("outra"); time.sleep(12); assert len(pedidos) == antes and not a.tem("Mensagem na janela"), "outra frase não pode chamar"
dizer("pedido"); a.achar("Analisei para voce", espera=60, rolar=False); a.foto("14-chamado-pela-voz"); assert len(pedidos) > antes
a.tocar("Opções do núcleo"); time.sleep(3); a.foto("14b-tudo-do-app"); a.achar("Analisar a tela", rolar=False); a.tocar("Voltar na janela"); time.sleep(2)
# Mudar de forma por voz, sem frase decorada, e puxar o tracinho para abrir de novo.
TRACO = "Tracinho do Khaoryn. Puxe para dentro para abrir a janela."
modo["ouvido"] = "Caorin, fique igual aquele tracinho do game turbo no canto da tela"; time.sleep(4); dizer("pedido"); a.achar(TRACO, espera=40, rolar=False, exato=True); a.foto("14c-tracinho"); assert not a.tem("Mensagem na janela"); a.tocar(TRACO); a.achar("Mensagem na janela", espera=20, rolar=False, exato=True); a.foto("14d-do-tracinho"); a.tocar("Fechar janela"); time.sleep(2); a.achar(TRACO, rolar=False, exato=True)
modo["ouvido"] = "Caorin"; dizer("pedido"); a.achar("Mensagem na janela", espera=40, rolar=False, exato=True)
modo["ouvido"] = "já chega"; time.sleep(6); dizer("chega"); time.sleep(14); a.foto("15-ja-chega"); assert not a.tem("Mensagem na janela"), "já chega deveria fechar a janela"
assert "fora.Escuta" in a.adb("shell", "dumpsys", "activity", "services", a.APP), "a escuta continua depois do já chega"
# Só o núcleo na tela: atende dali com um balão, a janela minimizada não leva ele embora, e quieto ele continua obedecendo.
NUCLEO = "Núcleo do Khaoryn. Toque para abrir a janela, segure para ver as opções."
modo["ouvido"] = "Caorin, volte a ser só o núcleo"; dizer("pedido"); a.achar(NUCLEO, espera=40, rolar=False, exato=True); time.sleep(4); a.foto("15b-so-o-nucleo")
antes = len(pedidos); modo["ouvido"] = "Vênia, Caorin"; dizer("pedido"); a.achar("Pode falar, estou ouvindo", espera=30, rolar=False); a.foto("15c-balao"); modo["ouvido"] = "analise isso pra mim"; time.sleep(2); dizer("outra"); a.achar("Analisei para voce", espera=40, rolar=False); a.foto("15d-respondeu-no-balao")
assert not a.tem("Mensagem na janela") and not any(p["messages"][-1]["content"].lower().startswith("vênia") for p in pedidos[antes:]), "vênia é um chamado, não um assunto"
time.sleep(25); a.tocar(NUCLEO); a.achar("Mensagem na janela", espera=20, rolar=False, exato=True); a.tocar("Minimizar"); time.sleep(3); a.achar(NUCLEO, rolar=False, exato=True); assert not a.tem("Mensagem na janela"); a.foto("15e-minimizado")
avisos = a.adb("shell", "dumpsys", "notification", "--noredact"); assert "conversa-0" in avisos and "Analisei para voce" in avisos, "com a janela fechada, a resposta chega como mensagem de contato"
# A mesma conversa ao abrir de novo, o botão que o dono criou, e a janela levada até a beirada.
a.tocar(NUCLEO); a.achar("Analisei para voce", espera=20, rolar=False); a.tocar("Game Turbo"); a.achar(TRACO, espera=20, rolar=False, exato=True); a.foto("15e2-pelo-botao"); a.tocar(TRACO); a.achar("Mensagem na janela", espera=20, rolar=False, exato=True)
x0, y0, x1, y1 = map(int, re.findall(r"\d+", next(n for n in a.tela() if n.get("content-desc") == "Arraste para mover a janela").get("bounds"))); mx, my = (x0 + x1) // 2, (y0 + y1) // 2
a.adb("shell", "input", "swipe", str(mx), str(my), "1078" if mx > 400 else "1", str(my), "700"); time.sleep(3); a.achar(TRACO, espera=10, rolar=False, exato=True); assert not a.tem("Mensagem na janela"); a.foto("15e3-beirada")
modo["ouvido"] = "Caorin, volte a ser só o núcleo"; dizer("pedido"); a.achar(NUCLEO, espera=40, rolar=False, exato=True); time.sleep(12)
# Um agente na janela dele, chamado pelo Khaoryn, com conversa própria.
modo["ouvido"] = "Caorin, chama o planejador"; dizer("pedido"); a.achar("Minimizar Planejador", espera=40, rolar=False, exato=True); time.sleep(4); a.foto("15e4-agente"); time.sleep(14)
modo["respostas"]["montar minha semana"] = "Semana montada."; antes = len(pedidos); modo["ouvido"] = "Caorin, planejador montar minha semana"; dizer("pedido"); a.achar("Semana montada", espera=40, rolar=False); assert "Planejador" in pedidos[-1]["messages"][0]["content"]; a.foto("15e5-agente-respondeu")
time.sleep(14); modo["ouvido"] = "Caorin, manda o planejador ficar quieto"; antes = len(pedidos); dizer("pedido"); a.achar("vai ficar quieto", espera=40, rolar=False); assert len(pedidos) == antes; time.sleep(12)
a.tocar("Minimizar Planejador"); time.sleep(2); a.foto("15e6-agente-icone"); time.sleep(12)
modo["ouvido"] = "Caorin, fica quieto"; dizer("pedido"); a.achar("Fico parado e quieto", espera=40, rolar=False); time.sleep(15); a.achar(NUCLEO, rolar=False, exato=True); modo["ouvido"] = "Caorin, pode se mexer"; dizer("pedido"); a.achar("Voltei a me mexer", espera=40, rolar=False); time.sleep(15)
modo["ouvido"] = "Caorin, pode ir embora"; dizer("pedido"); time.sleep(14); assert not a.tem(NUCLEO) and not a.tem("Mensagem na janela"), "mandado embora, ele sai da tela"; a.foto("15f-foi-embora")
# Chegou mensagem com ele por perto: conta quem foi e o quê, e o dono resolve falando do jeito dele.
a.adb("shell", "cmd", "notification", "allow_listener", f"{a.APP}/ai.kouran.pessoal.fora.Carteiro"); time.sleep(4); modo["ouvido"] = "deixa pra la essa dela"; modo["respostas"] = {"deixa pra la essa dela": "[[usar: tratar_notificacao | Ana Paula | ignorar]]", "Resultado de tratar_notificacao": "Deixei quieto."}
a.adb("shell", "cmd notification post -S messaging --conversation 'Ana Paula' --message 'Ana Paula:vamos sair hoje' aviso texto"); a.achar("vamos sair hoje", espera=40, rolar=False); a.foto("16-contou"); dizer("outra")
fim = time.time() + 60
while time.time() < fim and not resultado("tratar_notificacao"): time.sleep(2)
assert "Ignorei a mensagem de Ana Paula" in resultado("tratar_notificacao"), resultado("tratar_notificacao"); a.foto("17-ignorou")
print("::notice title=Prova das mãos::Chave com aviso, agente pela conversa, habilidade pelo chat, WhatsApp enviado e lido, próximo vídeo, conversa cheia conversa nova na volta, cores, voz ensinada, chamado pelo nome e já chega.")
