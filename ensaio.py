import glob, os, re, time, unicodedata, numpy as np, sherpa_onnx as s
from sherpa_onnx import text2token
def voz(d):
    o = glob.glob(d + "/*.onnx")[0]
    return s.OfflineTts(s.OfflineTtsConfig(model=s.OfflineTtsModelConfig(vits=s.OfflineTtsVitsModelConfig(model=o, tokens=d + "/tokens.txt", data_dir=d + "/espeak-ng-data"), num_threads=4)))
vozes = {d.split("-")[2] + d.split("-")[3]: voz(d) for d in sorted(glob.glob("vits-piper-*")) if os.path.isdir(d)}
nomes = ["Kourã", "Kouran", "Courã", "Kourã á i", "Kourã ei ai", "Côuran", "Curã"]
frases = ["{}", "{}, analise isso pra mim", "venha {}", "ei {}, que horas são?"]
nao = ["o coração dele estava acelerado", "já correram quarenta quilômetros", "ele leu o Corão inteiro", "vou comprar um casaco de couro", "a curandeira chegou cedo", "quero um café agora", "corram que vai chover", "a Corina mora ali", "o curso da manhã começa às oito", "qual a cor da camisa", "agora não, depois eu faço", "tá bom, pode deixar comigo", "quanto custa essa cortina", "a gente conversa amanhã", "eu já cheguei em casa", "coloca o arroz no fogo"]
def toca(v, t, vel):
    a = v.generate(t, sid=0, speed=vel); x = np.array(a.samples, dtype=np.float32); n = int(len(x) * 16000 / a.sample_rate)
    return np.interp(np.linspace(0, len(x) - 1, n), np.arange(len(x)), x).astype(np.float32)
rng = np.random.default_rng(1)
def suja(x, db=18): r = np.sqrt((x ** 2).mean()) / 10 ** (db / 20); return (x * .5 + rng.normal(0, r * .5, len(x))).astype(np.float32)
sim = [(n, f, q, suja(toca(v, f.format(n), vel))) for n in nomes for f in frases for q, v in vozes.items() for vel in (1.0, 1.2)]
neg = [(f, "", q, suja(toca(v, f, 1.0))) for f in nao for q, v in vozes.items()]
print("positivos", len(sim), "negativos", len(neg), "segundos neg", sum(len(x[3]) for x in neg) / 16000)
k = "sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01"; e = glob.glob(k + "/encoder*[0-9].onnx")[0]; d = glob.glob(k + "/decoder*[0-9].onnx")[0]; j = glob.glob(k + "/joiner*[0-9].onnx")[0]
def kws(palavras, limiar, reforco):
    toks = text2token(palavras, tokens=k + "/tokens.txt", tokens_type="bpe", bpe_model=k + "/bpe.model")
    open("kw.txt", "w").write("\n".join(" ".join(t) + f" :{reforco} #{limiar} @{p.replace(' ', '_')}" for t, p in zip(toks, palavras)) + "\n")
    m = s.KeywordSpotter(tokens=k + "/tokens.txt", encoder=e, decoder=d, joiner=j, keywords_file="kw.txt", num_threads=1)
    def ouvir(x):
        st = m.create_stream(); st.accept_waveform(16000, np.concatenate([np.zeros(4800, np.float32), x, np.zeros(9600, np.float32)])); r = ""
        while m.is_ready(st):
            m.decode_stream(st); q = m.get_result(st)
            if q: r = r or q; m.reset_stream(st)
        return r
    return ouvir
P = ["KORAN", "KOORAN", "COURAN", "KURAN", "KO RUN", "CO RAN", "COO RAN", "CORAN", "QURAN", "KOH RAH", "COO RUN", "CORUN"]
for lim in (.05, .1, .2):
    for ref in (1.5, 3.0):
        o = kws(P, lim, ref); t = time.time(); a = [(n, f, q, o(x)) for n, f, q, x in sim]; seg = (time.time() - t) / (sum(len(x[3]) for x in sim) / 16000)
        b = [(f, q, r) for f, _, q, x in neg if (r := o(x))]
        print(f"KWS limiar {lim} reforço {ref}: acerta {sum(bool(r) for *_, r in a)}/{len(a)}, falsos {len(b)}/{len(neg)} {b[:6]}, custo {seg:.3f} | " + ", ".join(f"{n}:{sum(bool(r) for m, _, _, r in a if m == n)}/{sum(m == n for m, *_ in a)}" for n in nomes))
for tam in ("tiny", "base"):
    w = "sherpa-onnx-whisper-" + tam; r = s.OfflineRecognizer.from_whisper(encoder=f"{w}/{tam}-encoder.int8.onnx", decoder=f"{w}/{tam}-decoder.int8.onnx", tokens=f"{w}/{tam}-tokens.txt", language="pt", task="transcribe", num_threads=4)
    def ler(x):
        st = r.create_stream(); st.accept_waveform(16000, x); r.decode_stream(st); return st.result.text.strip()
    t = time.time(); print("==", tam)
    for n in nomes:
        for f in frases: print(n, "|", f, "|", " ; ".join(ler(x) for m, g, q, x in sim if m == n and g == f))
    for f, _, q, x in neg[::2]: print("NEG", f, "|", ler(x))
    print("tempo", time.time() - t)
