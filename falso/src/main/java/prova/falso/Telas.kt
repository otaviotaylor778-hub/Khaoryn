package prova.falso

import android.app.Activity
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.whatsapp.R
import kotlin.math.abs

/** Imita o caminho do WhatsApp com os mesmos marcadores: lista, busca, conversa, caixa e botão de enviar. Mestre Splinter só aparece pela busca. */
class Conversas : Activity() {
    private class Pessoa(val nome: String, val ultima: String, val pendentes: Int, val naLista: Boolean = true)
    private val todas = listOf(Pessoa("Ana Paula", "chegou a encomenda", 2), Pessoa("Trabalho", "até amanhã", 0), Pessoa("Família", "foto", 5), Pessoa("Mestre Splinter", "treino às 6", 0, false), Pessoa("Mestre Splinter e filhos", "pizza", 0, false), Pessoa("Otávio (Você)", "lista", 0, false))

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); lista("") }
    private fun coluna() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 140, 40, 140) }

    private fun lista(busca: String) {
        val tudo = coluna()
        if (busca.isEmpty()) tudo.addView(TextView(this).apply { id = R.id.my_search_bar; text = "Pergunte à Meta AI ou pesquise"; textSize = 20f; setPadding(0, 30, 0, 30); setOnClickListener { procurar() } })
        linhas(tudo, todas.filter { it.naLista }); setContentView(ScrollView(this).apply { addView(tudo) })
    }
    private fun procurar() {
        val tudo = coluna(); val achados = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val campo = EditText(this).apply { id = R.id.search_input; hint = "Pesquisar..." }
        campo.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { achados.removeAllViews(); if (!s.isNullOrBlank()) linhas(achados, todas.filter { it.nome.contains(s.toString(), true) }) }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
        })
        tudo.addView(campo); tudo.addView(achados); setContentView(tudo); campo.requestFocus()
    }
    private fun linhas(onde: LinearLayout, quais: List<Pessoa>) = quais.forEach { p ->
        onde.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(0, 30, 0, 30); setOnClickListener { conversa(p) }
            addView(TextView(context).apply { id = R.id.conversations_row_contact_name; text = p.nome; textSize = 20f }); addView(TextView(context).apply { text = p.ultima })
            if (p.pendentes > 0) addView(TextView(context).apply { id = R.id.conversations_row_message_count; text = "${p.pendentes}"; contentDescription = "${p.pendentes} mensagens não lidas" })
        })
    }
    private fun conversa(p: Pessoa) {
        val tudo = coluna(); tudo.addView(TextView(this).apply { id = R.id.conversation_contact_name; text = p.nome; textSize = 22f })
        val falas = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(TextView(context).apply { text = p.ultima }) }
        val caixa = EditText(this).apply { id = R.id.entry; hint = "Mensagem" }
        tudo.addView(falas); tudo.addView(caixa)
        tudo.addView(Button(this).apply { id = R.id.send; text = ""; contentDescription = "Enviar"; setOnClickListener { falas.addView(TextView(context).apply { text = "ENVIADA PARA ${p.nome}: ${caixa.text}" }); caixa.setText("") } })
        setContentView(tudo)
    }
}

/** Imita o TikTok: para cima passa o vídeo, para o lado abre o perfil. */
class Videos : Activity() {
    private var qual = 1
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val texto = TextView(this).apply { text = "Video 1"; textSize = 40f; setPadding(60, 400, 60, 0) }
        val dedo = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onFling(de: MotionEvent?, ate: MotionEvent, vx: Float, vy: Float): Boolean { texto.text = if (abs(vx) > abs(vy)) "Perfil da pessoa" else "Video ${if (vy < 0) ++qual else --qual}"; return true }
        })
        texto.isClickable = true
        @Suppress("ClickableViewAccessibility") texto.setOnTouchListener { _: View, e -> dedo.onTouchEvent(e) }
        setContentView(texto)
    }
}
