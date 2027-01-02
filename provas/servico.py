"""Um serviço de IA de mentira, que também sabe falhar como os de verdade."""
import base64, datetime, json, re, struct, threading, time, zlib
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

RESPOSTA = "## Pronto\n\nIsto é uma **resposta** com lista:\n\n- primeiro item\n- segundo item\n\n```python\nprint('oi')\n```\n\nFim da resposta."
pedidos, vozes, desenhos, provas, buscas, modo = [], [], [], [], [], {"falha": None}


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
        if "/v1/prompt/" in self.path: desenhos.append({"prompt": self.path}); return self.manda(200, DESENHO + b"\0" * 2_500, Content_Type="image/png")
        if "/generate/check" in self.path: return self.manda(200, b'{"done": true, "is_possible": true}')
        if "/generate/status" in self.path: return self.manda(200, json.dumps({"generations": [{"img": base64.b64encode(DESENHO).decode(), "censored": False}]}).encode())
        if not self.path.endswith("/models"): return self.manda(404, b"{}")
        self.manda(200, json.dumps({"data": [{"id": "melhor-70b"}, {"id": "reserva-8b"}, {"id": "caro", "pricing": {"prompt": "0.1"}}]}).encode())
    def do_POST(self):
        corpo = self.rfile.read(int(self.headers["Content-Length"]))
        if self.path.endswith("/audio/transcriptions"): vozes.append(len(corpo)); return self.manda(200, json.dumps({"text": modo.get("ouvido", "pergunta falada")}).encode())
        if "/generate/async" in self.path: desenhos.append(json.loads(corpo)); return self.manda(202, b'{"id": "abc"}')
        p = json.loads(corpo)
        if self.path.endswith("/search"):
            buscas.append(p["query"]); texto = "Um bom pedido descreve a cena, a luz e o movimento da câmera em 3 partes.\n\nAceite os cookies do site para continuar a leitura."
            return self.manda(200, json.dumps({"results": [{"title": f"Site {len(buscas)}", "url": f"https://exemplo.com/{len(buscas)}", "content": texto, "raw_content": texto, "score": .9}]}).encode())
        if p["model"] == "groq/compound-mini": return self.manda(429, b"{}")
        prova = self.exame(p)
        if prova is not None: provas.append(p["model"]); return self.fala(prova)
        pedidos.append(p)
        if p["model"] == modo.get("alvo") and modo["falha"] == "saldo": return self.fala("This request needs about $0.9251 available.", X_Pollinations_Notice="INSUFFICIENT_BALANCE")
        if modo["falha"] == "tudo": return self.manda(503, b"{}")
        u = p["messages"][-1]; u["content"] = u["content"][:1].lower() + u["content"][1:] if isinstance(u["content"], str) and not u["content"].startswith("Resultado") else u["content"]
        pronta = next((r for q, r in modo.get("respostas", {}).items() if isinstance(u["content"], str) and (u["content"] == q or q.startswith(("Resultado", "você disse")) and u["content"].startswith(q))), None)
        if pronta is not None: return self.fala(pronta)
        self.fala("[[usar: ver_tela]]" if p["messages"][-1]["content"] == "o que esta na tela" else ("Li a tela." if "Tela do" in p["messages"][-1]["content"] else "Nao li: " + p["messages"][-1]["content"][:300]) if "Resultado de ver_tela" in p["messages"][-1]["content"] else "[[usar: lembrete | " + (datetime.datetime.now(datetime.timezone.utc) + datetime.timedelta(minutes=2)).strftime("%Y-%m-%d %H:%M") + " | beber agua]]" if p["messages"][-1]["content"] == "me lembre de beber agua" else "Pronto, marquei." if "Resultado de lembrete" in p["messages"][-1]["content"] else "[[usar: calcular | 12 * 12]]" if p["messages"][-1]["content"] == "quanto da a conta" else "A conta deu " + p["messages"][-1]["content"].split("= ")[1].split()[0] if "Resultado de calcular" in p["messages"][-1]["content"] else "ok" if "palavra: ok" in p["messages"][-1]["content"] else "Que nome bonito!\n\n[[lembrar: Tem uma gata chamada Lua]]" if "gata" in p["messages"][-1]["content"] else RESPOSTA if modo["falha"] != "lento" else "devagar " * 200)
    def exame(self, p):
        """As provas da varredura não são pedidos do dono. O reserva-8b vai bem nas tarefas e mal no resto."""
        s, q = str(p["messages"][0]["content"]), str(p["messages"][-1]["content"]); bom = p["model"] == "melhor-70b"
        if s.startswith("Você é um assistente pessoal brasileiro. Converse"): return "poxa, hoje tá de boa pra você descansar, viu" if bom else "The model and you with this"
        if s.startswith("Você cuida do celular"): h, c = re.search(r"às (\d+) de (.+)", q).groups(); return "não sei fazer isso" if bom else f"[[usar: lembrete | amanhã {int(h):02d}:00 | {c}]]"
        if s.startswith("Responda em português usando só os dados"): return "Agora tá R$ " + re.findall(r"R\$ (\d+,\d+)", s)[1] + ". O preço em Recife não consta nos dados." if bom else "BANANA"
        if s.startswith("Você edita arquivos"): return "item,preco"
        if s.startswith("Resolva com cuidado"): return "Resposta: 1"
        # As provas novas e as difíceis: ninguém acerta, e isso não muda quem faz o quê.
        if s.startswith(("Você é programador. Siga", "Analise este programa", "Você escreve em português do Brasil. Siga", "Escritor brasileiro", "Você controla o celular do dono. Ferramentas disponíveis", "Cruze as fontes", "Você transforma planilhas", "Raciocine com cuidado")): return "Resposta: 1"
    def fala(self, texto, **cabecalhos):
        self.send_response(200); self.send_header("Content-Type", "text/event-stream"); self.send_header("Connection", "close")
        for k, v in cabecalhos.items(): self.send_header(k.replace("_", "-"), v)
        self.end_headers()
        try:
            passo = max(12, len(texto) // 100)
            for i in range(0, len(texto), passo):
                self.wfile.write(("data: " + json.dumps({"choices": [{"delta": {"content": texto[i:i + passo]}}]}) + "\n\n").encode()); self.wfile.flush(); time.sleep(.08)
            self.wfile.write(b"data: [DONE]\n\n")
        except OSError: pass
        self.close_connection = True


servidor = ThreadingHTTPServer(("0.0.0.0", 8099), Servico); threading.Thread(target=servidor.serve_forever, daemon=True).start()
