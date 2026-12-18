package uz.smsgo

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryActivity : Activity() {
    private lateinit var ui: Ui
    private lateinit var body: LinearLayout
    private lateinit var scroll: ScrollView
    private var page = 0
    private val size = 10

    private val upd = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { build() }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        ui = Ui(this)
        window.statusBarColor = ui.NAVY
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(ui.BG) }
        root.addView(ui.topBar("Tarix", "${Store.history(this).size} ta") { finish() })
        body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(24))
        }
        scroll = ScrollView(this).apply {
            addView(body)
            layoutParams = LinearLayout.LayoutParams(ui.MATCH, 0, 1f)
        }
        root.addView(scroll)
        setContentView(root)
        ui.registerUpdate(this, upd)
        build()
    }

    override fun onDestroy() {
        try { unregisterReceiver(upd) } catch (e: Exception) {}
        super.onDestroy()
    }

    private fun sTile(t: String, v: String, color: Int): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.bg(Color.WHITE, 12, ui.LINE)
            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
            addView(ui.label(t, 11f, ui.MUTED))
            addView(ui.label(v, 16f, color, true))
        }
        return ui.w(box, 3)
    }

    private fun dayLabel(t: Long): String {
        val today0 = Store.dayStart(System.currentTimeMillis())
        return when {
            t >= today0 -> "Bugun"
            t >= today0 - 86400000L -> "Kecha"
            else -> SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(t))
        }
    }

    private fun build() {
        body.removeAllViews()
        val hist = Store.history(this)
        if (page > 0 && page * size >= hist.size) page = 0
        val sent = hist.sumOf { it.optInt("s") }
        val fail = hist.sumOf { it.optInt("f") }
        val sched = hist.count { it.optBoolean("r") }
        body.addView(ui.row(sTile("Yuborildi", "$sent", ui.GREEN), sTile("Xato", "$fail", ui.RED), sTile("Reja bilan", "$sched", ui.BLUE)).apply {
            setPadding(0, 0, 0, ui.dp(8))
        })
        if (hist.isEmpty()) {
            body.addView(ui.label("Hali yuborish bo'lmagan", 13f, ui.MUTED).apply { setPadding(ui.dp(4), ui.dp(8), 0, 0) })
            return
        }
        var lastDay = ""
        var box: LinearLayout? = null
        for (o in hist.drop(page * size).take(size)) {
            val day = dayLabel(o.optLong("t"))
            if (day != lastDay || box == null) {
                lastDay = day
                body.addView(ui.label(day, 12f, ui.MUTED, true).apply { setPadding(ui.dp(2), ui.dp(8), 0, ui.dp(4)) })
                box = ui.card().apply { setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(4)) }
                body.addView(box)
            } else {
                box.addView(ui.divider())
            }
            box.addView(ui.histRow(o, false))
        }
        body.addView(ui.pager(page, hist.size, size) { page = it; build(); scroll.scrollTo(0, 0) })
        body.addView(ui.label("Har sahifada $size tadan", 11f, ui.MUTED).apply {
            gravity = Gravity.CENTER
            setPadding(0, ui.dp(6), 0, 0)
        })
    }
}
