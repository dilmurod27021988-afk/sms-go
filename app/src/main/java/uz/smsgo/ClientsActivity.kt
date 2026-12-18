package uz.smsgo

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class ClientsActivity : Activity() {
    private lateinit var ui: Ui
    private lateinit var search: EditText
    private lateinit var listBox: LinearLayout
    private lateinit var scroll: ScrollView
    private val chipTvs = ArrayList<TextView>()
    private var filter = 0
    private var page = 0
    private val size = 20

    private val upd = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { rebuild() }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        Store.ensureLoaded(this)
        ui = Ui(this)
        window.statusBarColor = ui.NAVY

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(ui.BG) }
        root.addView(ui.topBar("Mijozlar", "${Store.rows.size} ta") { finish() })

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(24))
        }
        search = EditText(this).apply {
            hint = "Ism yoki raqam bo'yicha qidirish"
            textSize = 14f
            setSingleLine(true)
            background = ui.bg(Color.WHITE, 12, ui.LINE)
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) { page = 0; rebuild() }
            })
        }
        body.addView(search)

        val chips = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, ui.dp(8), 0, ui.dp(8))
        }
        val names = listOf("Hammasi", "Yubor.", "Xato", "Navb.", "Noto'g'ri")
        for ((i, n) in names.withIndex()) {
            val ch = ui.label(n, 11f, ui.MUTED, true).apply {
                gravity = Gravity.CENTER
                setPadding(ui.dp(2), ui.dp(7), ui.dp(2), ui.dp(7))
                setOnClickListener { filter = i; page = 0; rebuild() }
            }
            chipTvs.add(ch)
            chips.addView(ui.w(ch, 2))
        }
        body.addView(chips)

        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(listBox)

        scroll = ScrollView(this).apply {
            addView(body)
            layoutParams = LinearLayout.LayoutParams(ui.MATCH, 0, 1f)
        }
        root.addView(scroll)
        setContentView(root)
        ui.registerUpdate(this, upd)
        rebuild()
    }

    override fun onDestroy() {
        try { unregisterReceiver(upd) } catch (e: Exception) {}
        super.onDestroy()
    }

    private fun rebuild() {
        for (i in chipTvs.indices) {
            val sel = i == filter
            chipTvs[i].setTextColor(if (sel) Color.WHITE else ui.MUTED)
            chipTvs[i].background = ui.bg(if (sel) ui.GREEN else ui.LINE, 20)
        }
        val q = search.text.toString().trim().lowercase()
        val qd = q.filter { it.isDigit() }
        val all = Store.rows.withIndex().filter { iv ->
            val r = iv.value
            val okF = when (filter) { 1 -> r.status == 1; 2 -> r.status == 2; 3 -> r.status == 0; 4 -> r.status == 3; else -> true }
            val okQ = q.isEmpty() || r.name.lowercase().contains(q) || (qd.isNotEmpty() && r.phone.contains(qd))
            okF && okQ
        }
        if (page > 0 && page * size >= all.size) page = 0
        listBox.removeAllViews()
        if (all.isEmpty()) {
            listBox.addView(ui.label(if (Store.rows.isEmpty()) "Hali fayl yuklanmagan" else "Hech narsa topilmadi", 13f, ui.MUTED).apply {
                setPadding(ui.dp(4), ui.dp(8), 0, 0)
            })
            return
        }
        val box = ui.card().apply { setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(4)) }
        val items = all.drop(page * size).take(size)
        for ((i, iv) in items.withIndex()) {
            if (i > 0) box.addView(ui.divider())
            box.addView(ui.clientRow(iv.index + 1, iv.value))
        }
        listBox.addView(box)
        listBox.addView(ui.pager(page, all.size, size) { page = it; rebuild(); scroll.scrollTo(0, 0) })
        listBox.addView(ui.label("Jami ${all.size} ta · har sahifada $size tadan", 11f, ui.MUTED).apply {
            gravity = Gravity.CENTER
            setPadding(0, ui.dp(6), 0, 0)
        })
    }
}
