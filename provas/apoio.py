"""Mãos e olhos das provas: toca, digita e lê a tela do Android emulado."""
import base64, re, subprocess, time
import xml.etree.ElementTree as ET

APP = FOTOS = ""
SEM_REDE = False
JANELAS = []  # com ["--windows"], lê também o que flutua por cima dos apps


def adb(*a, ok=True):
    r = subprocess.run(["adb", *a], capture_output=True, text=True, timeout=180)
    if ok and r.returncode: raise SystemExit(f"adb {a[:3]}: {r.stdout}{r.stderr}")
    return r.stdout + r.stderr


VISTOS = set()


def travou():
    """O Android disse que um app não responde: mostra onde a linha principal estava, para separar lentidão do emulador de defeito."""
    adb("root", ok=False); time.sleep(2); adb("wait-for-device")
    for n in adb("shell", "ls", "/data/anr", ok=False).split():
        if n in VISTOS: continue
        VISTOS.add(n); t = adb("shell", "cat", "/data/anr/" + n, ok=False)
        if "kouran" not in t[:3000]: print("outro parado:", n, re.findall(r"Cmd line:.*", t)[:1], t[:160].replace("\n", " ")); i = t.find('"main" prio'); print(t[i:i + 1500]); continue
        i = t.find('"main" prio'); print("TRAVOU", n, re.findall(r"Subject:.*|CPU usage from.*|Load:.*", t)[:3], "\n" + t[i:i + 2600])
    print("linha principal:", adb("shell", "dumpsys", "activity", "processes", APP, ok=False).count("notResponding=true"))
    if not SEM_REDE: adb("reverse", "tcp:8099", "tcp:8099", ok=False)


def tela():
    for _ in range(8):
        adb("shell", "uiautomator", "dump", *JANELAS, "/sdcard/t.xml", ok=False)
        bruto = subprocess.run(["adb", "exec-out", "cat", "/sdcard/t.xml"], capture_output=True).stdout.decode("utf-8", "replace")
        if bruto.startswith("<?xml"):
            nos = list(ET.fromstring(bruto).iter("node"))
            espera = next((n for n in nos if n.get("text") in ("Wait", "Aguardar")), None)  # o emulador, sem placa gráfica, às vezes reclama
            if espera is None: return nos
            travou()
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", espera.get("bounds")))
            adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
        time.sleep(2)
    foto("falha-tela")
    print(adb("shell", "uiautomator", "dump", "/sdcard/t.xml", ok=False)[-500:])
    print("\n".join(l for l in adb("logcat", "-d", "-t", "4000", ok=False).splitlines() if re.search(r"AndroidRuntime|ANR|kouran|Kouran|DEBUG", l))[-7000:])
    raise SystemExit("A tela não pôde ser lida.")


def achar(texto, rolar=True, exato=False, espera=0):
    prazo = time.time() + espera
    volta = 0
    while volta < 8 or time.time() < prazo:
        volta += 1
        for no in tela():
            if texto in (no.get("text"), no.get("content-desc")) if exato else texto in (no.get("text") or ""): return no
        if rolar and not espera: adb("shell", "input", "swipe", "500", "1500", "500", "900", "300")
        time.sleep(1)
    foto("falha-achar")
    raise SystemExit("Não apareceu na tela: " + texto + "\n" + "\n".join(n.get("text") for n in tela() if n.get("text")))


def tocar(texto):
    onde = achar(texto, exato=True).get("bounds")
    for _ in range(4):  # a tela pode estar deslizando: só toca quando o lugar parou de mudar
        de_novo = achar(texto, exato=True).get("bounds")
        if de_novo == onde: break
        onde = de_novo
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", onde))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    time.sleep(1.5)


def tem(texto): return any(texto in (n.get("text"), n.get("content-desc")) for n in tela())


def abrir_ate(botao, aparece):
    """Toca no botão até a próxima tela aparecer. No Android emulado um toque às vezes se perde ou demora."""
    for _ in range(4):
        if tem(botao): tocar(botao)
        for _ in range(4):
            if tem(aparece): return
            time.sleep(1.5)
    foto("falha-toque")
    raise SystemExit(f"{botao} não abriu {aparece}")


TECLADO = False


def usar_teclado_de_prova():
    nome = APP + "/ai.kouran.pessoal.TecladoDeProva"
    for _ in range(12):  # logo depois de instalar, o Android ainda não conhece o teclado
        adb("shell", "ime", "enable", nome, ok=False); adb("shell", "ime", "set", nome, ok=False); time.sleep(1)
        if nome in adb("shell", "settings", "get", "secure", "default_input_method"): return
    raise SystemExit("o teclado de prova não entrou")


def sem_teclado_da_tela():
    adb("shell", "settings", "put", "global", "hide_error_dialogs", "1")  # o aviso de outro app parado cobria a tela; as quedas do nosso são lidas no registro
    """Troca o teclado do Google pelo teclado de prova, que escreve no app pelo mesmo caminho e não engole letras."""
    global TECLADO
    # Logo depois de ligar, o Android emulado ainda trabalha sozinho e tudo trava. Espera a carga cair.
    for _ in range(18):
        if float(adb("shell", "cat", "/proc/loadavg").split()[0]) < 4: break
        time.sleep(10)
    # A rede do Android emulado cai e volta sozinha. O serviço de mentira chega pelo cabo do adb, que não cai.
    adb("reverse", "tcp:8099", "tcp:8099"); adb("shell", "settings", "put", "secure", "autofill_service", "null"); usar_teclado_de_prova(); TECLADO = True


def digitar(texto):
    for _ in range(8):
        if "result=7" in adb("shell", "am", "broadcast", "-a", "kouran.digitar", "--ez", "limpar", "true", "--es", "texto", base64.b64encode(texto.encode()).decode()): time.sleep(1); return
        time.sleep(1.5)
    print(adb("shell", "am", "broadcast", "-a", "kouran.digitar", "--es", "texto", "YQ==", ok=False)[-300:])
    print("\n".join(l.strip() for l in adb("shell", "dumpsys", "input_method", ok=False).splitlines() if re.search(r"mCurMethodId|mSelectedMethodId|mServedView|mNextServed|mInputShown|InputConnection|inputType=|mCurFocusedWindow|mBoundToMethod|mCurClient|fallback", l))[:3500])
    print("\n".join(l for l in adb("logcat", "-d", "-t", "3000", ok=False).splitlines() if re.search(r"Teclado|kouran.digitar|InputMethodManagerService|ImeTracker|FATAL|AndroidRuntime", l))[-3500:])
    foto("falha-teclado"); raise SystemExit("o teclado de prova não escreveu: " + texto)


def esconder_teclado():
    if "mInputShown=true" in adb("shell", "dumpsys", "input_method"): adb("shell", "input", "keyevent", "4"); time.sleep(1.5)


def escrever(texto, campo=None):
    """O emulador às vezes engole letras. Digita aos poucos, confere, mostra o que chegou e repete. Nas últimas vezes, sem o teclado da tela."""
    if TECLADO:
        for _ in range(4):
            digitar(texto)
            for _ in range(3):
                if any(n.get("text") == texto and n.get("class", "").endswith("EditText") for n in tela()): return
                time.sleep(1.5)
            tocar(campo or "Sua anotação")
        foto("falha-texto"); raise SystemExit("o texto não chegou ao campo: " + texto)
    for vez in range(5):
        if vez == 2:
            for teclado in adb("shell", "ime", "list", "-s").split(): adb("shell", "ime", "disable", teclado, ok=False)
            time.sleep(2)
        for i, palavra in enumerate(texto.split(" ")): adb("shell", "input", "text", ("%s" if i else "") + palavra); time.sleep(.8)
        for _ in range(3):
            campos = [n.get("text") for n in tela() if n.get("class", "").endswith("EditText")]
            if texto.lower() in [c.lower() for c in campos]: return
            time.sleep(1.5)
        print(f"digitei {texto!r}, chegou {campos!r}")
        if vez == 0: foto("digitando")
        if True: tocar(campo or "Sua anotação")
        adb("shell", "input", "keyevent", "123"); adb("shell", "input", "keyevent", *["67"] * (len(texto) + 5)); time.sleep(1)
    raise SystemExit("Não consegui digitar: " + texto)


def foto(nome):
    if nome.startswith("falha"):  # por que o app saiu da tela
        print(adb("logcat", "-d", "-b", "crash", ok=False)[-3500:]); print("\n".join(l for l in adb("logcat", "-d", "-b", "events", ok=False).splitlines() if re.search(r"am_(proc_died|kill|crash|anr|low_memory)|wm_finish|wm_destroy|wm_create", l) and "kouran" in l)[-2500:])
        for caixa in adb("shell", "dumpsys", "dropbox", "--print", "data_app_anr", ok=False).split("========================================")[-2:]:  # onde a linha principal estava presa
            i = caixa.find('"main" prio'); print("PRESO: " + caixa[:600] + (caixa[i:i + 4500] if i > 0 else "sem pilha"))
            for fio in ("RenderThread", "nucleo", "hwuiTask0", "hwuiTask1"):
                j = caixa.find(f'"{fio}"'); print(f"FIO {fio}: " + (caixa[j:j + 2600] if j > 0 else "não há"))
    with open(f"{FOTOS}/{nome}.png", "wb") as f: f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


def abrir():
    adb("shell", "am", "force-stop", APP); adb("shell", "am", "start", "-W", "-f", "0x10008000", "-n", APP + "/ai.kouran.pessoal.TelaPrincipal")  # do zero, sem menu lembrado
    if TECLADO: usar_teclado_de_prova()  # parar o app à força devolve o teclado do Google
    for _ in range(20):
        time.sleep(2)
        if APP in adb("shell", "dumpsys", "window", "displays", ok=False) and any(n.get("package") == APP and (n.get("text") or n.get("content-desc")) for n in tela()):
            if tem("Fechar menu"): tocar("Fechar menu")
            return


def tempo_passa(): adb("shell", "input", "keyevent", "111"); time.sleep(.5)


def tocar_chave(nome):
    """Toca no botão de ligar, e não no texto de mesmo nome ao lado dele."""
    def lugar(n): return list(map(int, re.findall(r"\d+", n.get("bounds"))))
    nos = tela(); alvo = lugar(next(n for n in nos if nome in (n.get("text"), n.get("content-desc")))); meio = (alvo[1] + alvo[3]) / 2
    chaves = [lugar(n) for n in nos if n.get("checkable") == "true"]
    if not chaves: foto("falha-chave"); raise SystemExit("não há botão de ligar perto de " + nome)
    x1, y1, x2, y2 = min(chaves, key=lambda b: abs((b[1] + b[3]) / 2 - meio)); adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2)); time.sleep(1.5)


def senha(campo, texto):
    """Digita em um campo de senha e confere quantas letras entraram."""
    for vez in range(3):
        tocar(campo); time.sleep(2); digitar(texto)
        cheio = [len(n.get("text") or "") for n in tela() if n.get("password") == "true"]
        if len(texto) in cheio and (campo != "Repita a senha" or cheio.count(len(texto)) == 2): return
    print("\n".join(l for l in adb("logcat", "-d", "-t", "3000", ok=False).splitlines() if re.search(r"utofill|InputDispatcher|dropp|Dropp|InputMethodManager|FATAL", l))[-5000:])
    foto("falha-senha"); raise SystemExit(f"a senha não entrou em {campo}: {cheio}")
