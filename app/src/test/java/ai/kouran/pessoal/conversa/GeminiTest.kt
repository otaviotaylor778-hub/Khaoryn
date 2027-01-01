package ai.kouran.pessoal.conversa

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GeminiTest {
    private fun sse(vararg eventos: String) = MockResponse().setHeader("Content-Type", "text/event-stream").setBody(eventos.joinToString("") { "data: $it\n\n" })

    @Test fun chaveNovaUsaAPortaDoGoogle() = runBlocking {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setBody("""{"models":[{"name":"models/gemini-9-flash","inputTokenLimit":1000,"supportedGenerationMethods":["generateContent"]},{"name":"models/embedding-1","supportedGenerationMethods":["embedContent"]}]}"""))
            s.enqueue(sse("""{"candidates":[{"content":{"parts":[{"text":"pensando","thought":true}]}}]}""", """{"candidates":[{"content":{"parts":[{"text":"Olá"}]}}]}""", """{"candidates":[{"content":{"parts":[{"text":"!"}]},"finishReason":"STOP"}]}"""))
            s.start()
            val casa = s.url("/v1beta/openai").toString(); val c = Cliente()
            assertEquals(listOf("models/gemini-9-flash"), c.catalogo(casa, "AQ.x").map { it.id })
            val partes = JSONArray().put(JSONObject().put("type", "text").put("text", "veja")).put(JSONObject().put("type", "image_url").put("image_url", JSONObject().put("url", "data:image/jpeg;base64,QUJD")))
            assertEquals("Olá!", c.conversar(casa, "AQ.x", "models/gemini-9-flash", listOf(Fala("system", "regras"), Fala("user", "oi"), Fala("assistant", "oi"), Fala("user", "a"), Fala("user", "", partes))))
            val lista = s.takeRequest(); assertEquals("AQ.x", lista.getHeader("x-goog-api-key")); assertNull(lista.getHeader("Authorization")); assertTrue(lista.path!!.startsWith("/v1beta/models?"))
            val p = s.takeRequest(); assertEquals("/v1beta/models/gemini-9-flash:streamGenerateContent?alt=sse", p.path)
            val corpo = JSONObject(p.body.readUtf8())
            assertEquals("regras", corpo.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text"))
            assertEquals(listOf("user", "model", "user"), (0 until corpo.getJSONArray("contents").length()).map { corpo.getJSONArray("contents").getJSONObject(it).getString("role") })
            assertEquals("QUJD", corpo.getJSONArray("contents").getJSONObject(2).getJSONArray("parts").getJSONObject(2).getJSONObject("inlineData").getString("data"))
        }
    }

    @Test fun gemmaRecebeAsInstrucoesNaPrimeiraFala() {
        val p = Gemini.pedido("models/gemma-4-31b-it", listOf(Fala("system", "regras"), Fala("user", "oi")), 0)
        assertFalse(p.has("systemInstruction")); assertTrue(p.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text").startsWith("regras"))
    }

    @Test fun recusaDaChaveEBloqueioViramFalha() = runBlocking {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"code":401,"status":"UNAUTHENTICATED","details":[{"reason":"ACCESS_TOKEN_TYPE_UNSUPPORTED"}]}}""")); s.enqueue(sse("""{"promptFeedback":{"blockReason":"SAFETY"}}""")); s.start()
            val casa = s.url("/v1beta/openai").toString()
            try { Cliente().catalogo(casa, "AQ.x"); fail() } catch (f: Falha) { assertEquals(Motivo.CHAVE, f.motivo) }
            try { Cliente().conversar(casa, "AQ.x", "models/g", listOf(Fala("user", "oi"))); fail() } catch (f: Falha) { assertEquals(Motivo.RECUSOU, f.motivo) }
        }
    }

    @Test fun limpaOQueVemJuntoAoCopiar() {
        for (t in listOf(" AQ.abc-d \n", "\"AQ.abc-d\"", "GEMINI_API_KEY=AQ.abc-d", "Bearer AQ.abc-d", "AQ.ab\nc-d")) assertEquals(t, "AQ.abc-d", Servico.limpar(t))
        assertEquals("gemini", Servico.pela("AQ.Ab8RN6" + "x".repeat(40))?.id); assertEquals("huggingface", Servico.pela("hf_" + "x".repeat(30))?.id); assertEquals("deepseek", Servico.pela("sk-" + "a".repeat(32))?.id)
        assertEquals("https://api.exemplo.com/v1", Servico.informado("api.exemplo.com/v1/", true)?.endereco); assertNull(Servico.informado("http://a.com", true)); assertNull(Servico.informado("nada", true))
    }
}
