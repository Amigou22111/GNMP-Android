package com.gnmp.companion

import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContentValues
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.security.MessageDigest

class MainActivity : Activity() {
    private val pickExe = 1001
    private val winlatorUrl = "https://github.com/brunodev85/winlator/releases/download/v11.3.0/Winlator_11.3.apk"
    private val expectedSha256 = "5593adf02d807874fed7a734bdc90b9bbbdd85aae1f4403c38369f17799630dc"
    private val prefs by lazy { getSharedPreferences("gnmp_setup", MODE_PRIVATE) }
    private var selectedExe: Uri? = null
    private var downloadedApk: Uri? = null
    private var downloadId: Long = -1L
    private lateinit var status: TextView
    private lateinit var fileStatus: TextView
    private lateinit var installButton: Button
    private lateinit var openWinlatorButton: Button

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id != downloadId) return
            refreshDownloadState()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        downloadedApk = prefs.getString("apk_uri", null)?.let(Uri::parse)?.takeIf { verifyApk(it) }
        if (downloadedApk == null) prefs.edit().remove("apk_uri").apply()
        selectedExe = prefs.getString("exe_uri", null)?.let(Uri::parse)
        downloadId = prefs.getLong("download_id", -1L)

        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(downloadReceiver, filter, Context.RECEIVER_EXPORTED)
        else {
            @Suppress("DEPRECATION")
            registerReceiver(downloadReceiver, filter)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF0B0C12.toInt())
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(28))
        }
        scroll.addView(page)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val brand = TextView(this).apply {
            text = "GNMP"
            textSize = 34f
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            setTextColor(0xFFFFFFFF.toInt())
            letterSpacing = 0.06f
        }
        page.addView(brand)
        val sub = text("ANDROID COMPANION  •  BY SWIFT", 11f, 0xFFB79CFF.toInt(), true)
        sub.setPadding(0, dp(3), 0, dp(22))
        page.addView(sub)

        page.addView(sectionTitle("БЫСТРЫЙ СТАРТ"))
        page.addView(infoCard(
            "Как это работает",
            "GNMP — Windows-программа. На Android ей нужна совместимая среда запуска. Это приложение поможет установить Winlator и подготовить файл EXE, но не заменяет сам эмулятор."
        ))

        page.addView(sectionTitle("1. УСТАНОВКА ЭМУЛЯТОРА"))
        page.addView(infoCard(
            "Winlator 11.3.0",
            "Загружаем APK из официального GitHub-релиза и проверяем контрольную сумму SHA-256 перед установкой."
        ))
        val downloadButton = actionButton("СКАЧАТЬ WINLATOR", 0xFF7655E8.toInt()) { downloadEmulator() }
        page.addView(downloadButton, matchWrap())
        installButton = actionButton("УСТАНОВИТЬ WINLATOR", 0xFF29243B.toInt()) { installEmulator() }
        installButton.isEnabled = downloadedApk != null
        page.addView(installButton, spaced())
        status = text(
            if (downloadedApk != null) "APK найден и SHA-256 подтверждён. Можно устанавливать." else "APK не найден или не прошёл проверку. Скачай его заново.",
            13f, 0xFFC5C8D4.toInt(), false
        )
        status.setPadding(dp(4), dp(12), dp(4), dp(8))
        page.addView(status)

        page.addView(sectionTitle("2. ФАЙЛ GNMP"))
        page.addView(infoCard(
            "Выбери EXE-файл",
            "Выбери GNMP_Launcher_PC.exe. Затем скопируй его в общую папку Android — Winlator увидит его на диске D: → Download → GNMP."
        ))
        val choose = actionButton("ВЫБРАТЬ EXE", 0xFF29243B.toInt()) { chooseExe() }
        page.addView(choose, matchWrap())
        fileStatus = text(selectedExe?.lastPathSegment?.let { "Выбран файл: $it" } ?: "Файл пока не выбран.", 13f, 0xFFB9BDCA.toInt(), false)
        fileStatus.setPadding(dp(4), dp(10), dp(4), dp(4))
        page.addView(fileStatus)
        val copyExeButton = actionButton("КОПИРОВАТЬ EXE В DOWNLOADS", 0xFF29243B.toInt()) { copyExeForWinlator() }
        page.addView(copyExeButton, spaced())

        page.addView(sectionTitle("3. ЗАПУСК"))
        page.addView(infoCard(
            "Открой Winlator",
            "После установки открой Winlator и дождись первичной настройки. Создай контейнер. EXE, скопированный кнопкой выше, ищи по пути D:\\Download\\GNMP\\GNMP_Launcher_PC.exe. Если имя файла другое — используй фактическое имя из блока «Файл GNMP»."
        ))
        openWinlatorButton = actionButton("ОТКРЫТЬ WINLATOR", 0xFF7655E8.toInt()) { openWinlator() }
        page.addView(openWinlatorButton, matchWrap())
        val note = text(
            "Важно: совместимость GNMP, Unity и сетевых компонентов на Android не гарантируется. Turnip рассчитан на GPU Adreno; на Mali оставь автоматически выбранный совместимый драйвер.",
            12f, 0xFF858A9B.toInt(), false
        )
        note.setPadding(dp(4), dp(18), dp(4), dp(10))
        page.addView(note)
        val footer = text("GNMP ANDROID  •  AUTHOR: SWIFT  •  v0.2.1", 10f, 0xFF666B7B.toInt(), true)
        footer.gravity = Gravity.CENTER
        footer.setPadding(0, dp(22), 0, dp(4))
        page.addView(footer)

        setContentView(root)
        refreshInstalledState()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2)
    private fun spaced() = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) }

    private fun text(value: String, size: Float, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setLineSpacing(dp(3).toFloat(), 1f)
        }

    private fun sectionTitle(value: String): TextView = text(value, 11f, 0xFF9C86E8.toInt(), true).apply {
        setPadding(dp(3), dp(22), dp(3), dp(9))
        letterSpacing = 0.09f
    }

    private fun infoCard(heading: String, body: String): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = GradientDrawable().apply {
                setColor(0xFF171923.toInt())
                cornerRadius = dp(17).toFloat()
                setStroke(dp(1), 0xFF292C39.toInt())
            }
        }
        card.addView(text(heading, 16f, 0xFFFFFFFF.toInt(), true))
        card.addView(text(body, 13f, 0xFFB9BECC.toInt(), false).apply { setPadding(0, dp(7), 0, 0) })
        return card
    }

    private fun actionButton(label: String, color: Int, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 12f
            letterSpacing = 0.04f
            isAllCaps = false
            setTextColor(0xFFFFFFFF.toInt())
            background = GradientDrawable().apply {
                setColor(color)
                cornerRadius = dp(13).toFloat()
            }
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { action() }
        }

    override fun onResume() {
        super.onResume()
        refreshInstalledState()
        refreshDownloadState()
    }

    private fun refreshInstalledState() {
        val installed = packageManager.getLaunchIntentForPackage("com.winlator") != null
        if (::openWinlatorButton.isInitialized) {
            openWinlatorButton.isEnabled = installed
            openWinlatorButton.alpha = if (installed) 1f else 0.55f
        }
    }

    private fun refreshDownloadState() {
        if (downloadId <= 0 || !::status.isInitialized) return
        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        manager.query(DownloadManager.Query().setFilterById(downloadId))?.use { cursor ->
            if (!cursor.moveToFirst()) return
            val si = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val ri = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
            val ti = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val ci = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val state = if (si >= 0) cursor.getInt(si) else -1
            val reason = if (ri >= 0) cursor.getInt(ri) else 0
            val total = if (ti >= 0) cursor.getLong(ti) else -1L
            val current = if (ci >= 0) cursor.getLong(ci) else 0L
            when (state) {
                DownloadManager.STATUS_PENDING -> status.text = "Загрузка ожидает начала…"
                DownloadManager.STATUS_RUNNING -> {
                    val percent = if (total > 0) current * 100 / total else 0
                    status.text = "Загрузка Winlator: $percent% • ${current / 1048576} МБ"
                }
                DownloadManager.STATUS_PAUSED -> status.text = "Загрузка приостановлена. Код: $reason"
                DownloadManager.STATUS_FAILED -> status.text = "Ошибка системной загрузки. Код: $reason"
                DownloadManager.STATUS_SUCCESSFUL -> {
                    val uri = manager.getUriForDownloadedFile(downloadId)
                    if (uri != null && verifyApk(uri)) {
                        downloadedApk = uri
                        prefs.edit().putString("apk_uri", uri.toString()).apply()
                        installButton.isEnabled = true
                        status.text = "Winlator скачан и SHA-256 совпадает. Файл: Загрузки/GNMP/Winlator_11.3.apk. Нажми «Установить Winlator»."
                    } else status.text = "Загрузка отмечена завершённой, но APK не найден или SHA-256 не совпадает. Удали файл Загрузки/GNMP/Winlator_11.3.apk и скачай заново."
                }
            }
        }
    }

    override fun onDestroy() {
        try { unregisterReceiver(downloadReceiver) } catch (_: IllegalArgumentException) { }
        super.onDestroy()
    }

    private fun downloadEmulator() {
        try {
            val request = DownloadManager.Request(Uri.parse(winlatorUrl))
                .setTitle("Winlator 11.3.0")
                .setDescription("Загрузка Windows-среды для GNMP")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "GNMP/Winlator_11.3.apk")
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            if (downloadId > 0) manager.remove(downloadId)
            downloadId = manager.enqueue(request)
            prefs.edit().putLong("download_id", downloadId).apply()
            downloadedApk = null
            prefs.edit().remove("apk_uri").apply()
            installButton.isEnabled = false
            status.text = "Загрузка добавлена. APK появится в Загрузки/GNMP после завершения."
        } catch (e: Exception) {
            status.text = "Не удалось начать загрузку: ${e.message ?: "неизвестная ошибка"}"
        }
    }

    private fun verifyApk(uri: Uri): Boolean {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            } ?: return false
            digest.digest().joinToString("") { "%02x".format(it) } == expectedSha256
        } catch (_: Exception) { false }
    }

    private fun installEmulator() {
        val uri = downloadedApk ?: return
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            status.text = "Разреши установку APK для GNMP Launcher и вернись сюда."
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        } catch (e: Exception) {
            status.text = "Не удалось открыть установщик: ${e.message ?: "ошибка"}"
        }
    }

    private fun chooseExe() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, pickExe)
    }

    private fun openWinlator() {
        val launch = packageManager.getLaunchIntentForPackage("com.winlator")
        if (launch != null) startActivity(launch)
        else Toast.makeText(this, "Сначала установи Winlator.", Toast.LENGTH_SHORT).show()
    }

    @Deprecated("Use Activity Result APIs in a future revision")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickExe && resultCode == RESULT_OK) {
            selectedExe = data?.data
            selectedExe?.let { uri ->
                try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
                prefs.edit().putString("exe_uri", uri.toString()).apply()
            }
            fileStatus.text = selectedExe?.let { "Выбран файл: " + displayName(it) } ?: "Файл пока не выбран."
        }
    }

    private fun displayName(uri: Uri): String {
        var name = uri.lastPathSegment ?: "GNMP_Launcher_PC.exe"
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) name = c.getString(0) ?: name
        }
        return name.substringAfterLast("/")
    }

    private fun copyExeForWinlator() {
        val source = selectedExe
        if (source == null) {
            Toast.makeText(this, "Сначала выбери EXE-файл.", Toast.LENGTH_SHORT).show()
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            Toast.makeText(this, "Копирование в общую папку поддерживается на Android 10 и новее.", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val name = displayName(source).ifBlank { "GNMP_Launcher_PC.exe" }
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "application/vnd.microsoft.portable-executable")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/GNMP")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val destination = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Android не создал файл в Загрузках")
            try {
                val input = contentResolver.openInputStream(source) ?: throw IllegalStateException("Не удалось прочитать EXE")
                val output = contentResolver.openOutputStream(destination, "w") ?: throw IllegalStateException("Не удалось записать EXE")
                input.use { src -> output.use { dst -> src.copyTo(dst) } }
                val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                contentResolver.update(destination, done, null, null)
                fileStatus.text = "EXE готов: Загрузки/GNMP/" + name + "  •  В Winlator: D:\\Download\\GNMP\\" + name
                Toast.makeText(this, "EXE скопирован: D:\\Download\\GNMP\\" + name, Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                contentResolver.delete(destination, null, null)
                throw e
            }
        } catch (e: Exception) {
            fileStatus.text = "Не удалось скопировать EXE: " + (e.message ?: "ошибка доступа")
        }
    }
}