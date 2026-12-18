package uz.smsgo

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Ui(val c: Context) {
    val NAVY = 0xFF0F172A.toInt()
    val BG = 0xFFF1F5F9.toInt()
    val MUTED = 0xFF64748B.toInt()
    val LINE = 0xFFE2E8F0.toInt()
    val GREEN = 0xFF059669.toInt()
    val GREEN_L = 0xFF10B981.toInt()
    val RED = 0xFFEF4444.toInt()
    val AMBER = 0xFFF59E0B.toInt()
    val SLATE = 0xFF94A3B8.toInt()
    val BLUE = 0xFF2563EB.toInt()
    val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    fun dp(v: Int): Int = (v * c.resources.displayMetrics.density).toInt()

    fun bg(color: Int, r: Int = 14, stroke: Int = 0): GradientDrawable = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(r).toFloat()
        if (stroke != 0) setStroke(dp(1), stroke)
    }

    fun tint(col: Int): Int = (col and 0x00FFFFFF) or 0x1F000000

    fun label(t: String, sz: Float, color: Int, bold: Boolean = false): TextView = TextView(c).apply {
        text = t; textSize = sz; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    fun card(): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        background = bg(Color.WHITE, 16, LINE)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, 0, 0, dp(12)) }
    }

    fun btn(t: String, color: Int, filled: Boolean, click: () -> Unit): Button = Button(c).apply {
        text = t; isAllCaps = false; textSize = 15f; typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (filled) Color.WHITE else color)
        background = if (filled) bg(color, 12) else bg(Color.WHITE, 12, color)
        stateListAnimator = null
        setOnClickListener { click() }
        layoutParams = LinearLayout.LayoutParams(MATCH, dp(50)).apply { setMargins(0, dp(5), 0, dp(5)) }
    }

    fun halfBtn(t: String, color: Int, filled: Boolean, click: () -> Unit): Button = Button(c).apply {
        text = t; isAllCaps = false; textSize = 13f; typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (filled) Color.WHITE else color)
        background = if (filled) bg(color, 10) else bg(Color.WHITE, 10, color)
        stateListAnimator = null
        setOnClickListener { click() }
        layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }
    }

    fun row(vararg v: View): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        for (x in v) addView(x)
    }

    fun w(v: View, m: Int = 3): View {
        v.layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(m), 0, dp(m), 0) }
        return v
    }

    fun pill(t: String, color: Int): TextView = label(t, 11f, color, true).apply {
        setPadding(dp(9), dp(4), dp(9), dp(4))
        background = bg(tint(color), 20)
    }

    fun statusPill(s: Int): TextView = when (s) {
        1 -> pill("Yuborildi ✓", GREEN_L)
        2 -> pill("Xato", RED)
        3 -> pill("Noto'g'ri", AMBER)
        else -> pill("Navbatda", SLATE)
    }

    fun divider(): View = View(c).apply {
        setBackgroundColor(LINE)
        layoutParams = LinearLayout.LayoutParams(MATCH, dp(1))
    }

    fun topBar(title: String, count: String, onBack: () -> Unit): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(NAVY)
        setPadding(dp(14), dp(12), dp(14), dp(12))
        addView(label("‹", 26f, Color.WHITE, true).apply {
            setPadding(0, 0, dp(14), 0)
            setOnClickListener { onBack() }
        })
        addView(label(title, 18f, Color.WHITE, true).apply { layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f) })
        addView(label(count, 11f, 0xFF6EE7B7.toInt(), true).apply {
            setPadding(dp(10), dp(3), dp(10), dp(3))
            background = bg(0xFF1E293B.toInt(), 20)
        })
    }

    fun clientRow(n: Int, r: Row): View {
        val nm = if (r.name.isEmpty()) "(ismsiz)" else r.name
        val left = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
            addView(label(if (n > 0) "$n. $nm" else nm, 13f, NAVY, true))
            addView(label(if (r.phone.isEmpty()) "raqam yo'q" else r.phone, 12f, MUTED))
        }
        return LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
            addView(left); addView(statusPill(r.status))
        }
    }

    fun histRow(o: JSONObject, withDate: Boolean): View {
        val k = o.optInt("k")
        val sub = (if (k > 0) "SIM $k · " else "") + (if (o.optBoolean("r")) "reja" else "qo'lda") +
            (if (o.optString("m").isNotEmpty()) " · ${o.optString("m")}" else "")
        val fmt = SimpleDateFormat(if (withDate) "dd.MM HH:mm" else "HH:mm", Locale.getDefault())
        val title = fmt.format(Date(o.optLong("t"))) + " · jami ${o.optInt("a")}"
        val left = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
            addView(label(title, 13f, NAVY, true))
            addView(label(sub, 12f, MUTED))
        }
        val s = o.optInt("s")
        val f = o.optInt("f")
        val right = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            if (s > 0 || f == 0) addView(pill("$s ✓", GREEN_L).apply { setMargins2(this) })
            if (f > 0) addView(pill("$f ✗", RED).apply { setMargins2(this) })
        }
        return LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(8))
            addView(left); addView(right)
        }
    }

    private fun setMargins2(v: View) {
        v.layoutParams = LinearLayout.LayoutParams(WRAP, WRAP).apply { setMargins(dp(2), 0, dp(2), 0) }
    }

    fun seeAll(text: String, click: () -> Unit): TextView = label(text, 13f, GREEN, true).apply {
        gravity = Gravity.CENTER
        setPadding(dp(8), dp(11), dp(8), dp(11))
        background = bg(tint(GREEN_L), 10)
        layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { setMargins(0, dp(6), 0, 0) }
        setOnClickListener { click() }
    }

    fun pager(page: Int, total: Int, size: Int, go: (Int) -> Unit): LinearLayout {
        val pages = maxOf(1, (total + size - 1) / size)
        val hasPrev = page > 0
        val hasNext = page < pages - 1
        val prev = label("‹ Oldingi", 12f, if (hasPrev) NAVY else SLATE, true).apply {
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = bg(Color.WHITE, 10, LINE)
            if (hasPrev) setOnClickListener { go(page - 1) }
        }
        val next = label("Keyingi ›", 12f, if (hasNext) Color.WHITE else SLATE, true).apply {
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = if (hasNext) bg(GREEN, 10) else bg(Color.WHITE, 10, LINE)
            if (hasNext) setOnClickListener { go(page + 1) }
        }
        val mid = label("${page + 1} / $pages", 13f, NAVY, true).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        }
        return LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(2))
            addView(prev); addView(mid); addView(next)
        }
    }

    fun registerUpdate(a: Activity, r: BroadcastReceiver) {
        val f = IntentFilter(SendService.ACTION_UPDATE)
        if (Build.VERSION.SDK_INT >= 33) a.registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED) else a.registerReceiver(r, f)
    }
}
