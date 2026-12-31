"""Conversa de ponta a ponta em um Android emulado, com um serviço de mentira nesta máquina."""
import base64, datetime, json, os, struct, sys, zlib, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

sys.argv = [sys.argv[0], *sys.argv[1:3]]
import importlib.util
base = importlib.util.spec_from_file_location("apoio", __file__.replace("conversar", "apoio")); a = importlib.util.module_from_spec(base); base.loader.exec_module(a)
a.APP, a.FOTOS = "ai.kouran.pessoal.prova", sys.argv[2]
RESPOSTA = "## Pronto\n\nIsto é uma **resposta** com lista:\n\n- primeiro item\n- segundo item\n\n```python\nprint('oi')\n```\n\nFim da resposta."
pedidos, vozes, desenhos, modo = [], [], [], {"falha": None}


def png(lado=256):
    linhas = b"".join(b"\0" + b"".join(bytes((x, 40, y)) for x in range(lado)) for y in range(lado))
    def parte(n, d): return struct.pack(">I", len(d)) + n + d + struct.pack(">I", zlib.crc32(n + d))
    return b"\x89PNG\r\n\x1a\n" + parte(b"IHDR", struct.pack(">IIBBBBB", lado, lado, 8, 2, 0, 0, 0)) + parte(b"IDAT", zlib.compress(linhas)) + parte(b"IEND", b"")


DESENHO = png()


class Servico(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    def log_message(self, *_): pass
    def manda(self, codigo, corpo, **cabecalhos):
        self.send_response(codigo)
        for k, v in {"Content-Type": "application/json", "Content-Length": str(len(corpo)), **{k.replace("_", "-"): v for k, v in cabecalhos.items()}}.items(): self.send_header(k, v)
        self.end_headers(); self.wfile.write(corpo)
    def do_GET(self):
        if "/rss/" in self.path: return self.manda(200, "<rss><item><title>Manchete de prova</title><link>https://exemplo.com/n</link><pubDate>hoje</pubDate></item></rss>".encode(), Content_Type="application/xml")
        if "/generate/check" in self.path: return self.manda(200, b'{"done": true, "is_possible": true}')
        if "/generate/status" in self.path: return self.manda(200, json.dumps({"generations": [{"img": base64.b64encode(DESENHO).decode(), "censored": False}]}).encode())
        if not self.path.endswith("/models"): return self.manda(404, b"{}")
        self.manda(200, json.dumps({"data": [{"id": "melhor-70b"}, {"id": "reserva-8b"}, {"id": "caro", "pricing": {"prompt": "0.1"}}]}).encode())
    def do_POST(self):
        corpo = self.rfile.read(int(self.headers["Content-Length"]))
        if self.path.endswith("/audio/transcriptions"): vozes.append(len(corpo)); return self.manda(200, '{"text": "pergunta falada"}'.encode())
        if "/generate/async" in self.path: desenhos.append(json.loads(corpo)); return self.manda(202, b'{"id": "abc"}')
        p = json.loads(corpo)
        if p["model"] == "groq/compound-mini": return self.manda(429, b"{}")
        pedidos.append(p)
        if p["model"] == "melhor-70b" and modo["falha"] == "saldo": return self.fala("This request needs about $0.9251 available.", X_Pollinations_Notice="INSUFFICIENT_BALANCE")
        if modo["falha"] == "tudo": return self.manda(503, b"{}")
        self.fala("[[usar: lembrete | " + (datetime.datetime.now(datetime.timezone.utc) + datetime.timedelta(minutes=2)).strftime("%Y-%m-%d %H:%M") + " | beber agua]]" if p["messages"][-1]["content"] == "me lembre de beber agua" else "Pronto, marquei." if "Resultado de lembrete" in p["messages"][-1]["content"] else "[[usar: calcular | 12 * 12]]" if p["messages"][-1]["content"] == "quanto da a conta" else "A conta deu " + p["messages"][-1]["content"].split("= ")[1].split()[0] if "Resultado de calcular" in p["messages"][-1]["content"] else "ok" if "palavra: ok" in p["messages"][-1]["content"] else "Que nome bonito!\n\n[[lembrar: Tem uma gata chamada Lua]]" if "gata" in p["messages"][-1]["content"] else RESPOSTA if modo["falha"] != "lento" else "devagar " * 200)
    def fala(self, texto, **cabecalhos):
        self.send_response(200); self.send_header("Content-Type", "text/event-stream"); self.send_header("Connection", "close")
        for k, v in cabecalhos.items(): self.send_header(k.replace("_", "-"), v)
        self.end_headers()
        try:
            for i in range(0, len(texto), 12):
                self.wfile.write(("data: " + json.dumps({"choices": [{"delta": {"content": texto[i:i + 12]}}]}) + "\n\n").encode()); self.wfile.flush(); time.sleep(.08)
            self.wfile.write(b"data: [DONE]\n\n")
        except OSError: pass
        self.close_connection = True


servidor = ThreadingHTTPServer(("0.0.0.0", 8099), Servico); threading.Thread(target=servidor.serve_forever, daemon=True).start()


def perguntar(texto): a.tocar("Mensagem"); time.sleep(1); a.escrever(texto, "Mensagem"); a.tocar("Enviar")


a.adb("install", sys.argv[1]); a.abrir(); time.sleep(4); a.foto("a-inicio")
a.abrir_ate("Adicionar uma chave grátis para conversar", "Adicionar e testar")

for _ in range(3):
    a.tocar("Chave de API"); time.sleep(2); a.adb("shell", "input", "text", "prova-abc"); time.sleep(2); a.tocar("Adicionar e testar"); time.sleep(6)
    if pedidos: break
a.achar("2 modelos grátis funcionam", espera=20); a.foto("b-modelos")
assert "caro" not in [p["model"] for p in pedidos], "o modelo pago não pode ser chamado"
a.tocar("Voltar"); time.sleep(2)

perguntar("oi kouran"); a.achar("Fim da resposta", espera=25); time.sleep(2); a.foto("c-resposta")
modo["falha"] = "saldo"; antes = len(pedidos)
perguntar("de novo"); time.sleep(9)
usados = [p["model"] for p in pedidos[antes:]]
assert usados == ["melhor-70b", "reserva-8b"], f"deveria trocar sozinho: {usados}"
assert not any("0.9251" in (n.get("text") or "") for n in a.tela()), "aviso de saldo apareceu como resposta"
assert [m["role"] for m in pedidos[-1]["messages"]] == ["system", "user", "assistant", "user"], "o contexto deve ir junto"

modo["falha"] = None; a.adb("shell", "input", "keyevent", "111"); a.adb("shell", "pm", "grant", a.APP, "android.permission.RECORD_AUDIO")
a.tocar("Perguntar por voz"); a.foto("g-ouvindo"); a.achar("pergunta falada", espera=20)
assert vozes and vozes[0] > 30_000, f"a gravação deveria chegar ao serviço: {vozes}"
time.sleep(6); a.foto("h-respondendo-em-voz"); time.sleep(6)

a.adb("shell", "input", "keyevent", "111"); antes = len(vozes)
a.abrir_ate("Ligar para o KouranAI", "Encerrar"); time.sleep(1); a.foto("i-chamada-ouvindo")
for _ in range(20):
    if len(vozes) > antes and "ligação" in pedidos[-1]["messages"][0]["content"] and pedidos[-1]["messages"][-1]["content"] == "pergunta falada": break
    time.sleep(1)
else: raise SystemExit("a ligação não mandou a voz")
assert "ligação" in pedidos[-1]["messages"][0]["content"], "em ligação a resposta deve ser falada"
time.sleep(5); a.foto("j-chamada-falando"); a.tocar("Encerrar"); time.sleep(3)

perguntar("minha gata e a Lua"); a.achar("Guardar na mem", espera=15); a.foto("k-sugestao"); assert not any("[[" in (n.get("text") or "") for n in a.tela())
a.tocar("Guardar"); time.sleep(1); perguntar("lembre que moro na Bahia"); time.sleep(8)
assert all(t in pedidos[-1]["messages"][0]["content"] for t in ("gata chamada Lua", "moro na Bahia")), "a memória deve ir junto"

perguntar("quanto da a conta"); a.achar("A conta deu 144", espera=20); assert not any("[[" in (n.get("text") or "") for n in a.tela())
a.adb("shell", "pm", "grant", a.APP, "android.permission.POST_NOTIFICATIONS"); perguntar("me lembre de beber agua"); a.achar("Pronto, marquei", espera=20)
assert "Lembrete marcado" in pedidos[-1]["messages"][-1]["content"], pedidos[-1]["messages"][-1]["content"]
for _ in range(20):
    if "beber agua" in a.adb("shell", "dumpsys", "notification", "--noredact"): break
    time.sleep(10)
else: raise SystemExit("o lembrete não avisou")
perguntar("ultimas noticias"); a.achar("Fontes", espera=20); a.foto("l-internet")
assert "Manchete de prova" in pedidos[-1]["messages"][0]["content"], "o resultado da internet deve ir junto"
perguntar("crie uma imagem de um planeta"); time.sleep(4); a.achar("Aqui est", espera=25); time.sleep(2); a.foto("m-imagem"); assert desenhos and desenhos[0]["nsfw"] is False

modo["falha"] = "tudo"; perguntar("falha geral"); a.achar("Tentar de novo", espera=20); a.foto("d-falha")
a.tempo_passa()
a.abrir(); a.abrir_ate("Abrir menu", "Nova conversa"); a.foto("e-menu"); a.tocar("oi kouran"); time.sleep(2)
a.achar("oi kouran"); a.abrir_ate("Abrir menu", "Modelos de IA"); a.abrir_ate("Opções de oi kouran", "Renomear"); a.abrir_ate("Apagar", "Cancelar"); a.foto("f-confirmar"); a.tocar("Apagar"); time.sleep(1)
a.achar("Suas conversas aparecem aqui.")

# Sem internet de verdade: um modelo dentro do Android emulado, no modo avião.
if len(sys.argv) > 3 or os.path.exists("qwen.litertlm"):
    casa = f"/sdcard/Android/data/{a.APP}/files/modelos"
    a.adb("shell", "am", "force-stop", a.APP); a.adb("shell", "mkdir", "-p", casa); a.adb("push", "qwen.litertlm", casa + "/qwen3-0.6b.litertlm"); a.adb("shell", "chmod", "-R", "777", casa, ok=False)
    modo["falha"] = None; a.adb("shell", "cmd", "connectivity", "airplane-mode", "enable"); time.sleep(3); antes = len(pedidos)
    a.abrir(); perguntar("oi, tudo bem?")
    a.achar("no celular", espera=150); time.sleep(1); a.foto("n-sem-internet")
    assert len(pedidos) == antes, "no modo avião nada deveria sair"
    print("\n".join(n.get("text") for n in a.tela() if n.get("text")))
    a.adb("shell", "cmd", "connectivity", "airplane-mode", "disable")
print("::notice title=Prova da conversa::Chave, teste dos modelos, resposta, troca após aviso de saldo, falha geral, histórico, exclusão com a janela do app.")
