package ai.kouran.pessoal.conversa

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface Guarda {
    fun ler(): String?
    fun guardar(texto: String)
}

/** Guarda um texto cifrado com uma chave que nunca sai do chip de segurança do celular. */
class Cofre(contexto: Context, nome: String) : Guarda {
    private val arquivo = File(contexto.noBackupFilesDir, "$nome.cofre")
    private val apelido = "kouran.$nome"

    @Synchronized override fun ler(): String? {
        if (!arquivo.exists()) return null
        val dados = arquivo.readBytes()
        val cifra = Cipher.getInstance(MODO)
        cifra.init(Cipher.DECRYPT_MODE, chave(), GCMParameterSpec(128, dados, 0, 12))
        return String(cifra.doFinal(dados, 12, dados.size - 12), Charsets.UTF_8)
    }

    @Synchronized override fun guardar(texto: String) {
        val cifra = Cipher.getInstance(MODO)
        cifra.init(Cipher.ENCRYPT_MODE, chave())
        val novo = File(arquivo.path + ".novo")
        novo.outputStream().use { it.write(cifra.iv); it.write(cifra.doFinal(texto.toByteArray())); it.fd.sync() }
        check(novo.renameTo(arquivo)) { "o cofre não gravou" }
    }

    private fun chave(): SecretKey {
        val loja = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (loja.getKey(apelido, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(apelido, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        }.generateKey()
    }

    private companion object { const val MODO = "AES/GCM/NoPadding" }
}
