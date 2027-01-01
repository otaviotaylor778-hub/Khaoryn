package ai.kouran.pessoal.nucleo

import android.content.Context
import android.opengl.GLES30 as G
import ai.kouran.pessoal.R
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.sin

/** Desenha um quadro com OpenGL. Só pode ser usado na linha que tem a placa gráfica. */
internal class Pintor(contexto: Context, qualidade: Int) {
    private class Programa(vertice: String, fragmento: String) {
        val id = G.glCreateProgram()
        private val lugares = HashMap<String, Int>()

        init {
            for ((tipo, fonte) in listOf(G.GL_VERTEX_SHADER to vertice, G.GL_FRAGMENT_SHADER to fragmento)) {
                val parte = G.glCreateShader(tipo)
                G.glShaderSource(parte, fonte); G.glCompileShader(parte)
                val certo = IntArray(1); G.glGetShaderiv(parte, G.GL_COMPILE_STATUS, certo, 0)
                check(certo[0] != 0) { "desenho recusado: " + G.glGetShaderInfoLog(parte).take(400) }
                G.glAttachShader(id, parte); G.glDeleteShader(parte)
            }
            G.glBindAttribLocation(id, 0, "a"); G.glLinkProgram(id)
            val certo = IntArray(1); G.glGetProgramiv(id, G.GL_LINK_STATUS, certo, 0)
            check(certo[0] != 0) { "desenho não ligou: " + G.glGetProgramInfoLog(id).take(400) }
        }

        fun u(nome: String) = lugares.getOrPut(nome) { G.glGetUniformLocation(id, nome) }
    }

    private val corpo = Programa(VERTICE, contexto.resources.openRawResource(R.raw.nucleo).bufferedReader().use { it.readText() }.replace("//QUALIDADE", "#define QUALIDADE $qualidade"))
    private val pontos = Programa(PONTO_V, PONTO_F)
    private val tampao = IntArray(2).also { G.glGenBuffers(2, it, 0) }
    private var poeira = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    init {
        G.glBindBuffer(G.GL_ARRAY_BUFFER, tampao[0])
        val quadro = ByteBuffer.allocateDirect(24).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(floatArrayOf(-1f, -1f, 3f, -1f, -1f, 3f)); position(0) }
        G.glBufferData(G.GL_ARRAY_BUFFER, 24, quadro, G.GL_STATIC_DRAW)
        G.glEnableVertexAttribArray(0)
        G.glEnable(G.GL_BLEND)
        G.glClearColor(0f, 0f, 0f, 0f)
    }

    fun pintar(n: Animacao, largura: Int, altura: Int, compacto: Boolean) {
        G.glViewport(0, 0, largura, altura)
        G.glClear(G.GL_COLOR_BUFFER_BIT)
        G.glBlendFunc(G.GL_ONE, G.GL_ONE_MINUS_SRC_ALPHA)
        G.glUseProgram(corpo.id)
        G.glBindBuffer(G.GL_ARRAY_BUFFER, tampao[0]); G.glVertexAttribPointer(0, 2, G.GL_FLOAT, false, 0, 0)
        fun f(nome: String, x: Float) = G.glUniform1f(corpo.u(nome), x)
        fun f2(nome: String, x: FloatArray) = G.glUniform2f(corpo.u(nome), x[0], x[1])
        G.glUniform2f(corpo.u("tela"), largura.toFloat(), altura.toFloat())
        f("t", n.t % 1000); f("giro", n.fase); f("energia", n.energia); f("desfaz", n.desfaz); f("foco", n.foco); f("zoom", n.zoom); f("detalhe", if (compacto) 0f else 1f)
        f("ouve", n.ouve); f("som", n.som); f("alerta", n.alerta); f("matiz", n.matiz); f("painel", n.painel); f("pulso", n.pulso); f("rosto", 1 - n.desfaz)
        f("cara", if (compacto) 1.32f else 1.06f); f("brilhos", n.brilhos)
        val giraCor = Sinais.tom * (1 - n.alerta)
        G.glUniform3f(corpo.u("tom"), cos(giraCor), sin(giraCor), Sinais.vivo)
        f2("olhar", n.olhar); f2("lugar", n.lugar); f2("inclina", n.inclina); f2("braco", n.bracos)
        G.glUniform4fv(corpo.u("olhoE"), 1, n.olhoE, 0); G.glUniform4fv(corpo.u("olhoD"), 1, n.olhoD, 0); G.glUniform4fv(corpo.u("boca"), 1, n.boca, 0)
        G.glUniform4fv(corpo.u("ondas"), 3, n.ondas, 0); G.glUniform4fv(corpo.u("osso"), 26, n.ossos, 0); G.glUniform2fv(corpo.u("raio"), 26, n.raios, 0)
        G.glDrawArrays(G.GL_TRIANGLES, 0, 3)

        val dados = n.poeira.dados
        if (poeira.capacity() < dados.size) poeira = ByteBuffer.allocateDirect(dados.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        poeira.position(0); poeira.put(dados); poeira.position(0)
        G.glUseProgram(pontos.id)
        G.glBindBuffer(G.GL_ARRAY_BUFFER, tampao[1]); G.glBufferData(G.GL_ARRAY_BUFFER, dados.size * 4, poeira, G.GL_DYNAMIC_DRAW); G.glVertexAttribPointer(0, 4, G.GL_FLOAT, false, 0, 0)
        val m = minOf(largura, altura).toFloat()
        G.glUniform2f(pontos.u("escala"), m / largura / n.zoom, m / altura / n.zoom); G.glUniform1f(pontos.u("tam"), m * .017f)
        val tinta = girar(floatArrayOf(.74f + n.alerta * .26f, .40f - n.alerta * .2f, 1 - n.alerta * .5f), giraCor, Sinais.vivo)
        G.glUniform3f(pontos.u("tinta"), tinta[0], tinta[1], tinta[2])
        G.glBlendFunc(G.GL_ONE, G.GL_ONE); G.glDrawArrays(G.GL_POINTS, 0, n.poeira.total)
    }

    /** A mesma conta do desenho: gira a cor em volta do cinza. */
    private fun girar(c: FloatArray, angulo: Float, vivo: Float): FloatArray {
        val co = cos(angulo); val s = sin(angulo) * .57735f; val m = (c[0] + c[1] + c[2]) / 3 * (1 - co)
        val r = floatArrayOf(c[0] * co + (c[2] - c[1]) * s + m, c[1] * co + (c[0] - c[2]) * s + m, c[2] * co + (c[1] - c[0]) * s + m)
        val cinza = (r[0] + r[1] + r[2]) / 3
        return FloatArray(3) { (cinza + (r[it] - cinza) * vivo).coerceIn(0f, 1f) }
    }

    private companion object {
        const val VERTICE = "#version 300 es\nin vec2 a; void main(){ gl_Position = vec4(a, 0., 1.); }"
        const val PONTO_V = "#version 300 es\nin vec4 a; uniform vec2 escala; uniform float tam; out float brilho;\nvoid main(){ gl_Position = vec4(a.xy*escala, 0., 1.); gl_PointSize = max(1.5, a.z*tam); brilho = a.w; }"
        const val PONTO_F = "#version 300 es\nprecision mediump float; in float brilho; uniform vec3 tinta; out vec4 saida;\nvoid main(){ float d = length(gl_PointCoord - .5)*2.; float l = exp(-d*d*5.)*brilho; saida = vec4(mix(tinta, vec3(1.), l*l)*l, l*.6); }"
    }
}
