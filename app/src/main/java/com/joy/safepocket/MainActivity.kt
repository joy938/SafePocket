package com.joy.safepocket

import android.app.Activity
import android.app.AlertDialog
import android.app.KeyguardManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.Spinner
import android.widget.ArrayAdapter
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {

    companion object {
        private const val REQ_AUTH = 501
    }

    private var unlocked = false
    private val allItems = ArrayList<VaultItem>()
    private val shownItems = ArrayList<VaultItem>()

    private lateinit var lockOverlay: LinearLayout
    private lateinit var searchBox: EditText
    private lateinit var tvCount: TextView
    private lateinit var listView: ListView
    private val adapter = VaultAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        promptDeviceLock()
    }

    private fun promptDeviceLock() {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (!km.isDeviceSecure) {
            onUnlocked()
            return
        }
        @Suppress("DEPRECATION")
        val intent = km.createConfirmDeviceCredentialIntent(
            "SafePocket আনলক",
            "তথ্য দেখতে ফোনের পিন বা ফিঙ্গারপ্রিন্ট দিন"
        )
        if (intent != null) {
            startActivityForResult(intent, REQ_AUTH)
        } else {
            onUnlocked()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_AUTH) {
            if (resultCode == RESULT_OK) {
                onUnlocked()
            } else {
                Toast.makeText(this, "ভল্ট আনলক করা হয়নি", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun onUnlocked() {
        unlocked = true
        lockOverlay.visibility = View.GONE
        allItems.clear()
        allItems.addAll(VaultStore.load(this))
        applyFilter()
    }

    private fun applyFilter() {
        val q = searchBox.text.toString().trim().lowercase(Locale.getDefault())
        shownItems.clear()
        for (item in allItems) {
            if (q.isEmpty() || item.title.lowercase(Locale.getDefault()).contains(q) ||
                item.category.lowercase(Locale.getDefault()).contains(q) ||
                item.value.lowercase(Locale.getDefault()).contains(q)
            ) {
                shownItems.add(item)
            }
        }
        shownItems.sortByDescending { it.updated }
        tvCount.text = "${allItems.size} টি আইটেম"
        adapter.notifyDataSetChanged()
    }

    private fun showAddEditDialog(existing: VaultItem?) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(4))
        }
        val categories = arrayOf("লিংক", "পাসওয়ার্ড", "কোড / নোট")
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, categories)
            if (existing != null) {
                val idx = categories.indexOf(existing.category)
                if (idx >= 0) setSelection(idx)
            }
        }
        val etTitle = EditText(this).apply {
            hint = "শিরোনাম (যেমন: আমার GitHub)"
            setText(existing?.title ?: "")
        }
        val etVal = EditText(this).apply {
            hint = "লিংক, পাসওয়ার্ড বা নোট লিখুন"
            setText(existing?.value ?: "")
            minLines = 2
        }

        box.addView(spinner)
        box.addView(etTitle)
        box.addView(etVal)

        val dlg = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "নতুন তথ্য যোগ করুন" else "তথ্য পরিবর্তন করুন")
            .setView(box)
            .setPositiveButton("সেভ") { _, _ ->
                val t = etTitle.text.toString().trim()
                val v = etVal.text.toString().trim()
                if (t.isEmpty() || v.isEmpty()) {
                    Toast.makeText(this, "শিরোনাম ও তথ্য দুটোই লিখুন", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val cat = spinner.selectedItem.toString()
                if (existing == null) {
                    allItems.add(VaultItem(System.currentTimeMillis(), t, cat, v, System.currentTimeMillis()))
                } else {
                    existing.title = t
                    existing.category = cat
                    existing.value = v
                    existing.updated = System.currentTimeMillis()
                }
                VaultStore.save(this, allItems)
                applyFilter()
            }
            .setNegativeButton("বাতিল", null)

        if (existing != null) {
            dlg.setNeutralButton("মুছুন") { _, _ ->
                allItems.removeAll { it.id == existing.id }
                VaultStore.save(this, allItems)
                applyFilter()
            }
        }
        dlg.show()
    }

    private fun buildUi() {
        val frame = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0F172A"))
        }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(30), dp(16), dp(10))
        }

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(
            makeText("🔐 SafePocket", 22f, "#F8FAFC", bold = true),
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        tvCount = makeText("0 টি আইটেম", 12f, "#94A3B8")
        head.addView(tvCount)
        col.addView(head)

        searchBox = EditText(this).apply {
            hint = "লিংক বা নোট খুঁজুন..."
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.parseColor("#F1F5F9"))
            textSize = 14f
            setSingleLine(true)
            background = roundBg("#1E293B", 14, "#334155")
            setPadding(dp(14), dp(10), dp(14), dp(10))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) { applyFilter() }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        col.addView(searchBox, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        val tvEmpty = makeText("কোনো সেভ করা তথ্য নেই\nনিচের + বাটনে চাপ দিয়ে যোগ করুন", 14f, "#64748B").apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(40), 0, dp(40))
        }
        listView = ListView(this).apply {
            divider = null
            selector = ColorDrawable(Color.TRANSPARENT)
            clipToPadding = false
            setPadding(0, dp(12), 0, dp(90))
            adapter = this@MainActivity.adapter
            emptyView = tvEmpty
            setOnItemClickListener { _, _, pos, _ ->
                showAddEditDialog(shownItems[pos])
            }
        }
        col.addView(listView, LinearLayout.LayoutParams(-1, 0, 1f))
        col.addView(tvEmpty)
        frame.addView(col, FrameLayout.LayoutParams(-1, -1))

        val fab = Button(this).apply {
            text = "+"
            textSize = 28f
            setTextColor(Color.parseColor("#0F172A"))
            background = roundBg("#A5B4FC", 32)
            setOnClickListener { showAddEditDialog(null) }
        }
        val fp = FrameLayout.LayoutParams(dp(60), dp(60), Gravity.BOTTOM or Gravity.END).apply {
            setMargins(0, 0, dp(20), dp(24))
        }
        frame.addView(fab, fp)

        // Lock overlay until device PIN/Fingerprint succeeds
        lockOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0F172A"))
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }
        lockOverlay.addView(makeText("🔐 ভল্ট লক করা আছে", 20f, "#F8FAFC", bold = true))
        val unlockBtn = Button(this).apply {
            text = "আনলক করুন"
            textSize = 15f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = roundBg("#4F46E5", 14)
            setPadding(dp(24), dp(12), dp(24), dp(12))
            setOnClickListener { promptDeviceLock() }
        }
        lockOverlay.addView(unlockBtn, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(18) })
        frame.addView(lockOverlay, FrameLayout.LayoutParams(-1, -1))

        setContentView(frame)
    }

    private fun copyText(txt: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("SafePocket", txt))
        Toast.makeText(this, "কপি হয়েছে!", Toast.LENGTH_SHORT).show()
    }

    private fun makeText(txt: String, size: Float, colorHex: String, bold: Boolean = false): TextView {
        return TextView(this).apply {
            text = txt
            textSize = size
            setTextColor(Color.parseColor(colorHex))
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }
    }

    private fun roundBg(colorHex: String, radiusDp: Int, strokeHex: String? = null): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(colorHex))
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeHex != null) setStroke(dp(1), Color.parseColor(strokeHex))
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    private inner class VaultAdapter : BaseAdapter() {
        override fun getCount(): Int = shownItems.size
        override fun getItem(position: Int): Any = shownItems[position]
        override fun getItemId(position: Int): Long = shownItems[position].id

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val item = shownItems[position]
            val wrap = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, 0, 0, dp(10))
            }
            val card = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = roundBg("#1E293B", 14, "#334155")
            }

            val topRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            topRow.addView(
                makeText(item.title, 15f, "#F8FAFC", bold = true).apply {
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                },
                LinearLayout.LayoutParams(0, -2, 1f)
            )
            topRow.addView(makeText(item.category, 11f, "#A5B4FC"))
            card.addView(topRow)

            val valPreview = if (item.category == "পাসওয়ার্ড") "••••••••" else item.value
            card.addView(
                makeText(valPreview, 13f, "#94A3B8").apply {
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                },
                LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) }
            )

            val btnRow = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(8), 0, 0)
            }
            val copyBtn = Button(this@MainActivity).apply {
                text = "কপি"
                textSize = 12f
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = roundBg("#334155", 10)
                minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
                setPadding(dp(12), dp(6), dp(12), dp(6))
                setOnClickListener { copyText(item.value) }
            }
            btnRow.addView(copyBtn)

            if (item.value.startsWith("http://") || item.value.startsWith("https://")) {
                val openBtn = Button(this@MainActivity).apply {
                    text = "খুলুন"
                    textSize = 12f
                    isAllCaps = false
                    setTextColor(Color.WHITE)
                    background = roundBg("#4F46E5", 10)
                    minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
                    setPadding(dp(12), dp(6), dp(12), dp(6))
                    setOnClickListener {
                        try {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.value)))
                        } catch (_: Exception) {
                        }
                    }
                }
                btnRow.addView(openBtn, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) })
            }

            card.addView(btnRow)
            wrap.addView(card)
            return wrap
        }
    }
}
