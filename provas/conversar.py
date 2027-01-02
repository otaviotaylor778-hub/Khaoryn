"""Conversa de ponta a ponta em um Android emulado, com um serviço de mentira nesta máquina."""
import importlib.util, os, sys, time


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


a.adb("install", sys.argv[1]); a.sem_teclado_da_tela(); a.abrir(); time.sleep(4); a.foto("a-inicio")
a.abrir_ate("Adicionar uma chave grátis para conversar", "Adicionar e testar")

for _ in range(3):
    a.senha("Chave de API", "prova-abc"); a.tocar("Adicionar e testar"); time.sleep(6)
    if pedidos: break
a.achar("2 modelos grátis funcionam", espera=20); a.tocar("Entendi"); a.foto("b-modelos")
assert "caro" not in [p["model"] for p in pedidos], "o modelo pago não pode ser chamado"
a.tocar("Voltar"); time.sleep(2)

perguntar("oi kouran"); a.achar("Fim da resposta", espera=25); time.sleep(2); a.foto("c-resposta")
modo["alvo"] = pedidos[-1]["model"]; modo["falha"] = "saldo"; antes = len(pedidos)
perguntar("de novo"); time.sleep(9)
usados = [p["model"] for p in pedidos[antes:]]
assert len(usados) == 2 and usados[0] == modo["alvo"] != usados[1], f"deveria trocar sozinho: {usados}"
assert not any("0.9251" in (n.get("text") or "") for n in a.tela()), "aviso de saldo apareceu como resposta"
assert [m["role"] for m in pedidos[-1]["messages"]] == ["system", "user", "assistant", "user"], "o contexto deve ir junto"

modo["falha"] = None; a.adb("shell", "input", "keyevent", "111"); a.adb("shell", "pm", "grant", a.APP, "android.permission.RECORD_AUDIO")
# Modelo e ritmo sem sair da conversa: o alto mostra quem responde, e a escolha vale na próxima mensagem.
# O modelo que disse estar sem saldo saiu da lista: fica o outro.
OUTRO = next(m for m in ("melhor-70b", "reserva-8b") if m != modo["alvo"])
def no_alto(): return next(n.get("text") for n in a.tela() if (n.get("text") or "").startswith(("Automático ·", OUTRO)))
a.tocar(no_alto()); a.achar("Modelo e ritmo", espera=10, rolar=False); a.foto("d-modelo-e-ritmo"); a.tocar("Ritmo Longo"); a.achar("1 de graça", rolar=False); assert not a.tem("caro"); a.tocar(OUTRO); time.sleep(2)
perguntar("me conte sobre o mar"); time.sleep(9); assert pedidos[-1]["model"] == OUTRO and "Ritmo longo" in pedidos[-1]["messages"][0]["content"], (pedidos[-1]["model"], pedidos[-1]["messages"][0]["content"][-600:])
a.adb("shell", "input", "keyevent", "111"); a.tocar(OUTRO); a.achar("Modelo e ritmo", espera=10, rolar=False); a.tocar("Ritmo Médio"); a.tocar("O melhor para cada pedido, medido por provas"); time.sleep(2); a.foto("e-automatico")
a.tocar("Perguntar por voz"); a.foto("g-ouvindo"); a.achar("pergunta falada", espera=20)
assert vozes and vozes[0] > 30_000, f"a gravação deveria chegar ao serviço: {vozes}"
time.sleep(6); a.foto("h-respondendo-em-voz"); time.sleep(6)

a.adb("shell", "input", "keyevent", "111"); antes = len(vozes)
a.abrir_ate("Ligar para o Khaoryn", "Encerrar"); time.sleep(1); a.foto("i-chamada-ouvindo")
for _ in range(20):
    if len(vozes) > antes and "ligação" in pedidos[-1]["messages"][0]["content"] and pedidos[-1]["messages"][-1]["content"] == "pergunta falada": break
    time.sleep(1)
else: raise SystemExit("a ligação não mandou a voz")
assert "ligação" in pedidos[-1]["messages"][0]["content"], "em ligação a resposta deve ser falada"
time.sleep(5); a.foto("j-chamada-falando"); a.tocar("Encerrar"); time.sleep(3)

perguntar("minha gata e a Lua"); a.achar("Memória atualizada", espera=15); a.foto("k-memoria"); assert not any("[[" in (n.get("text") or "") for n in a.tela())
perguntar("lembre que moro na Bahia"); time.sleep(8)
assert all(t in pedidos[-1]["messages"][0]["content"] for t in ("gata chamada Lua", "moro na Bahia")), "a memória deve ir junto"

perguntar("quanto da a conta"); a.achar("A conta deu 144", espera=20); assert not any("[[" in (n.get("text") or "") for n in a.tela())
a.adb("shell", "pm", "grant", a.APP, "android.permission.POST_NOTIFICATIONS"); perguntar("me lembre de beber agua"); a.achar("Pronto, marquei", espera=20)
assert "Lembrete marcado" in pedidos[-1]["messages"][-1]["content"], pedidos[-1]["messages"][-1]["content"]
for _ in range(20):
    if "beber agua" in a.adb("shell", "dumpsys", "notification", "--noredact"): break
    time.sleep(10)
else: raise SystemExit("o lembrete não avisou")
perguntar("ultimas noticias"); a.achar("Li 2 páginas", espera=20); a.foto("l-internet")
assert "Manchete de prova" in pedidos[-1]["messages"][0]["content"], "o resultado da internet deve ir junto"
perguntar("crie uma imagem de um planeta"); time.sleep(4); a.achar("Aqui est", espera=25); time.sleep(2); a.foto("m-imagem"); assert desenhos and "prompt" in desenhos[0]

modo["falha"] = "tudo"; perguntar("falha geral"); a.achar("Tentar de novo", espera=20); time.sleep(8); a.foto("d-falha")
a.tempo_passa()
modo["falha"] = None; a.abrir_ate("Abrir menu", "Nova conversa"); a.tocar("Nova conversa"); time.sleep(2); perguntar("segundo assunto"); a.achar("Fim da resposta", espera=25)
a.abrir(); a.abrir_ate("Abrir menu", "Nova conversa"); a.foto("e-menu"); a.tocar("oi kouran"); time.sleep(2)
a.achar("oi kouran"); a.abrir_ate("Abrir menu", "Modelos de IA"); a.abrir_ate("Opções de oi kouran", "Renomear"); a.abrir_ate("Apagar", "Cancelar"); a.foto("f-confirmar"); a.tocar("Apagar"); time.sleep(1)
assert not a.tem("oi kouran") and a.tem("segundo assunto"), "só a conversa apagada some"

# Sem internet de verdade: um modelo dentro do Android emulado, no modo avião.
if len(sys.argv) > 3 or os.path.exists("qwen.litertlm"):
    casa = f"/sdcard/Android/data/{a.APP}/files/modelos"
    a.adb("shell", "am", "force-stop", a.APP); a.adb("shell", "mkdir", "-p", casa); a.adb("push", "qwen.litertlm", casa + "/qwen3-0.6b.litertlm"); a.adb("shell", "chmod", "-R", "777", casa, ok=False)
    modo["falha"] = None; a.SEM_REDE = True; a.adb("reverse", "--remove-all"); a.adb("shell", "cmd", "connectivity", "airplane-mode", "enable"); time.sleep(3); antes = len(pedidos)
    a.abrir(); perguntar("oi, tudo bem?")
    a.achar("no celular", espera=400); time.sleep(1); a.foto("n-sem-internet")
    assert len(pedidos) == antes, "no modo avião nada deveria sair"
    print("\n".join(n.get("text") for n in a.tela() if n.get("text")))
    a.adb("shell", "cmd", "connectivity", "airplane-mode", "disable")
print("::notice title=Prova da conversa::Chave, teste dos modelos, resposta, troca após aviso de saldo, falha geral, histórico, exclusão com a janela do app.")
