package uz.smsgo

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class MainActivity : Activity() {
    private lateinit var ui: Ui
    private lateinit var donut: DonutView
    private lateinit var bar7: BarView
    private lateinit var heroChip: TextView
    private lateinit var heroBig: TextView
    private lateinit var heroEta: TextView
    private lateinit var avgTv: TextView
    private lateinit var simCard: LinearLayout
    private lateinit var simRow: LinearLayout
    private lateinit var fileTv: TextView
    private lateinit var schedPanel: LinearLayout
    private lateinit var schedTv: TextView
    private lateinit var schedSimTv: TextView
    private lateinit var runTv: TextView
    private lateinit var progBar: ProgressBar
    private lateinit var delay: EditText
    private lateinit var btnSend: android.widget.Button
    private lateinit var clientsBox: LinearLayout
    private lateinit var histBox: LinearLayout
    private val heroTvs = ArrayList<TextView>()
    private val kpiTvs = ArrayList<TextView>()
    private val dayNames = arrayOf("Du", "Se", "Ch", "Pa", "Ju", "Sh", "Ya")

    private val upd = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { refresh() }
    }

    private fun miniTile(title: String, color: Int): View {
        val v = ui.label("0", 16f, Color.WHITE, true)
        heroTvs.add(v)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.bg(0xFF1E293B.toInt(), 10)
            setPadding(ui.dp(8), ui.dp(7), ui.dp(8), ui.dp(7))
            addView(ui.label("● $title", 11f, color))
            addView(v)
        }
        return ui.w(box, 3)
    }

    private fun kpi(title: String, color: Int): View {
        val v = ui.label("0", 22f, color, true)
        kpiTvs.add(v)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.bg(Color.WHITE, 14, ui.LINE)
            setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10))
            addView(ui.label(title, 11f, ui.MUTED))
            addView(v)
        }
        return ui.w(box, 4)
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        ui = Ui(this)
        Store.ensureLoaded(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.statusBarColor = ui.NAVY

        val page = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(ui.BG) }

        // Sarlavha
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(ui.NAVY)
            setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(16))
        }
        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_logo)
            layoutParams = LinearLayout.LayoutParams(ui.dp(44), ui.dp(44))
        })
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(12), 0, 0, 0)
            addView(ui.label("SMS GO", 22f, Color.WHITE, true))
            addView(ui.label("Xabarlar bir zumda manzilga!", 12f, 0xFF6EE7B7.toInt()))
        }
        header.addView(titles)
        page.addView(header)

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(24))
        }

        // Hero dashboard
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ui.bg(ui.NAVY, 16)
            setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(14))
            layoutParams = LinearLayout.LayoutParams(ui.MATCH, ui.WRAP).apply { setMargins(0, 0, 0, ui.dp(12)) }
        }
        heroChip = ui.label("● Tayyor", 11f, ui.SLATE, true).apply { setPadding(ui.dp(10), ui.dp(3), ui.dp(10), ui.dp(3)) }
        val heroTitle = ui.label("Dashboard", 14f, Color.WHITE, true).apply { layoutParams = LinearLayout.LayoutParams(0, ui.WRAP, 1f) }
        hero.addView(ui.row(heroTitle, heroChip))
        donut = DonutView(this).apply { layoutParams = LinearLayout.LayoutParams(ui.dp(112), ui.dp(112)) }
        heroBig = ui.label("0", 26f, Color.WHITE, true)
        heroEta = ui.label("", 12f, 0xFF6EE7B7.toInt()).apply { setPadding(0, ui.dp(8), 0, 0) }
        val heroRight = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(14), 0, 0, 0)
            addView(heroBig)
            addView(ui.label("SMS yuborildi", 12f, ui.SLATE))
            addView(heroEta)
        }
        val donutRow = ui.row(donut, heroRight).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, ui.dp(10), 0, ui.dp(10))
        }
        hero.addView(donutRow)
        hero.addView(ui.row(miniTile("Yuborildi", ui.GREEN_L), miniTile("Xato", 0xFFF87171.toInt()), miniTile("Navbatda", ui.SLATE)))
        body.addView(hero)

        // KPI
        body.addView(ui.row(kpi("Jami mijoz", ui.BLUE), kpi("Bugun yuborildi", ui.GREEN)).apply {
            layoutParams = LinearLayout.LayoutParams(ui.MATCH, ui.WRAP).apply { setMargins(0, 0, 0, ui.dp(8)) }
        })
        body.addView(ui.row(kpi("Umumiy yuborilgan", ui.NAVY), kpi("Muvaffaqiyat", ui.GREEN)).apply {
            layoutParams = LinearLayout.LayoutParams(ui.MATCH, ui.WRAP).apply { setMargins(0, 0, 0, ui.dp(12)) }
        })

        // 7 kun
        val c2 = ui.card()
        avgTv = ui.label("", 11f, ui.MUTED).apply { gravity = Gravity.END }
        c2.addView(ui.row(ui.label("So'nggi 7 kun", 14f, ui.NAVY, true).apply { layoutParams = LinearLayout.LayoutParams(0, ui.WRAP, 1f) }, avgTv))
        bar7 = BarView(this).apply { layoutParams = LinearLayout.LayoutParams(ui.MATCH, ui.dp(130)).apply { setMargins(0, ui.dp(8), 0, 0) } }
        c2.addView(bar7)
        body.addView(c2)

        // SIM
        simCard = ui.card()
        simCard.addView(ui.label("SIM karta tanlash", 14f, ui.NAVY, true))
        simRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, ui.dp(8), 0, ui.dp(4))
        }
        simCard.addView(simRow)
        simCard.addView(ui.label("SMS lar tanlangan SIM dan ketadi.", 12f, ui.MUTED))
        body.addView(simCard)

        // Fayl + yuborish
        val c3 = ui.card()
        c3.addView(ui.label("Mijozlar ro'yxati", 14f, ui.NAVY, true))
        c3.addView(ui.btn("Excel (.xlsx) faylni tanlash", ui.GREEN, false) {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1)
        })
        fileTv = ui.label("Fayl tanlanmagan", 12f, ui.MUTED)
        c3.addView(fileTv)
        c3.addView(ui.label("Har bir SMS orasidagi pauza (soniya)", 12f, ui.MUTED).apply { setPadding(0, ui.dp(10), 0, ui.dp(4)) })
        delay = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(Store.delaySec(this@MainActivity).toString())
            textSize = 16f
            background = ui.bg(ui.BG, 10, ui.LINE)
            setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8))
        }
        c3.addView(delay)
        btnSend = ui.btn("Hammasiga yuborish", ui.GREEN, true) { startFlow(false) }
        c3.addView(btnSend)
        c3.addView(ui.row(
            ui.halfBtn("Qayta yuborish", ui.BLUE, false) { startFlow(true) },
            ui.halfBtn("To'xtatish", ui.RED, false) { SendService.stopFlag = true }
        ))
        progBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            progressTintList = ColorStateList.valueOf(ui.GREEN_L)
            layoutParams = LinearLayout.LayoutParams(ui.MATCH, ui.dp(8)).apply { setMargins(0, ui.dp(8), 0, ui.dp(4)) }
        }
        c3.addView(progBar)
        runTv = ui.label("", 12f, ui.MUTED)
        c3.addView(runTv)
        body.addView(c3)

        // Rejalashtirish
        val c5 = ui.card()
        c5.addView(ui.label("Rejalashtirish", 14f, ui.NAVY, true))
        schedTv = ui.label("Rejalashtirilmagan", 13f, ui.MUTED, true).apply { layoutParams = LinearLayout.LayoutParams(0, ui.WRAP, 1f) }
        schedSimTv = ui.label("", 12f, ui.MUTED)
        schedPanel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ui.dp(10), ui.dp(9), ui.dp(10), ui.dp(9))
            addView(schedTv); addView(schedSimTv)
            layoutParams = LinearLayout.LayoutParams(ui.MATCH, ui.WRAP).apply { setMargins(0, ui.dp(8), 0, ui.dp(4)) }
        }
        c5.addView(schedPanel)
        c5.addView(ui.row(
            ui.halfBtn("Vaqtni tanlash", ui.GREEN, true) { pickSchedule() },
            ui.halfBtn("Bekor qilish", ui.RED, false) {
                Scheduler.cancel(this); refresh(); Toast.makeText(this, "Reja bekor qilindi", Toast.LENGTH_SHORT).show()
            }
        ))
        c5.addView(ui.label("Reja ishlashi uchun telefon yoqiq bo'lsin. Xiaomi: Sozlamalar > Ilovalar > SMS GO > Avtoishga tushirish yoqilsin va Batareya tejash \"Cheklovsiz\" bo'lsin.", 11f, ui.MUTED).apply { setPadding(0, ui.dp(4), 0, 0) })
        body.addView(c5)

        // Mijozlar va tarix (qisqa)
        clientsBox = ui.card()
        body.addView(clientsBox)
        histBox = ui.card()
        body.addView(histBox)

        page.addView(ScrollView(this).apply {
            addView(body)
            layoutParams = LinearLayout.LayoutParams(ui.MATCH, 0, 1f)
        })
        setContentView(page)

        ui.registerUpdate(this, upd)
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED && !Store.askedPhone(this)) {
            Store.setAskedPhone(this)
            requestPermissions(arrayOf(Manifest.permission.READ_PHONE_STATE), 4)
        }
        refresh()
    }

    override fun onResume() { super.onResume(); refresh() }
    override fun onDestroy() { try { unregisterReceiver(upd) } catch (e: Exception) {}; super.onDestroy() }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun fileName(u: Uri): String = try {
        contentResolver.query(u, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0) c.getString(i) ?: "" else ""
            } else ""
        } ?: ""
    } catch (e: Exception) { "" }

    override fun onActivityResult(rc: Int, res: Int, d: Intent?) {
        super.onActivityResult(rc, res, d)
        if (rc == 1 && res == RESULT_OK && d?.data != null) {
            try {
                val list = Xlsx.read(this, d.data!!)
                Store.setRows(this, list, fileName(d.data!!))
            } catch (e: Exception) {
                toast("Faylni o'qib bo'lmadi. .xlsx formatda saqlang.")
            }
            refresh()
        }
    }

    // ---- yuborish ----
    private fun startFlow(retry: Boolean) {
        if (SendService.running) { toast("Yuborish davom etyapti"); return }
        if (retry) {
            val failed = Store.rows.filter { it.status == 2 }
            if (failed.isEmpty()) { toast("Xatolik bilan tugagan qator yo'q"); return }
            failed.forEach { it.status = 0 }
            Store.save(this)
            refresh()
        }
        if (Store.rows.none { it.status == 0 }) { toast("Yuboriladigan qator yo'q"); return }
        val perms = ArrayList<String>()
        if (checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) perms.add(Manifest.permission.SEND_SMS)
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        if (perms.isNotEmpty()) requestPermissions(perms.toTypedArray(), 2) else confirmStart()
    }

    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, g: IntArray) {
        if (rc == 2) {
            val i = p.indexOf(Manifest.permission.SEND_SMS)
            if (i < 0 || g[i] == PackageManager.PERMISSION_GRANTED) confirmStart()
            else toast("SMS yuborish ruxsati berilmadi")
        } else if (rc == 4) {
            refresh()
        }
    }

    private fun confirmStart() {
        val n = Store.rows.count { it.status == 0 }
        val slot = Store.simSlot(this)
        val simTxt = if (slot > 0) " (SIM $slot)" else ""
        AlertDialog.Builder(this).setMessage("$n ta SMS yuboriladi$simTxt. Davom etasizmi?")
            .setPositiveButton("Ha") { _, _ ->
                Store.setDelay(this, delay.text.toString().toIntOrNull() ?: 3)
                startForegroundService(Intent(this, SendService::class.java))
                refresh()
            }.setNegativeButton("Yo'q", null).show()
    }

    // ---- rejalashtirish ----
    private fun pickSchedule() {
        val cal = Calendar.getInstance(); cal.add(Calendar.MINUTE, 10)
        DatePickerDialog(this, DatePickerDialog.OnDateSetListener { _, y, m, d ->
            TimePickerDialog(this, TimePickerDialog.OnTimeSetListener { _, h, mi ->
                val c = Calendar.getInstance()
                c.set(y, m, d, h, mi, 0); c.set(Calendar.MILLISECOND, 0)
                applySchedule(c.timeInMillis)
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun applySchedule(t: Long) {
        if (t < System.currentTimeMillis() + 60000) { toast("Kamida 1 daqiqadan keyingi vaqtni tanlang"); return }
        if (Store.rows.none { it.status == 0 }) { toast("Avval Excel faylni yuklang"); return }
        if (checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.SEND_SMS), 3)
            toast("SMS ruxsatini bering, so'ng vaqtni qayta tanlang")
            return
        }
        if (!Scheduler.canExact(this)) {
            toast("\"Aniq vaqtli signal\" ruxsatini yoqing, so'ng vaqtni qayta tanlang")
            try { startActivity(Scheduler.settingsIntent(this)) } catch (e: Exception) {}
            return
        }
        Store.setDelay(this, delay.text.toString().toIntOrNull() ?: 3)
        Scheduler.set(this, t)
        refresh()
        toast("Rejalashtirildi: ${Store.fmt(t)}")
    }

    // ---- SIM kartalar ----
    private fun simOption(s: Sims.Sim, selected: Boolean): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ui.dp(10), ui.dp(8), ui.dp(10), ui.dp(8))
            background = if (selected) ui.bg(0xFFECFDF5.toInt(), 12).apply { setStroke(ui.dp(2), ui.GREEN) }
            else ui.bg(Color.WHITE, 12, ui.LINE)
            setOnClickListener { Store.setSim(this@MainActivity, s.subId, s.slot); refresh() }
        }
        val top = ui.row(
            ui.label("SIM ${s.slot}", 13f, ui.NAVY, true).apply { layoutParams = LinearLayout.LayoutParams(0, ui.WRAP, 1f) },
            if (selected) ui.label("✓", 12f, ui.GREEN, true) else ui.label("", 12f, ui.GREEN)
        )
        box.addView(top)
        box.addView(ui.label(if (s.carrier.isEmpty()) "SIM ${s.slot}" else s.carrier, 12f, 0xFF475569.toInt()))
        val m = Sims.mask(s.number)
        if (m.isNotEmpty()) box.addView(ui.label(m, 11f, ui.MUTED))
        return ui.w(box, 4)
    }

    // ---- ko'rinishni yangilash ----
    private fun refresh() {
        val rows = Store.rows
        val n = rows.size
        val s = rows.count { it.status == 1 }
        val f = rows.count { it.status == 2 }
        val bad = rows.count { it.status == 3 }
        val q = rows.count { it.status == 0 }
        val valid = n - bad
        val pct = if (valid > 0) s * 100 / valid else 0
        val busy = SendService.running

        donut.vals = floatArrayOf(s.toFloat(), f.toFloat(), q.toFloat(), bad.toFloat())
        donut.center = "$pct%"
        donut.invalidate()

        val sp = SpannableStringBuilder("$s")
        val st = sp.length
        sp.append(" / $n")
        sp.setSpan(RelativeSizeSpan(0.55f), st, sp.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        sp.setSpan(ForegroundColorSpan(ui.SLATE), st, sp.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        heroBig.text = sp

        val chipColor = if (busy) ui.GREEN_L else if (n > 0 && q == 0) 0xFF60A5FA.toInt() else ui.SLATE
        heroChip.text = if (busy) "● Yuborilmoqda" else if (n > 0 && q == 0) "● Yakunlandi" else "● Tayyor"
        heroChip.setTextColor(chipColor)
        heroChip.background = ui.bg(ui.tint(chipColor), 20)
        val secs = q * Store.delaySec(this)
        heroEta.text = if (busy) (if (secs < 60) "Qolgan vaqt: ~$secs soniya" else "Qolgan vaqt: ~${(secs + 59) / 60} daqiqa") else if (q > 0) "Yuborishga tayyor: $q ta" else ""

        heroTvs[0].text = "$s"; heroTvs[1].text = "$f"; heroTvs[2].text = "$q"

        val hist = Store.history(this)
        val now = System.currentTimeMillis()
        val today0 = Store.dayStart(now)
        val todaySent = hist.filter { it.optLong("t") >= today0 }.sumOf { it.optInt("s") }
        val totalSent = hist.sumOf { it.optInt("s") }
        kpiTvs[0].text = "$n"
        kpiTvs[1].text = "$todaySent"
        kpiTvs[2].text = "$totalSent"
        kpiTvs[3].text = "$pct%"

        val vals = IntArray(7)
        val labs = Array(7) { "" }
        for (k in 0..6) {
            val d0 = today0 - (6 - k) * 86400000L
            vals[k] = hist.filter { it.optLong("t") >= d0 && it.optLong("t") < d0 + 86400000L }.sumOf { it.optInt("s") }
            val c = Calendar.getInstance(); c.timeInMillis = d0 + 12 * 3600000L
            labs[k] = dayNames[(c.get(Calendar.DAY_OF_WEEK) + 5) % 7]
        }
        bar7.vals = vals; bar7.labels = labs; bar7.invalidate()
        avgTv.text = "o'rtacha ${vals.sum() / 7} / kun"

        // SIM
        val sims = Sims.list(this)
        if (sims.isNotEmpty() && sims.none { it.subId == Store.simSub(this) }) Store.setSim(this, sims[0].subId, sims[0].slot)
        if (sims.size >= 2) {
            simCard.visibility = View.VISIBLE
            simRow.removeAllViews()
            for (x in sims) simRow.addView(simOption(x, x.subId == Store.simSub(this)))
        } else {
            simCard.visibility = View.GONE
        }
        val slot = if (sims.isNotEmpty()) Store.simSlot(this) else 0

        fileTv.text = if (n == 0) "Fayl tanlanmagan" else "${Store.fileName} · $n ta qator"
        btnSend.isEnabled = !busy
        btnSend.alpha = if (busy) 0.55f else 1f
        btnSend.text = if (busy) "Yuborilmoqda..." else if (slot > 0) "Hammasiga yuborish · SIM $slot" else "Hammasiga yuborish"
        runTv.text = if (busy) "Qolgan: $q ta. Ilovani yopsangiz ham yuborish davom etadi." else ""
        progBar.max = maxOf(n, 1)
        progBar.progress = s + f

        val sched = Store.schedAt(this)
        if (sched > now) {
            schedTv.text = Store.fmt(sched); schedTv.setTextColor(ui.GREEN)
            schedSimTv.text = if (slot > 0) "SIM $slot" else ""
            schedPanel.background = ui.bg(ui.tint(ui.GREEN_L), 10)
        } else {
            schedTv.text = "Rejalashtirilmagan"; schedTv.setTextColor(ui.MUTED)
            schedSimTv.text = ""
            schedPanel.background = ui.bg(ui.BG, 10)
        }

        // Mijozlar (qisqa)
        clientsBox.removeAllViews()
        clientsBox.addView(ui.row(
            ui.label("Mijozlar", 14f, ui.NAVY, true).apply { layoutParams = LinearLayout.LayoutParams(0, ui.WRAP, 1f) },
            ui.pill("$n", ui.BLUE)
        ))
        if (n == 0) {
            clientsBox.addView(ui.label("Hali fayl yuklanmagan", 13f, ui.MUTED).apply { setPadding(0, ui.dp(8), 0, 0) })
        } else {
            for ((i, r) in rows.take(3).withIndex()) {
                if (i > 0) clientsBox.addView(ui.divider())
                clientsBox.addView(ui.clientRow(0, r))
            }
            if (n > 3) clientsBox.addView(ui.seeAll("Hammasini ko'rish ($n) ›") { startActivity(Intent(this, ClientsActivity::class.java)) })
        }

        // Tarix (qisqa)
        histBox.removeAllViews()
        histBox.addView(ui.row(
            ui.label("Tarix", 14f, ui.NAVY, true).apply { layoutParams = LinearLayout.LayoutParams(0, ui.WRAP, 1f) },
            ui.pill("${hist.size} ta", ui.SLATE)
        ))
        if (hist.isEmpty()) {
            histBox.addView(ui.label("Hali yuborish bo'lmagan", 13f, ui.MUTED).apply { setPadding(0, ui.dp(8), 0, 0) })
        } else {
            for ((i, o) in hist.take(3).withIndex()) {
                if (i > 0) histBox.addView(ui.divider())
                histBox.addView(ui.histRow(o, true))
            }
            if (hist.size > 3) histBox.addView(ui.seeAll("Hammasini ko'rish (${hist.size}) ›") { startActivity(Intent(this, HistoryActivity::class.java)) })
        }
    }
}
