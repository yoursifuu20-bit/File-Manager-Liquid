package com.zarchive.ios.editor

import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.Spannable
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.PopupMenu
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.zarchive.ios.R
import com.zarchive.ios.databinding.ActivityTextEditorBinding
import com.zarchive.ios.glass.LiquidGlassConfig
import com.zarchive.ios.glass.LiquidGlassHelper
import java.io.File
import java.nio.charset.Charset
import java.util.regex.Pattern

class TextEditorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTextEditorBinding
    private var currentFile: File? = null
    private var charsetName = "UTF-8"
    private var showLines = true
    private var wordWrap = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTextEditorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        LiquidGlassHelper.applySystemBarInsets(this, binding.editorRoot, binding.etCode)
        LiquidGlassHelper.applyLiquidBar(binding.editorToolbar, LiquidGlassConfig.load(this))

        val path = intent.getStringExtra("path") ?: intent.data?.path
        currentFile = path?.let { File(it) }
        binding.tvTitle.text = currentFile?.name ?: getString(R.string.app_text_editor_name)

        loadContent()

        binding.btnBack.setOnClickListener { finish() }
        binding.btnSave.setOnClickListener { saveContent() }
        binding.btnEditorMore.setOnClickListener { showMenu(it) }

        binding.etCode.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                updateLineNumbers()
                s?.let { highlightKeywords(it) }
            }
        })
    }

    private fun loadContent() {
        val f = currentFile ?: return
        runCatching {
            val text = f.readText(Charset.forName(charsetName))
            binding.etCode.setText(text)
            updateLineNumbers()
        }.onFailure { Toast.makeText(this, "Cannot read file: ${it.message}", Toast.LENGTH_SHORT).show() }
    }

    private fun saveContent() {
        val f = currentFile ?: return
        runCatching {
            f.writeText(binding.etCode.text.toString(), Charset.forName(charsetName))
            Toast.makeText(this, "File saved", Toast.LENGTH_SHORT).show()
        }.onFailure { Toast.makeText(this, "Save failed: ${it.message}", Toast.LENGTH_SHORT).show() }
    }

    private fun updateLineNumbers() {
        if (!showLines) {
            binding.tvLineNumbers.visibility = View.GONE
            return
        }
        binding.tvLineNumbers.visibility = View.VISIBLE
        val lines = binding.etCode.text.toString().count { it == '\n' } + 1
        binding.tvLineNumbers.text = (1..lines.coerceAtMost(5000)).joinToString("\n")
    }

    private fun highlightKeywords(editable: Editable) {
        if (editable.length > 25_000) return
        val old = editable.getSpans(0, editable.length, ForegroundColorSpan::class.java)
        old.forEach { editable.removeSpan(it) }
        val kw = Pattern.compile("\\b(fun|val|var|class|object|if|else|when|return|for|while|import|package|def|const|let|function|true|false|null)\\b")
        val m = kw.matcher(editable)
        while (m.find()) {
            editable.setSpan(ForegroundColorSpan(Color.parseColor("#38BDF8")), m.start(), m.end(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun showMenu(anchor: View) {
        val pm = PopupMenu(this, anchor)
        pm.menuInflater.inflate(R.menu.menu_text_editor, pm.menu)
        pm.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.ed_save -> saveContent()
                R.id.ed_lines -> { showLines = !showLines; updateLineNumbers() }
                R.id.ed_wrap -> { wordWrap = !wordWrap; item.isChecked = wordWrap; binding.etCode.setHorizontallyScrolling(!wordWrap) }
                R.id.ed_charset -> {
                    val sets = arrayOf("UTF-8", "UTF-16LE", "UTF-16BE", "ISO-8859-1", "ISO-8859-5", "KOI8-R")
                    AlertDialog.Builder(this).setTitle("Charset").setItems(sets) { _, i ->
                        charsetName = sets[i]
                        loadContent()
                    }.show()
                }
            }
            true
        }
        pm.show()
    }
}
