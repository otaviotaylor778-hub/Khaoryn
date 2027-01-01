#version 300 es
precision highp float;
//QUALIDADE
out vec4 saida;
uniform vec2 tela; uniform float t, giro, energia, desfaz, foco, zoom, detalhe, ouve, som, alerta, matiz, painel, pulso, rosto, cara, brilhos;
uniform vec4 olhoE, olhoD, boca; uniform vec2 olhar, lugar, inclina; uniform vec4 ondas[3];
uniform vec4 osso[26]; uniform vec2 raio[26]; uniform vec2 braco; uniform vec3 tom;
const float R = .455;
float acaso(vec2 p){ p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float ruido(vec2 p){ vec2 i = floor(p), f = fract(p); f = f*f*(3.-2.*f);
  return mix(mix(acaso(i), acaso(i+vec2(1,0)), f.x), mix(acaso(i+vec2(0,1)), acaso(i+vec2(1,1)), f.x), f.y); }
float nuvem(vec2 p){ return ruido(p)*.55 + ruido(p*2.1+7.)*.3 + ruido(p*4.3+3.)*.15; }
mat2 vira(float a){ float c = cos(a), s = sin(a); return mat2(c, -s, s, c); }
/* Olhos e boca: uma lente curva. Fina vira traço sorridente, grossa vira olho aberto. */
float lente(vec2 q, float larg, float alt, float curva){
  float x = q.x / larg, k = max(1. - x*x, 0.), y = q.y - curva * (k - .5);
  return abs(x) < 1. ? abs(y) - alt * sqrt(k) : length(vec2(abs(q.x) - larg, y)); }
float une(float a, float b, float k){ float h = max(k - abs(a-b), 0.) / k; return min(a, b) - h*h*k*.25; }
float membro(vec2 p, int de){ float d = 9.;
  for (int i = 0; i < 13; i++){ vec4 s = osso[de+i]; vec2 r = raio[de+i], v = s.zw - s.xy, w = p - s.xy;
    float h = clamp(dot(w, v) / max(dot(v, v), 1e-5), 0., 1.); float e = length(w - v*h) - mix(r.x, r.y, h);
    d = i < 3 ? une(d, e, .075) : une(d, e, .012); } return d; }
/* Fita de vidro que se torce em volta do círculo: preenchimento fraco, bordas acesas e veios por dentro. */
vec3 fita(float r, float a, vec2 u, float base, float amp, float fase, float g, vec3 c1, vec3 c2, vec3 luz){
  float solta = amp*(1. + energia*.35 + desfaz*2.6);
  float e1 = base + solta*sin(a + fase + g) + solta*.42*sin(2.*a - fase*1.7 + g*.7 + sin(t*.31+fase));
  float e2 = base + solta*sin(a + fase + 2.3 + g*.82) + solta*.42*sin(2.*a + fase - g*.6);
  float lo = min(e1, e2), hi = max(e1, e2), v = (r - lo) / max(hi - lo, .012);
  float dentro = smoothstep(-.02, .02, r - lo + .016) * (1. - smoothstep(-.004, .008, r - hi));
  float n = ruido(u*4.2 + vec2(v*1.6 + fase, g*.5)), veio = pow(1. - abs(n*2. - 1.), 7.);
  float clarao = .22 + .78*pow(.5 + .5*sin(a + fase*2.3 + t*.35), 2.);
  vec3 cor = mix(c1, c2, clamp(v, 0., 1.)) * dentro * (.07 + .30*pow(abs(clamp(v, 0., 1.)*2. - 1.), 3.) + 62e-2*veio*clarao);
  float quebra = mix(1., smoothstep(.3, .7, ruido(u*2.6 + fase*3. + t*.4)), desfaz);
  float b1 = .0024/(abs(r - e1) + .0022), b2 = .0019/(abs(r - e2) + .0022);
  return (cor + mix(c2, luz, clarao) * (b1*(.18 + 1.1*clarao) + b2*(.14 + .9*clarao)) * .86) * quebra; }
/* Órbita em fita: duas elipses que se afastam em uma ponta, com frente e verso. */
vec3 orbita(vec2 p, float ang, float A, float B, float abre, float lado, float g, vec3 c1, vec3 c2, vec3 luz, float r){
  vec2 q = p * vira(ang); vec2 q2 = q - vec2(abre*.55, 0.);
  vec2 x1 = vec2(A, B), x2 = vec2(A - abre*.5, B*(1. - abre*1.5));
  float e = length(q/x1), f = length(q2/x2);
  float d1 = abs(e - 1.) * e / max(length(q/(x1*x1)), 1e-3), d2 = abs(f - 1.) * f / max(length(q2/(x2*x2)), 1e-3);
  float th = atan(q.y/B, q.x/A), corre = pow(.5 + .5*cos(th - g), 4.), ponta = smoothstep(.2, 1., q.x/A);
  float miolo = smoothstep(1.01, .985, e) * smoothstep(.985, 1.01, f);
  float veio = pow(1. - abs(ruido(vec2(th*2.6 + 9., e*7. - g*.4))*2. - 1.), 5.);
  float frente = smoothstep(-.02, .05, q.y*lado/B); float fora = smoothstep(.47, .55, r);
  float ver = mix(fora*.75 + .10*(1. - fora), mix(1., .55, smoothstep(.36, .2, r)), frente) * (1. - desfaz*.85);
  float traco = .0030/(d1 + .0024)*(.38 + 1.25*corre) + .0017/(d2 + .0024)*(.22 + corre*.8 + ponta*.35);
  return (mix(c1, luz, .35 + .5*corre)*traco*1.15 + mix(c1, c2, ponta)*miolo*(.14 + .42*ponta + 1.1*veio*(.3 + ponta))) * ver; }
float estrela(vec2 p, float tam){ p = abs(p)/tam; return .035/(p.x*p.y*26. + dot(p,p)*.8 + .03) * smoothstep(1., .1, max(p.x, p.y)); }
float seg(vec2 p, vec2 a, vec2 b){ vec2 v = b - a, w = p - a; return length(w - v*clamp(dot(w,v)/dot(v,v), 0., 1.)); }
void main(){
  vec2 tudo = (gl_FragCoord.xy - .5*tela) / (.5*min(tela.x, tela.y)) * zoom, p = tudo - lugar;
  vec3 roxo = vec3(.40,.13,1.), violeta = vec3(.72,.22,1.), rosa = vec3(1.,.28,.88), lavanda = vec3(.93,.80,1.), azul = vec3(.22,.24,1.), rubro = vec3(1.,.14,.38);
  roxo = mix(mix(roxo, azul, matiz*.7), rubro*.75, alerta*.7); violeta = mix(mix(violeta, vec3(.4,.5,1.), matiz*.8), rubro, alerta*.75);
  rosa = mix(mix(rosa, vec3(.5,.7,1.), matiz*.8), vec3(1.,.25,.35), alerta*.8); azul = mix(azul, vec3(.75,.1,.6), alerta*.7);
  float empurra = 0.;
  for (int i = 0; i < 3; i++){ vec4 o = ondas[i]; float d = length(p - o.xy), f = o.z*1.3; empurra += o.w * exp(-pow((d - f)*13., 2.)); }
  /* O corpo inclina como uma esfera leve, em vez de ser um círculo parado. */
  vec2 pc = p; pc.x *= 1. + inclina.x*.05; pc.y *= 1. + inclina.y*.05;
  float r = length(pc) / (1. + pulso*.05) - empurra*.03; vec2 u = pc / max(length(pc), 1e-4); float a = atan(pc.y, pc.x);
  vec3 cor = vec3(0.);
  cor += roxo * .042 / (.075 + abs(r - R)) * (.55 + energia*.6) * smoothstep(1.0, .5, r);
  cor += mix(roxo, violeta, .6) * .16 * exp(-pow((r - R)/.16, 2.)) * (.8 + energia*.6);
  /* Plasma: mais rosa em cima e por dentro, azul nas beiradas. */
  vec2 dobra = vec2(ruido(u*2.1 + vec2(giro*.3, r*4.)), ruido(u*2.1 + vec2(5. - giro*.22, r*4. + 3.))) - .5;
  float n = nuvem(u*2.6 + dobra*1.8 + vec2(giro*.18, r*6. - t*.25)), risco = pow(1. - abs(n*2. - 1.), 6.);
  float corpo = exp(-pow((r - R + .02)/(.074 + desfaz*.13), 2.));
  vec3 quente = mix(mix(azul, violeta, smoothstep(-.25, .15, dot(u, vec2(.35,.55)) + (n - .5))), rosa, .75*smoothstep(.50, .85, ruido(u*1.7 + vec2(3. + giro*.15, 1.))));
  cor += quente * corpo * (.045 + 1.0*risco*(.65 + energia*.8) + .30*pow(n, 3.));
  cor += fita(r, a, u, R + .010, .050, .0, giro*.9, azul, violeta, lavanda);
  cor += fita(r, a, u, R - .022, .062, 1.9, -giro*.7, violeta, mix(violeta, rosa, .55), vec3(1.,.84,1.));
  cor += fita(r, a, u, R + .016, .040, 3.7, giro*1.2, azul, roxo, lavanda);
#if QUALIDADE > 0
  cor += fita(r, a, u, R - .050, .044, 5.2, -giro*1.05, mix(violeta, rosa, .5), violeta, vec3(1.,.78,.96))*.7;
#endif
  float dentro = 1. - smoothstep(R - .165, R - .045, r + .02*sin(a*2. + t*.4));
  vec3 fundo = vec3(.018,.006,.045) + roxo*.05*pow(n, 3.);
  cor = mix(cor, fundo + cor*.14, dentro*.95);
  float g2 = giro*1.5;
  cor += orbita(p, -.56 + sin(t*.21)*.09 + inclina.x*.12, .84*(1. - foco*.08 + energia*.03), .27 + .03*sin(t*.27), .115, 1., g2, azul, violeta, lavanda, r);
  cor += orbita(p, .10 + sin(t*.17 + 2.)*.10 - inclina.y*.12, .76*(1. - foco*.05 + energia*.03), .19 + .025*sin(t*.23 + 1.), .09, -1., -g2*.8 + 2., violeta, rosa, vec3(1.,.86,1.), r);
#if QUALIDADE > 1
  cor += orbita(p, .98 + sin(t*.13 + 4.)*.12, .69, .33, .07, 1., g2*.6 + 4., azul, roxo, lavanda, r) * .34;
#endif
  /* Anel tecnológico: arcos finos, blocos cheios, marcas, nós e ligações. */
  if (detalhe > .02){ float rr = length(tudo), h = atan(tudo.y, tudo.x) - giro*.05, px = 1.4*zoom/min(tela.x, tela.y);
    float w = mod(h - .6, 6.28318);
    float arco = (smoothstep(px, 0., abs(rr - .905) - .0022))*(smoothstep(.05,.12,w)*smoothstep(1.55,1.4,w) + smoothstep(2.35,2.5,w)*smoothstep(3.35,3.2,w) + smoothstep(3.9,4.,w)*smoothstep(5.7,5.5,w));
    float bloco = smoothstep(px, 0., abs(rr - .905) - .021) * (step(1.62,w)*step(w,1.99) + step(2.06,w)*step(w,2.11) + step(1.27,w)*step(w,1.32) + step(4.62,w)*step(w,4.92) + step(5.02,w)*step(w,5.07) + step(3.52,w)*step(w,3.57));
    float marca = smoothstep(.80, .92, cos(h*110.)) * smoothstep(px, 0., abs(rr - .815) - .011) * (smoothstep(1.2,1.5,w)*smoothstep(2.9,2.6,w) + smoothstep(4.1,4.4,w)*smoothstep(5.6,5.3,w));
    float fino = smoothstep(px, 0., abs(rr - .765) - .0012) * smoothstep(1.6,2.,w)*smoothstep(3.2,2.9,w);
    vec3 grad = mix(violeta, lavanda, .5 + .5*sin(w*9. + 1.));
    cor += (violeta*arco*.75 + grad*bloco*(.75 + .25*sin(t*1.3)) + lavanda*marca*.45 + roxo*fino*.7) * detalhe * (1. + painel*.6);
    for (int i = 0; i < 5; i++){ float f = float(i), k = 1.1 + f*1.33 + giro*.05; vec2 c = vec2(cos(k), sin(k))*(mod(f, 2.) < 1. ? .905 : .80);
      cor += (mod(f, 2.) < 1. ? mix(rosa, lavanda, .5) : lavanda) * estrela(tudo - c, .085 + .03*sin(t*1.7 + f*2.)) * detalhe * .55; }
    float lig = min(min(seg(tudo, vec2(.62,.70), vec2(.70,.79)), seg(tudo, vec2(.70,.79), vec2(.86,.80))), min(seg(tudo, vec2(-.60,-.72), vec2(-.70,-.80)), seg(tudo, vec2(-.70,-.80), vec2(-.88,-.80))));
    cor += (violeta*smoothstep(px, 0., lig - .0013)*.7 + lavanda*smoothstep(px*1.5, 0., min(length(tudo - vec2(.70,.79)), length(tudo - vec2(-.70,-.80))) - .010)) * detalhe * .8; }
  if (ouve > .01){ float lado = smoothstep(.80, .97, abs(u.x)); for (int i = 0; i < 4; i++){ float f = float(i), rr = .62 + f*.062 + .02*som;
      cor += mix(violeta, lavanda, .4) * lado * ouve * (.25 + som*1.5) * (1. - f*.18) * smoothstep(.010, .003, abs(length(p) - rr)) * (.65 + .35*sin(t*6. - f*1.5)); } }
  if (rosto > .01){ vec2 c = p/(1. + pulso*.05) - olhar*.045 - inclina*vec2(-.02,.02); c /= cara; c *= vira(inclina.x*.10); c += (vec2(ruido(p*13. + t), ruido(p*13. - t + 9.)) - .5) * .005;
    vec2 e = c - vec2(-.150, .035), d = c - vec2(.150, .035); e.y -= e.x*olhoE.w; d.y += d.x*olhoD.w;
    float oe = lente(e, olhoE.x, olhoE.y, olhoE.z), od = lente(d, olhoD.x, olhoD.y, olhoD.z), o = min(oe, od);
    vec3 luz = mix(vec3(1.,.95,1.), vec3(1.,.78,.84), alerta);
    float miolo = smoothstep(.006, -.003, o - .003), aura = .011 / (max(o, 0.) + .014);
    float baixo = clamp(.5 - (c.x < 0. ? e.y/max(olhoE.y, .02) : d.y/max(olhoD.y, .02))*.5, 0., 1.) * smoothstep(.03, .06, max(olhoE.y, olhoD.y));
    luz = mix(luz, violeta*1.1, baixo*.5);
    cor = mix(cor, cor*.35, smoothstep(.05, .0, o)*rosto);
    cor += (luz*miolo*2.6 + mix(violeta, rosa, .35)*aura*aura*1.35) * rosto;
    vec2 b = c - vec2(boca.w, -.125 - boca.y*.55); float bo = lente(b, boca.x, boca.y, -boca.z);
    float abre = smoothstep(.010, .026, boca.y), borda = smoothstep(.008, .001, abs(bo) - .0034), cheia = smoothstep(.006, -.003, bo - .003);
    cor += (luz*mix(cheia, borda, abre)*2. + mix(violeta, rosa, .5)*.55*cheia*abre + violeta*pow(.008/(max(bo, 0.) + .012), 2.)*.6) * rosto; }
  for (int k = 0; k < 2; k++){ float forca = k == 0 ? braco.x : braco.y; if (forca < .02 || p.x*(k == 0 ? 1. : -1.) < .28) continue;
    float d = membro(p, k*13), v = ruido(p*7. + vec2(-t*1.1, t*.5)); float nasce = smoothstep(R - .02, R + .09, length(p));
    float casca = exp(-abs(d)*110.), nevoa = exp(-max(d, 0.)*22.), carne = smoothstep(.003, -.008, d), fundo2 = smoothstep(0., -.055, d);
    float fibra = pow(1. - abs(v*2. - 1.), 6.);
    cor = mix(cor, cor*.22, carne*forca*nasce*.9);
    cor += (lavanda*casca*(.95 + .4*v) + violeta*nevoa*.30 + mix(violeta, rosa, v*.7)*carne*(.62 - .42*fundo2 + .55*fibra)) * forca * nasce; }
  if (brilhos > .01) for (int i = 0; i < 4; i++){ float f = float(i), k = .55 + f*.62 + step(1.5, f)*.75; vec2 c = vec2(cos(k), sin(k))*(.70 + .06*mod(f, 2.));
      cor += lavanda * estrela(p - c, .13*(.6 + .4*sin(t*4. + f*1.9))) * brilhos; }
  cor += lavanda * empurra * .16 * exp(-abs(r - R)*7.);
  cor = cor*tom.x + cross(vec3(.57735), cor)*tom.y + vec3(.57735)*dot(vec3(.57735), cor)*(1. - tom.x); cor = mix(vec3(dot(cor, vec3(.3333))), cor, tom.z);
  cor = max(cor - .028, 0.); cor = 1. - exp(-cor * 1.32); cor = mix(vec3(dot(cor, vec3(.3,.4,.3))), cor, 1.12);
  float alfa = clamp(max(max(cor.r, cor.g), cor.b)*1.15 + dentro*.9, 0., 1.);
  vec2 beira = smoothstep(1., .84, abs(gl_FragCoord.xy/tela - .5)*2.); float some = beira.x*beira.y;
  some *= mix(smoothstep(1., .74, length(gl_FragCoord.xy/tela - .5)*2.), 1., detalhe); // pequeno, some em roda, sem parecer um quadrado
  saida = vec4(max(cor, 0.), alfa) * some;
}
