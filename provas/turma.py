"""Vários agentes na mesma conversa, corpo próprio de cada um, imagem como corpo, arrastar e esconder o aviso."""
import importlib.util, os, re, sys, time


def trazer(nome):
    p = importlib.util.spec_from_file_location(nome, os.path.join(os.path.dirname(os.path.abspath(__file__)), nome + ".py")); m = importlib.util.module_from_spec(p); p.loader.exec_module(m)
    return m


a = trazer("apoio"); a.APP, a.FOTOS = "ai.kouran.pessoal.prova", sys.argv[2]
s = trazer("servico"); pedidos, modo = s.pedidos, s.modo


def perguntar(texto):
    a.tocar("Mensagem"); time.sleep(1); a.escrever(texto, "Mensagem"); antes = len(pedidos)
    for _ in range(3):
        if not a.tem("Enviar"): return antes  # saiu entre uma olhada e outra
        a.tocar("Enviar")
        for _ in range(15):
            if len(pedidos) > antes: return antes
            time.sleep(1)
        if not a.tem("Enviar"): return antes
    return antes
def sistema(p): return p["messages"][0]["content"]
def esperar(quantos, antes, seg=60):
    fim = time.time() + seg
    while len(pedidos) < antes + quantos and time.time() < fim: time.sleep(1)
    time.sleep(6); return pedidos[antes:]


with open("/tmp/corpo.png", "wb") as f: f.write(s.DESENHO)
a.adb("install", sys.argv[1]); a.sem_teclado_da_tela(); a.adb("push", "/tmp/corpo.png", "/sdcard/Pictures/corpo.png"); a.adb("shell", "am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE", "-d", "file:///sdcard/Pictures/corpo.png", ok=False)
a.adb("shell", "content", "call", "--uri", "content://media", "--method", "scan_volume", "--arg", "external_primary", ok=False)
a.abrir(); time.sleep(3); a.abrir_ate("Adicionar uma chave grátis para conversar", "Adicionar e testar")
for _ in range(3):
    a.senha("Chave de API", "prova-abc"); a.tocar("Adicionar e testar"); time.sleep(6)
    if pedidos: break
a.achar("2 modelos grátis funcionam", espera=20); a.tocar("Entendi")
# A varredura começa sozinha com a chave nova e descobre que o melhor em tarefas não é o melhor em conversa.
a.achar("Tarefas no celular", espera=60); a.adb("shell", "input", "swipe", "500", "1500", "500", "900", "300"); time.sleep(1); a.achar("2 de 2 modelos com prova em dia", espera=180); a.foto("0-quem-faz-o-que"); assert set(s.provas) == {"melhor-70b", "reserva-8b"}, s.provas
a.tocar("Voltar"); time.sleep(1); modo["respostas"] = {"me lembre de regar a horta": "Certo."}
antes = perguntar("me lembre de regar a horta"); p = esperar(1, antes); assert p[0]["model"] == "reserva-8b", "tarefa deveria ir para o melhor em tarefas: " + p[0]["model"]
antes = perguntar("tudo certo por ai"); p = esperar(1, antes); assert p[0]["model"] == "melhor-70b", "conversa deveria ir para o melhor em conversa: " + p[0]["model"]
a.tocar("Nova conversa"); time.sleep(2)

# Dois chamados de uma vez: cada um responde na sua vez, e o segundo sabe o que o primeiro disse.
modo["respostas"] = {"chame o planejador e o professor": "Oi, cheguei para ajudar."}
antes = perguntar("chame o planejador e o professor"); p = esperar(2, antes)
assert len(p) == 2, f"deveriam ser duas respostas, foram {len(p)}"
assert "agente “Planejador”" in sistema(p[0]) and "agente “Professor”" in sistema(p[1]), "cada um com o seu papel"
assert any("Planejador disse" in str(m["content"]) for m in p[1]["messages"]), "o segundo precisa ver a fala do primeiro"
a.achar("Planejador e Professor"); a.foto("1-dois-agentes")
# Pelo nome, só um fala. "Vocês" faz todos falarem, com o Khaoryn no fim.
antes = perguntar("professor explica fracao"); p = esperar(1, antes); assert len(p) == 1 and "agente “Professor”" in sistema(p[0]), [sistema(x)[:80] for x in p]
antes = perguntar("o que voces acham disso"); p = esperar(3, antes, 120); a.achar("Planejador e Professor"); assert len(p) == 3 and "agente “" not in sistema(p[2]), len(p); a.foto("2-todos-falam")
antes = perguntar("pode sair professor"); esperar(1, antes); assert any((n.get("text") or "").startswith("Planejador · Automático") for n in a.tela()); a.foto("3-saiu-um")
# Com o nome escrito errado também sai, e quem responde é o Khaoryn.
antes = perguntar("sai daqui planejdor"); p = esperar(1, antes); assert "Você é o Khaoryn" in sistema(p[0]) and "Planejador acabou de sair" in sistema(p[0]), sistema(p[0])[-600:]; assert not any((n.get("text") or "").startswith("Planejador · Automático") for n in a.tela()); a.foto("3a-saiu-com-erro")

# Pesquisa: várias buscas, leitura do conteúdo e relatório na conversa, sem lista de links.
a.tocar("Nova conversa"); time.sleep(2); antes = perguntar("pesquise sobre pedidos para video"); p = esperar(2, antes, 90); assert len(s.buscas) >= 3, s.buscas
assert "escreva agora o relatório completo" in sistema(p[-1]) and "a luz e o movimento" in sistema(p[-1]) and "cookies" not in sistema(p[-1]), sistema(p[-1])[-900:]; a.achar("páginas"); a.foto("3c-relatorio")
# O modelo que esquece o "usar" continua sendo entendido, e o pedido dele nunca aparece como resposta.
modo["respostas"] = {"como faz pao caseiro": "[[pesquisar | pao caseiro]]"}; n = len(s.buscas); antes = perguntar("como faz pao caseiro"); p = esperar(2, antes, 60); assert len(s.buscas) > n and not any("[[" in (x.get("text") or "") for x in a.tela())
# "Gere esse gato" continua o desenho que já estava na conversa.
modo["respostas"] = {}; a.tocar("Nova conversa"); time.sleep(2); n = len(s.desenhos); antes = perguntar("gere uma imagem de um gato laranja de armadura"); esperar(1, antes); antes = perguntar("gere esse gato de novo"); p = esperar(1, antes); time.sleep(6)
assert len(s.desenhos) >= n + 2 and "gato laranja de armadura" in str(p[0]["messages"]), (len(s.desenhos), str(p[0])[:600]); a.foto("3d-gato")

# Sem dizer o nome: a inteligência escolhe o agente, e ele já responde.
a.tocar("Nova conversa"); time.sleep(2); modo["respostas"] = {"preciso de alguem que entenda de texto": "[[usar: chamar_agente | escritr]]"}
antes = perguntar("preciso de alguem que entenda de texto"); time.sleep(.5); modo["respostas"] = {}; p = esperar(2, antes); assert len(p) >= 2 and "agente “" not in sistema(p[0]) and "agente “Escritor”" in sistema(p[1]), [sistema(x)[-200:] for x in p]; a.foto("3b-pelo-sentido")

# Pegar o núcleo e soltar em outro lugar não pode travar nem abrir nada.
a.adb("shell", "input", "swipe", "230", "2050", "800", "900", "1500"); time.sleep(1); a.foto("4-arrastado"); assert a.adb("shell", "pidof", a.APP).strip(), "o app fechou"

# Personalizar um agente: corpo, acessório, imagem e personalidade própria.
a.abrir_ate("Abrir menu", "Agentes e habilidades"); a.abrir_ate("Agentes e habilidades", "Criar agente"); time.sleep(2); a.foto("5-agentes")
a.abrir_ate("Personalizar", "A partir de uma imagem"); time.sleep(2); a.foto("6-personalizar")
a.tocar("Me surpreenda"); time.sleep(3); a.foto("7-surpresa")
a.achar("Coração"); a.adb("shell", "input", "swipe", "40", "1700", "40", "1300", "500"); time.sleep(2); a.tocar("Coração"); time.sleep(2); a.foto("8-coracao")
for _ in range(8):
    if a.tem("Escolher imagem"): break
    a.adb("shell", "input", "swipe", "500", "1000", "500", "1700", "300"); time.sleep(1)
a.tocar("Escolher imagem"); time.sleep(6); a.foto("9-galeria")
foto = next((n for n in a.tela() if re.search(r"Photo taken|Foto tirada|Media item|corpo", (n.get("content-desc") or "") + (n.get("text") or ""))), None)
assert foto is not None, [n.get("content-desc") for n in a.tela() if n.get("content-desc")]
x1, y1, x2, y2 = map(int, re.findall(r"\d+", foto.get("bounds"))); a.adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2)); time.sleep(3)
for botao in ("Done", "Add", "Concluir", "Adicionar"):
    if a.tem(botao): a.tocar(botao); break
a.achar("Ele ficou com o corpo", espera=30); a.foto("10-da-imagem")
DICA = "Ex.: rabugento, mas de bom coração. Fala pouco e sempre com ironia."; 
for _ in range(30):  # a tela é comprida; o dedo passa pela beirada para não mexer nas réguas
    if a.tem(DICA): break
    a.adb("shell", "input", "swipe", "20", "1900", "20", "1100", "400"); time.sleep(1)
a.adb("shell", "input", "swipe", "20", "1900", "20", "1500", "400"); time.sleep(1); a.tocar(DICA); a.escrever("fala so em rima", "Personalidade de Pesquisador"); time.sleep(2); a.foto("11-personalidade")
a.tocar("Voltar"); time.sleep(2); a.tocar("Voltar"); time.sleep(2)
a.abrir_ate("Abrir menu", "Nova conversa"); a.tocar("Nova conversa"); time.sleep(2); a.abrir(); modo["respostas"] = {"chame o pesquisador": "Cheguei."}; antes = perguntar("chame o pesquisador"); p = esperar(1, antes); assert "fala so em rima" in sistema(p[0]), "a personalidade do agente deve ir junto"; a.foto("12-imagem-no-chat")

# O aviso de atividade pode sumir, e o núcleo continua.
a.adb("shell", "pm", "grant", a.APP, "android.permission.POST_NOTIFICATIONS", ok=False); a.adb("shell", "appops", "set", a.APP, "SYSTEM_ALERT_WINDOW", "allow")
a.abrir_ate("Abrir menu", "Configurações"); a.abrir_ate("Configurações", "Guardar nome"); a.achar("Fora do app"); a.abrir_ate("Fora do app", "Núcleo flutuante"); a.tocar_chave("Núcleo flutuante"); time.sleep(4)
for _ in range(5): a.adb("shell", "input", "swipe", "40", "1500", "40", "900", "300")  # a tela cresceu: chega perto antes de procurar
a.achar("Esconder de vez"); a.foto("13-esconder"); a.tocar("Esconder de vez"); time.sleep(4); a.foto("14-ajuste-do-android")
chave = next((n for n in a.tela() if n.get("checkable") == "true"), None); assert chave is not None, "o ajuste do Android deveria ter uma chave"
x1, y1, x2, y2 = map(int, re.findall(r"\d+", chave.get("bounds"))); a.adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2)); time.sleep(3); a.adb("shell", "input", "keyevent", "4"); time.sleep(3)
a.achar("Escondido. O núcleo", espera=20); a.adb("shell", "input", "keyevent", "3"); time.sleep(5); a.foto("15-sem-aviso")
assert "NucleoFlutuante" in a.adb("shell", "dumpsys", "activity", "services", a.APP), "o núcleo deveria continuar sem o aviso"
a.adb("shell", "cmd", "statusbar", "expand-notifications"); time.sleep(3); a.foto("16-barra"); assert not a.tem("Khaoryn por perto"), "o aviso deveria ter sumido"
print("::notice title=Prova da turma::Dois agentes juntos, fala pelo nome, todos falando, corpo novo, imagem como corpo, personalidade do agente e aviso escondido com o núcleo vivo.")
