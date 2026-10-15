package studio.narto.android.screen

import android.app.AlertDialog
import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.widget.*

class GenrePicker(private val context: Context, private val genres: List<String>, initial: Set<String>,
    private val apply: (Set<String>) -> Unit) {
    private val chosen = initial.toMutableSet()
    fun show(): AlertDialog {
        val body = Theme.column(context, 16)
        val input = EditText(context).apply {
            hint = "Procurar género"; contentDescription = "Procurar género"; setSingleLine(true)
            setTextColor(android.graphics.Color.WHITE); setHintTextColor(Theme.muted); typeface = Theme.body(context); textSize = 14f
        }
        body.addView(input)
        val list = ListView(context).apply { choiceMode = ListView.CHOICE_MODE_MULTIPLE }
        var visible = emptyList<String>()
        fun render(query: String) {
            visible = (chosen + genres).distinct().filter { it.contains(query, true) }.sorted()
            list.adapter = ArrayAdapter(context, android.R.layout.simple_list_item_multiple_choice, visible)
            visible.forEachIndexed { i, v -> list.setItemChecked(i, v in chosen) }
        }
        list.setOnItemClickListener { _, _, position, _ ->
            val item = visible[position]
            if (list.isItemChecked(position)) {
                if (chosen.size < 20) chosen.add(item) else { list.setItemChecked(position, false); Toast.makeText(context, "Até 20 géneros", Toast.LENGTH_SHORT).show() }
            } else chosen.remove(item)
        }
        render("")
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = render(s.toString())
            override fun afterTextChanged(s: Editable?) = Unit
        })
        body.addView(list, LinearLayout.LayoutParams(-1, (context.resources.displayMetrics.heightPixels * 0.45f).toInt()))
        return AlertDialog.Builder(context).setTitle("Géneros").setView(body).setNegativeButton("Cancelar", null)
            .setNeutralButton("Limpar") { _, _ -> apply(emptySet()) }
            .setPositiveButton("Escolher") { _, _ -> apply(chosen.toSet()) }.show()
    }
}
