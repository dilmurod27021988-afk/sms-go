package uz.polissms

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.telephony.SmsManager
import android.text.InputType
import android.util.Xml
import android.view.WindowManager
import android.widget.*
import org.xmlpull.v1.XmlPullParser
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipInputStream

// status: 0 navbatda, 1 yuborildi, 2 xato, 3 noto'g'ri qator
class Row(val name: String, val phone: String, val text: String, var status: Int)

class MainActivity : Activity() {
    private var rows = listOf<Row>()
    @Volatile private var running = false
    private lateinit var info: TextView
    private lateinit var stats: TextView
    private lateinit var logv: TextView
    private lateinit var bar: ProgressBar
    private lateinit var delay: EditText
    private lateinit var btnSend: Button
    private val ACTION = "uz.polissms.SENT"
    private val prefs by lazy { getSharedPreferences("p", MODE_PRIVATE) }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val idx = i.getIntExtra("i", -1)
            if (idx in rows.indices) {
                rows[idx].status = if (resultCode == Activity.RESULT_OK) 1 else 2
                runOnUiThread { refresh() }
            }
        }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 60, 40, 40)
        }
        fun tv(t: String, sz: Float = 16f) = TextView(this).apply { text = t; textSize = sz; setPadding(0, 12, 0, 12) }

        root.addView(tv("Polis SMS", 24f))
        root.addView(Button(this).apply {
            text = "1. Excel (.xlsx) faylni tanlash"
            setOnClickListener {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1)
            }
        })
        info = tv("Fayl tanlanmagan"); root.addView(info)
        root.addView(tv("2. Har bir SMS orasidagi pauza (soniya)"))
        delay = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER; setText("3") }
        root.addView(delay)
        btnSend = Button(this).apply {
            text = "3. HAMMASIGA YUBORISH"
            setOnClickListener {
                if (rows.none { it.status == 0 || it.status == 2 }) { toast("Yuboriladigan qator yo'q"); return@setOnClickListener }
                if (checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED)
                    requestPermissions(arrayOf(Manifest.permission.SEND_SMS), 2)
                else confirmStart()
            }
        }
        root.addView(btnSend)
        root.addView(Button(this).apply { text = "To'xtatish"; setOnClickListener { running = false } })
        bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal); root.addView(bar)
        stats = tv("", 18f); root.addView(stats)
        root.addView(tv("Tarix", 18f))
        logv = tv(""); root.addView(logv)
        setContentView(ScrollView(this).apply { addView(root) })

        val f = IntentFilter(ACTION)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(receiver, f)
        showLog(); refresh()
    }

    override fun onDestroy() { super.onDestroy(); unregisterReceiver(receiver) }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, g: IntArray) {
        if (rc == 2 && g.isNotEmpty() && g[0] == PackageManager.PERMISSION_GRANTED) confirmStart()
        else toast("SMS yuborish ruxsati berilmadi")
    }

    override fun onActivityResult(rc: Int, res: Int, d: Intent?) {
        super.onActivityResult(rc, res, d)
        if (rc == 1 && res == RESULT_OK && d?.data != null) {
            try {
                rows = readXlsx(d.data!!)
                info.text = "Yuklandi: ${rows.size} ta qator"
            } catch (e: Exception) {
                toast("Faylni o'qib bo'lmadi. .xlsx formatda saqlang.")
            }
            refresh()
        }
    }

    private fun confirmStart() {
        val n = rows.count { it.status == 0 || it.status == 2 }
        AlertDialog.Builder(this).setMessage("$n ta SMS yuboriladi. Davom etasizmi?")
            .setPositiveButton("Ha") { _, _ -> start() }.setNegativeButton("Yo'q", null).show()
    }

    private fun start() {
        val gap = (delay.text.toString().toLongOrNull() ?: 3L).coerceAtLeast(1L) * 1000
        running = true
        btnSend.isEnabled = false
        Thread {
            val sm = if (Build.VERSION.SDK_INT >= 31) getSystemService(SmsManager::class.java)
            else @Suppress("DEPRECATION") SmsManager.getDefault()
            for ((i, r) in rows.withIndex()) {
                if (!running) break
                if (r.status == 1 || r.status == 3) continue
                try {
                    val parts = sm.divideMessage(r.text)
                    val pi = PendingIntent.getBroadcast(
                        this, i, Intent(ACTION).setPackage(packageName).putExtra("i", i),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    val sents = ArrayList<PendingIntent?>()
                    for (k in parts.indices) sents.add(if (k == parts.size - 1) pi else null)
                    sm.sendMultipartTextMessage(r.phone, null, parts, sents, null)
                } catch (e: Exception) { r.status = 2 }
                runOnUiThread { refresh() }
                Thread.sleep(gap)
            }
            Thread.sleep(4000)
            running = false
            saveLog()
            runOnUiThread { btnSend.isEnabled = true; refresh(); showLog() }
        }.start()
    }

    private fun refresh() {
        val n = rows.size
        val s = rows.count { it.status == 1 }
        val f = rows.count { it.status == 2 }
        val bad = rows.count { it.status == 3 }
        val q = rows.count { it.status == 0 }
        stats.text = "Jami: $n\nYuborildi: $s\nXato: $f\nNoto'g'ri qator: $bad\nNavbatda: $q"
        bar.max = maxOf(n, 1)
        bar.progress = s + f
    }

    private fun saveLog() {
        val s = rows.count { it.status == 1 }
        val f = rows.count { it.status == 2 }
        val failed = rows.filter { it.status == 2 }.take(5).joinToString { it.name }
        val line = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date()) +
            " | jami ${rows.size}, yuborildi $s, xato $f" + (if (f > 0) " ($failed)" else "")
        val old = prefs.getString("log", "") ?: ""
        val all = (listOf(line) + old.split("\n").filter { it.isNotBlank() }).take(20)
        prefs.edit().putString("log", all.joinToString("\n")).apply()
    }

    private fun showLog() { logv.text = prefs.getString("log", "") ?: "" }

    // ---- Excel (.xlsx) o'qish ----
    private fun phone(raw: String): String {
        var s = raw.trim()
        if (s.contains('E') || s.contains('e')) s = try { BigDecimal(s).toPlainString() } catch (e: Exception) { s }
        s = s.removeSuffix(".0")
        var d = s.filter { it.isDigit() }
        if (d.length == 9) d = "998$d"
        return if (d.length == 12 && d.startsWith("998")) "+$d" else ""
    }

    private fun colIdx(ref: String): Int {
        var c = 0
        for (ch in ref) { if (ch.isLetter()) c = c * 26 + (ch.uppercaseChar() - 'A' + 1) else break }
        return c - 1
    }

    private fun readXlsx(uri: Uri): List<Row> {
        var sharedBytes: ByteArray? = null
        var sheetBytes: ByteArray? = null
        ZipInputStream(contentResolver.openInputStream(uri)).use { z ->
            var e = z.nextEntry
            while (e != null) {
                if (e.name == "xl/sharedStrings.xml") sharedBytes = z.readBytes()
                else if (e.name == "xl/worksheets/sheet1.xml") sheetBytes = z.readBytes()
                e = z.nextEntry
            }
        }
        val sb0 = sheetBytes ?: return emptyList()
        val shared = ArrayList<String>()
        sharedBytes?.let { bytes ->
            val p = Xml.newPullParser(); p.setInput(bytes.inputStream(), "UTF-8")
            var inT = false; val sb = StringBuilder(); var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                when (ev) {
                    XmlPullParser.START_TAG -> { if (p.name == "si") sb.setLength(0); if (p.name == "t") inT = true }
                    XmlPullParser.TEXT -> if (inT) sb.append(p.text)
                    XmlPullParser.END_TAG -> { if (p.name == "t") inT = false; if (p.name == "si") shared.add(sb.toString()) }
                }
                ev = p.next()
            }
        }
        val cells = TreeMap<Int, TreeMap<Int, String>>()
        val p = Xml.newPullParser(); p.setInput(sb0.inputStream(), "UTF-8")
        var rowN = 0; var col = 0; var type = ""; var inV = false; val sb = StringBuilder(); var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> when (p.name) {
                    "row" -> rowN = p.getAttributeValue(null, "r")?.toIntOrNull() ?: (rowN + 1)
                    "c" -> { col = colIdx(p.getAttributeValue(null, "r") ?: "A1"); type = p.getAttributeValue(null, "t") ?: ""; sb.setLength(0) }
                    "v", "t" -> inV = true
                }
                XmlPullParser.TEXT -> if (inV) sb.append(p.text)
                XmlPullParser.END_TAG -> when (p.name) {
                    "v", "t" -> inV = false
                    "c" -> {
                        val v = if (type == "s") shared.getOrElse(sb.toString().trim().toIntOrNull() ?: -1) { "" } else sb.toString()
                        cells.getOrPut(rowN) { TreeMap() }[col] = v
                    }
                }
            }
            ev = p.next()
        }
        val out = ArrayList<Row>()
        for ((rn, m) in cells) {
            if (rn == 1) continue
            val name = (m[0] ?: "").trim(); val ph = phone(m[1] ?: ""); val text = (m[2] ?: "").trim()
            if (name.isEmpty() && text.isEmpty() && (m[1] ?: "").isBlank()) continue
            out.add(Row(name, ph, text, if (ph.isNotEmpty() && text.isNotEmpty()) 0 else 3))
        }
        return out
    }
}
