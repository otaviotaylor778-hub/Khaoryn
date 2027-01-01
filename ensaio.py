import glob, os, numpy as np, sherpa_onnx as s, soundfile as sf
def voz(d): return s.OfflineTts(s.OfflineTtsConfig(model=s.OfflineTtsModelConfig(vits=s.OfflineTtsVitsModelConfig(model=glob.glob(d + "/*.onnx")[0], tokens=d + "/tokens.txt", data_dir=d + "/espeak-ng-data"), num_threads=2)))
vozes = {d.split("-")[3]: voz(d) for d in sorted(glob.glob("vits-piper-*")) if os.path.isdir(d)}
sim = ["Caórin", "Caórin, analise isso pra mim", "venha Caórin", "ei Caórin, que horas são?", "Caórin, abre o iutúbi", "já chega", "Caorín", "Hoje de manhã eu fui à padaria comprar pão e café. Depois caminhei até a praça, conversei com um amigo e voltei para casa antes do almoço."]
nao = open("nao.txt").read().strip().splitlines()
os.makedirs("sons")
rng = np.random.default_rng(1)
for q, v in vozes.items():
    for g, fs in (("sim", sim), ("nao", nao)):
        for i, f in enumerate(fs):
            for vel in ((.8, .9, .95, 1.0, 1.05, 1.1, 1.25) if g == "sim" else (1.0,)):
                a = v.generate(f, sid=0, speed=vel); x = np.array(a.samples, np.float32); n = int(len(x) * 16000 / a.sample_rate)
                x = np.interp(np.linspace(0, len(x) - 1, n), np.arange(len(x)), x); sf.write(f"sons/{q}_{g}_{i:02d}_{int(vel * 100)}.flac", (x * .6).astype(np.float32), 16000)
