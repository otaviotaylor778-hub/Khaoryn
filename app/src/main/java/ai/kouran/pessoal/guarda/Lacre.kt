package ai.kouran.pessoal.guarda

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class NaoAbriuACopia(mensagem: String) : IOException(mensagem)

/** Cifra um arquivo de qualquer tamanho com uma senha, em pedaços. Trocar, cortar ou mudar a ordem de um pedaço é percebido. */
object Lacre {
    private val MARCA = "KOURAN-COPIA-1\n".toByteArray()
    private const val PEDACO = 1 shl 20
    private const val VOLTAS = 310_000

    private fun chave(senha: CharArray, sal: ByteArray, voltas: Int) = SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(senha, sal, voltas, 256)).encoded, "AES")
    private fun cifra(modo: Int, chave: SecretKeySpec, base: ByteArray, i: Int, fim: Boolean) = Cipher.getInstance("AES/GCM/NoPadding").apply {
        init(modo, chave, GCMParameterSpec(128, ByteBuffer.allocate(12).put(base).putInt(i).array())); updateAAD(byteArrayOf(if (fim) 1 else 0))
    }

    /** Devolve onde escrever o conteúdo. Fechar grava o último pedaço. */
    fun fechar(saida: OutputStream, senha: CharArray): OutputStream {
        val sorteio = SecureRandom(); val sal = ByteArray(16).also(sorteio::nextBytes); val base = ByteArray(8).also(sorteio::nextBytes)
        val d = DataOutputStream(saida)
        d.write(MARCA); d.writeInt(VOLTAS); d.write(sal); d.write(base)
        val chave = chave(senha, sal, VOLTAS)
        return object : OutputStream() {
            private val junta = ByteArray(PEDACO); private var tem = 0; private var i = 0; private var fechado = false
            private fun soltar(fim: Boolean) { val c = cifra(Cipher.ENCRYPT_MODE, chave, base, i++, fim).doFinal(junta, 0, tem); d.writeByte(if (fim) 1 else 0); d.writeInt(c.size); d.write(c); tem = 0 }
            override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)
            override fun write(b: ByteArray, de: Int, quantos: Int) { var o = de; var falta = quantos; while (falta > 0) { if (tem == PEDACO) soltar(false); val n = minOf(falta, PEDACO - tem); System.arraycopy(b, o, junta, tem, n); tem += n; o += n; falta -= n } }
            override fun close() { if (!fechado) { fechado = true; soltar(true); d.close() } }
        }
    }

    fun abrir(entrada: InputStream, senha: CharArray): InputStream {
        val d = DataInputStream(entrada)
        try {
            val marca = ByteArray(MARCA.size); d.readFully(marca)
            if (!marca.contentEquals(MARCA)) throw NaoAbriuACopia("Este arquivo não é uma cópia do KouranAI.")
            val voltas = d.readInt(); val sal = ByteArray(16).also(d::readFully); val base = ByteArray(8).also(d::readFully)
            if (voltas !in 100_000..5_000_000) throw NaoAbriuACopia("A cópia está estragada.")
            val chave = chave(senha, sal, voltas)
            return object : InputStream() {
                private var parte = ByteArray(0); private var o = 0; private var i = 0; private var acabou = false
                private fun mais(): Boolean {
                    while (o == parte.size) {
                        if (acabou) return false
                        try {
                            val fim = d.readByte().toInt() == 1; val n = d.readInt()
                            if (n !in 16..PEDACO + 16) throw NaoAbriuACopia("A cópia está estragada.")
                            val c = ByteArray(n).also(d::readFully)
                            parte = cifra(Cipher.DECRYPT_MODE, chave, base, i, fim).doFinal(c); o = 0; acabou = fim; i++
                        } catch (_: GeneralSecurityException) { throw NaoAbriuACopia(if (i == 0) "Senha errada." else "A cópia está estragada.") } catch (_: EOFException) { throw NaoAbriuACopia("A cópia está incompleta.") }
                    }
                    return true
                }
                override fun read(): Int = if (mais()) parte[o++].toInt() and 255 else -1
                override fun read(b: ByteArray, de: Int, quantos: Int): Int { if (quantos == 0) return 0; if (!mais()) return -1; val n = minOf(quantos, parte.size - o); System.arraycopy(parte, o, b, de, n); o += n; return n }
                override fun close() = d.close()
            }
        } catch (_: EOFException) { throw NaoAbriuACopia("Este arquivo não é uma cópia do KouranAI.") }
    }
}
