import glob, os, numpy as np, sherpa_onnx as s, soundfile as sf
def voz(d): return s.OfflineTts(s.OfflineTtsConfig(model=s.OfflineTtsModelConfig(vits=s.OfflineTtsVitsModelConfig(model=glob.glob(d + "/*.onnx")[0], tokens=d + "/tokens.txt", data_dir=d + "/espeak-ng-data"), num_threads=2)))
vozes = {d.split("-")[3]: voz(d) for d in sorted(glob.glob("vits-piper-*")) if os.path.isdir(d)}
sim = ["Kourã á i", "Kourã", "Kourã á i, analise isso pra mim", "Kourã, que horas são?", "venha Kourã á i", "venha Kourã", "ei Kourã á i", "Kourã, abre o iutúbi", "já chega", "já chega Kourã"]
nao = open("nao.txt").read().strip().splitlines()
os.makedirs("sons")
rng = np.random.default_rng(1)
for q, v in vozes.items():
    for g, fs in (("sim", sim), ("nao", nao)):
        for i, f in enumerate(fs):
            for vel in ((.85, .95, 1.0, 1.1, 1.2) if g == "sim" else (1.0,)):
                a = v.generate(f, sid=0, speed=vel); x = np.array(a.samples, np.float32); n = int(len(x) * 16000 / a.sample_rate)
                x = np.interp(np.linspace(0, len(x) - 1, n), np.arange(len(x)), x); sf.write(f"sons/{q}_{g}_{i:02d}_{int(vel * 100)}.flac", (x * .6).astype(np.float32), 16000)
