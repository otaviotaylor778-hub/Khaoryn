package ai.kouran.pessoal.local

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest

class VozesTest {
    private val dados = ByteArray(300_000) { (it * 7).toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(dados).joinToString("") { "%02x".format(it) }
    private fun conjunto(digital: String = sha) = Conjunto("x", "repo", "v", listOf(Peca("a.onnx", dados.size.toLong(), digital)))
    private fun corpo(b: ByteArray) = okio.Buffer().write(b)

    @Test fun continuaDeOndeParouEConfere() = runBlocking {
        val lugar = Files.createTempDirectory("voz").toFile(); File(lugar, "a.onnx.parte").writeBytes(dados.copyOf(100_000))
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setResponseCode(206).setBody(corpo(dados.copyOfRange(100_000, dados.size)))); s.start()
            var ate = 0L; VozesDoCelular.pecas(OkHttpClient(), conjunto(), lugar, s.url("/").toString()) { ate = it }
            assertEquals("bytes=100000-", s.takeRequest().getHeader("Range")); assertEquals(dados.size.toLong(), ate); assertArrayEquals(dados, File(lugar, "a.onnx").readBytes()); assertFalse(File(lugar, "a.onnx.parte").exists())
        }
        lugar.deleteRecursively(); Unit
    }

    @Test fun arquivoTrocadoNaoEntra() = runBlocking {
        val lugar = Files.createTempDirectory("voz").toFile()
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setBody(corpo(dados))); s.start()
            try { VozesDoCelular.pecas(OkHttpClient(), conjunto("00"), lugar, s.url("/").toString()) {}; fail() } catch (falha: IOException) { assertTrue(falha is VozesDoCelular.ArquivoTrocado) }
            assertEquals(0, lugar.list()!!.size)
        }
        lugar.deleteRecursively(); Unit
    }

    @Test fun todaVozTemConjunto() { val ids = VozesDoCelular.CONJUNTOS.map { it.id }; assertTrue(VozesDoCelular.VOZES.all { it.conjunto in ids } && VozesDoCelular.OUVIDOS.all { it.conjunto in ids }) }
}
