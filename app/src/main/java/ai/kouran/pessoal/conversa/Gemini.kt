package ai.kouran.pessoal.conversa

import org.json.JSONArray
import org.json.JSONObject

/**
 * O formato próprio do Google. As chaves novas do AI Studio, que começam com "AQ.", são recusadas na porta compatível
 * com os outros serviços e só funcionam aqui. As antigas ("AIza") também funcionam.
 */
object Gemini {
    fun eh(endereco: String) = "/v1beta" in endereco
    fun casa(endereco: String) = endereco.removeSuffix("/").removeSuffix("/openai")
    fun caminho(modelo: String) = if ('/' in modelo) modelo else "models/$modelo"

    fun pedido(modelo: String, falas: List<Fala>, limite: Int, ritmo: Ritmo = Ritmo.MEDIO): JSONObject {
        val sistema = falas.filter { it.papel == "system" }.joinToString("\n\n") { it.texto }
        // Os modelos Gemma desta porta não aceitam instruções à parte: elas entram na primeira fala.
        val semSistema = "gemma" in modelo
        val turnos = ArrayList<Pair<String, JSONArray>>()
        for (f in falas) {
            if (f.papel == "system") continue
            val papel = if (f.papel == "user") "user" else "model"
            val partes = partes(f)
            val ultimo = turnos.lastOrNull()
            // O Google exige que os turnos se alternem.
            if (ultimo != null && ultimo.first == papel) (0 until partes.length()).forEach { ultimo.second.put(partes.get(it)) } else turnos += papel to partes
        }
        if (semSistema && sistema.isNotEmpty() && turnos.isNotEmpty()) {
            val novas = JSONArray().put(JSONObject().put("text", sistema + "\n\n---\n"))
            val velhas = turnos[0].second
            (0 until velhas.length()).forEach { novas.put(velhas.get(it)) }
            turnos[0] = turnos[0].first to novas
        }
        val corpo = JSONObject().put("contents", JSONArray().also { l -> turnos.forEach { (p, c) -> l.put(JSONObject().put("role", p).put("parts", c)) } })
        if (sistema.isNotEmpty() && !semSistema) corpo.put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sistema))))
        val ajustes = JSONObject(); if (limite > 0) ajustes.put("maxOutputTokens", limite)
        // A geração 2.5 mede o raciocínio em quantidade; da 3 em diante, em nível.
        if (ritmo != Ritmo.MEDIO) ajustes.put("thinkingConfig", if ("gemini-2.5" in modelo) JSONObject().put("thinkingBudget", if (ritmo == Ritmo.LONGO) 12_000 else if ("pro" in modelo) 128 else 0) else JSONObject().put("thinkingLevel", if (ritmo == Ritmo.LONGO) "high" else "low"))
        if (ajustes.length() > 0) corpo.put("generationConfig", ajustes)
        return corpo
    }

    private fun partes(f: Fala): JSONArray {
        val de = f.partes ?: return JSONArray().put(JSONObject().put("text", f.texto))
        val para = JSONArray()
        for (i in 0 until de.length()) {
            val p = de.getJSONObject(i)
            when (p.optString("type")) {
                "text" -> para.put(JSONObject().put("text", p.getString("text")))
                "image_url" -> p.getJSONObject("image_url").getString("url").let { u -> para.put(JSONObject().put("inlineData", JSONObject().put("mimeType", u.substringAfter("data:").substringBefore(';')).put("data", u.substringAfter("base64,")))) }
                "input_audio" -> p.getJSONObject("input_audio").let { a -> para.put(JSONObject().put("inlineData", JSONObject().put("mimeType", "audio/" + a.getString("format")).put("data", a.getString("data")))) }
            }
        }
        return para
    }

    /** O texto novo de um trecho e se ele é o último. O raciocínio interno do modelo não é resposta. */
    fun trecho(evento: JSONObject): Pair<String, Boolean> {
        evento.optJSONObject("promptFeedback")?.optString("blockReason")?.takeIf { it.isNotEmpty() }?.let { throw Falha(Motivo.RECUSOU, "bloqueado: $it") }
        val c = evento.optJSONArray("candidates")?.optJSONObject(0) ?: return "" to false
        val partes = c.optJSONObject("content")?.optJSONArray("parts")
        val texto = if (partes == null) "" else (0 until partes.length()).mapNotNull { partes.optJSONObject(it) }.filter { !it.optBoolean("thought") }.joinToString("") { it.optString("text") }
        return texto to c.optString("finishReason").isNotEmpty()
    }

    /** Gastou o espaço todo raciocinando: está vivo, só não deu tempo de escrever. */
    fun pensou(evento: JSONObject) = (evento.optJSONObject("usageMetadata")?.optInt("thoughtsTokenCount") ?: 0) > 0 || evento.optJSONArray("candidates")?.optJSONObject(0)?.optString("finishReason") == "MAX_TOKENS"

    fun ofertas(tudo: JSONObject): List<Oferta> {
        val linhas = tudo.optJSONArray("models") ?: throw Falha(Motivo.RECUSOU, "catálogo sem models")
        return (0 until linhas.length()).mapNotNull { linhas.optJSONObject(it) }.filter { m -> m.optJSONArray("supportedGenerationMethods")?.toString()?.contains("generateContent") == true }
            .map { Oferta(it.getString("name"), null, it.optInt("inputTokenLimit")) }
    }
}
