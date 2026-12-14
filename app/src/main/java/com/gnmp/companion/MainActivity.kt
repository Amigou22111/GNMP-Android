package com.gnmp.companion

import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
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
    private lateinit var installButton: Button

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id != downloadId) return
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            val query = DownloadManager.Query().setFilterById(id)
            var state = -1
            var reason = 0
            manager.query(query)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val s = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                    val r = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
                    if (s >= 0) state = cursor.getInt(s)
                    if (r >= 0) reason = cursor.getInt(r)
                }
            }
            if (state != DownloadManager.STATUS_SUCCESSFUL) {
                status.text = "Ошибка загрузки Winlator. Код Android: $reason"
                return
            }
            val uri = manager.getUriForDownloadedFile(id)
            if (uri == null) {
                status.text = "Загрузка завершилась, но APK не найден."
                return
            }
            status.text = "Проверяем загруженный APK…"
            if (!verifyApk(uri)) {
                manager.remove(id)
                status.text = "Проверка APK не пройдена. Файл удалён."
                return
            }
            downloadedApk = uri
            prefs.edit().putString("apk_uri", uri.toString()).apply()
            installButton.isEnabled = true
            status.text = "Эмулятор скачан и проверен. Нажми «УСТАНОВИТЬ ЭМУЛЯТОР»."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        downloadedApk = prefs.getString("apk_uri", null)?.let(Uri::parse)
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(downloadReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(downloadReceiver, filter)
        }
        downloadId = prefs.getLong("download_id", -1L)

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 40, 28, 28)
            setBackgroundColor(0xFF101116.toInt())
        }
        val title = TextView(this).apply {
            text = "GNMP"
            textSize = 32f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "ANDROID LAUNCHER"
            textSize = 12f
            letterSpacing = 0.18f
            setTextColor(0xFF9EA4B3.toInt())
            gravity = Gravity.CENTER
        }
        val device = TextView(this).apply {
            text = "Устройство: POCO X7 Pro • Dimensity 8400-Ultra • Mali-G720"
            textSize = 13f
            setTextColor(0xFFB8C0D0.toInt())
            setPadding(0, 24, 0, 12)
        }
        val explanation = TextView(this).apply {
            text = "Сначала скачай Windows-эмулятор. После проверки APK Android попросит подтвердить его установку. Для твоего Mali-G720 нельзя выбирать Turnip-драйвер: он предназначен для Adreno."
            textSize = 14f
            setTextColor(0xFFE2E5EC.toInt())
            setPadding(0, 8, 0, 18)
        }
        status = TextView(this).apply {
            text = if (downloadedApk != null) "APK эмулятора уже загружен." else "Эмулятор ещё не загружен."
            textSize = 13f
            setTextColor(0xFFB8C0D0.toInt())
            setPadding(0, 8, 0, 16)
        }
        val downloadButton = Button(this).apply {
            text = "СКАЧАТЬ WINDOWS-ЭМУЛЯТОР"
            setOnClickListener { downloadEmulator() }
        }
        installButton = Button(this).apply {
            text = "УСТАНОВИТЬ ЭМУЛЯТОР"
            isEnabled = downloadedApk != null
            setOnClickListener { installEmulator() }
        }
        val chooseButton = Button(this).apply {
            text = "ВЫБРАТЬ GNMP_Launcher_PC.exe"
            setOnClickListener { chooseExe() }
        }
        val launchButton = Button(this).apply {
            text = "ОТКРЫТЬ ИНСТРУКЦИЮ ПО ЗАПУСКУ EXE"
            setOnClickListener {
                Toast.makeText(this@MainActivity,
                    "После установки открой Winlator, создай контейнер с профилем Mali/VirGL, затем открой EXE через файловый менеджер Winlator.",
                    Toast.LENGTH_LONG).show()
            }
        }
        val note = TextView(this).apply {
            text = "Важно: приложение скачивает официальный APK Winlator 11.3.0 и проверяет SHA-256. Установка подтверждается системой Android. Совместимость GNMP и его сетевых компонентов не гарантируется."
            textSize = 12f
            setTextColor(0xFF858D9D.toInt())
            setPadding(0, 18, 0, 0)
        }
        listOf(title, subtitle, device, explanation, status, downloadButton, installButton, chooseButton, launchButton, note).forEach {
            page.addView(it, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        setContentView(page)
    }

    override fun onResume() {
        super.onResume()
        refreshDownloadState()
    }

    private fun refreshDownloadState() {
        if (downloadId <= 0) return
        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        manager.query(DownloadManager.Query().setFilterById(downloadId))?.use { cursor ->
            if (!cursor.moveToFirst()) return
            val stateIndex = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val reasonIndex = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
            val totalIndex = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val currentIndex = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val state = if (stateIndex >= 0) cursor.getInt(stateIndex) else -1
            val reason = if (reasonIndex >= 0) cursor.getInt(reasonIndex) else 0
            val total = if (totalIndex >= 0) cursor.getLong(totalIndex) else -1L
            val current = if (currentIndex >= 0) cursor.getLong(currentIndex) else 0L
            when (state) {
                DownloadManager.STATUS_PENDING -> status.text = "Загрузка ожидает начала…"
                DownloadManager.STATUS_RUNNING -> {
                    val percent = if (total > 0) current * 100 / total else 0
                    status.text = "Скачивание Winlator: $percent% (\${current / 1048576} МБ)"
                }
                DownloadManager.STATUS_PAUSED -> status.text = "Загрузка приостановлена. Код: $reason"
                DownloadManager.STATUS_FAILED -> status.text = "Ошибка системной загрузки. Код: $reason"
                DownloadManager.STATUS_SUCCESSFUL -> {
                    val uri = manager.getUriForDownloadedFile(downloadId)
                    if (uri != null && verifyApk(uri)) {
                        downloadedApk = uri
                        prefs.edit().putString("apk_uri", uri.toString()).apply()
                        installButton.isEnabled = true
                        status.text = "Winlator скачан и проверен. Можно устанавливать."
                    } else {
                        status.text = "APK не прошёл проверку SHA-256."
                    }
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
                .setDescription("Загрузка Windows-эмулятора для GNMP")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, "Winlator_11.3.apk")
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            downloadId = manager.enqueue(request)
            prefs.edit().putLong("download_id", downloadId).apply()
            status.text = "Загрузка добавлена в системный загрузчик. Она продолжится в фоне."
        } catch (e: Exception) {
            status.text = "Ошибка загрузки: ${e.message ?: "неизвестная ошибка"}"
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
            status.text = "Разреши установку приложений из GNMP, затем вернись сюда."
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        try {
            val install = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(install)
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

    @Deprecated("Use Activity Result APIs in a future revision")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickExe && resultCode == RESULT_OK) {
            selectedExe = data?.data
            Toast.makeText(this, if (selectedExe != null) "EXE выбран. Открой его из файлового менеджера Winlator." else "Файл не выбран.", Toast.LENGTH_LONG).show()
        }
    }
}
