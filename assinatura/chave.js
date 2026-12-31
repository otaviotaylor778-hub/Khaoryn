/*
 * Cria a chave de assinatura do app: um texto único com a chave privada (PKCS#8) e o certificado (X.509).
 * Roda no navegador do dono e, na CI, com chaves descartáveis. A chave verdadeira nunca passa pelo repositório.
 */
const KouranChave = (() => {
  const junta = partes => { const s = new Uint8Array(partes.reduce((n, p) => n + p.length, 0)); let i = 0; for (const p of partes) { s.set(p, i); i += p.length } return s }
  const der = (tipo, ...dentro) => {
    const corpo = junta(dentro.map(d => d instanceof Uint8Array ? d : Uint8Array.from(d))), n = corpo.length
    const tam = n < 128 ? [n] : n < 256 ? [0x81, n] : [0x82, n >> 8, n & 255]
    return junta([Uint8Array.from([tipo, ...tam]), corpo])
  }
  const RSA_SHA256 = der(0x30, der(6, [0x2a, 0x86, 0x48, 0x86, 0xf7, 0x0d, 1, 1, 0x0b]), [5, 0])
  const texto = b => { let s = ''; for (const x of b) s += String.fromCharCode(x); return btoa(s) }
  const bytes = t => Uint8Array.from(atob(t), c => c.charCodeAt(0))
  const digital = async cert => [...new Uint8Array(await crypto.subtle.digest('SHA-256', cert))].map(x => x.toString(16).padStart(2, '0')).join('')

  async function criar() {
    const par = await crypto.subtle.generateKey({name: 'RSASSA-PKCS1-v1_5', modulusLength: 3072, publicExponent: Uint8Array.from([1, 0, 1]), hash: 'SHA-256'}, true, ['sign', 'verify'])
    const privada = new Uint8Array(await crypto.subtle.exportKey('pkcs8', par.privateKey)), publica = new Uint8Array(await crypto.subtle.exportKey('spki', par.publicKey))
    const nome = der(0x30, der(0x31, der(0x30, der(6, [0x55, 4, 3]), der(0x0c, new TextEncoder().encode('KouranAI')))))
    const serie = crypto.getRandomValues(new Uint8Array(16)); serie[0] = serie[0] & 0x7f | 0x40
    const data = t => der(0x18, new TextEncoder().encode(t))
    const miolo = der(0x30, der(0xa0, der(2, [2])), der(2, serie), RSA_SHA256, nome,
      der(0x30, der(0x17, new TextEncoder().encode('260101000000Z')), data('20760101000000Z')), nome, publica)
    const assinado = new Uint8Array(await crypto.subtle.sign('RSASSA-PKCS1-v1_5', par.privateKey, miolo))
    const cert = der(0x30, miolo, RSA_SHA256, der(3, [0], assinado))
    return {segredo: ['kouran1', texto(privada), texto(cert)].join('.'), digital: await digital(cert)}
  }

  /** Confere uma cópia guardada. Devolve a impressão digital ou null. */
  async function conferir(segredo) {
    try {
      const [marca, privada, cert, sobra] = segredo.replace(/\s+/g, '').split('.')
      if (marca !== 'kouran1' || sobra !== undefined) return null
      await crypto.subtle.importKey('pkcs8', bytes(privada), {name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-256'}, false, ['sign'])
      return await digital(bytes(cert))
    } catch { return null }
  }
  return {criar, conferir}
})()
if (typeof module !== 'undefined') module.exports = KouranChave
