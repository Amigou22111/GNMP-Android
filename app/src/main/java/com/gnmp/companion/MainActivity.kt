package com.gnmp.companion

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val pickExe = 1001
    private var selectedExe: Uri? = null
    private lateinit var fileLabel: TextView
    private lateinit var openButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 48, 28, 28)
            setBackgroundColor(0xFF101116.toInt())
        }
        val title = TextView(this).apply {
            text = "GNMP"
            textSize = 32f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "ANDROID COMPANION"
            textSize = 12f
            letterSpacing = 0.18f
            setTextColor(0xFF9EA4B3.toInt())
            gravity = Gravity.CENTER
        }
        val explanation = TextView(this).apply {
            text = "Это вспомогательное приложение. Оно передаёт выбранный EXE совместимому Windows-эмулятору, например Winlator. Сам Android не умеет запускать Windows EXE."
            textSize = 15f
            setTextColor(0xFFE2E5EC.toInt())
            setPadding(0, 32, 0, 24)
        }
        fileLabel = TextView(this).apply {
            text = "Файл не выбран"
            textSize = 14f
            setTextColor(0xFFB8C0D0.toInt())
            setPadding(0, 12, 0, 24)
        }
        val chooseButton = Button(this).apply {
            text = "ВЫБРАТЬ GNMP_Launcher_PC.exe"
            setOnClickListener { chooseExe() }
        }
        openButton = Button(this).apply {
            text = "ПЕРЕДАТЬ В WINDOWS-ЭМУЛЯТОР"
            isEnabled = false
            setOnClickListener { handOffExe() }
        }
        val note = TextView(this).apply {
            text = "Для запуска нужен отдельно установленный и настроенный Windows-эмулятор. Совместимость GNMP Launcher не гарантируется. Если передача не сработает, открой EXE из файлового менеджера Winlator."
            textSize = 12f
            setTextColor(0xFF858D9D.toInt())
            setPadding(0, 28, 0, 0)
        }
        listOf(title, subtitle, explanation, fileLabel, chooseButton, openButton, note).forEach {
            page.addView(it, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        setContentView(page)
    }

    private fun chooseExe() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, pickExe)
    }

    @Deprecated("Use Activity Result APIs in a future revision")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickExe && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            selectedExe = uri
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) { }
            fileLabel.text = "Выбран файл: ${uri.lastPathSegment ?: "EXE"}"
            openButton.isEnabled = true
        }
    }

    private fun handOffExe() {
        val uri = selectedExe ?: return
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/octet-stream")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(Intent.createChooser(viewIntent, "Открыть EXE через Windows-эмулятор"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this,
                "Совместимый Windows-эмулятор не найден. Установи и настрой Winlator, затем открой EXE из его файлового менеджера.",
                Toast.LENGTH_LONG).show()
        }
    }
}
