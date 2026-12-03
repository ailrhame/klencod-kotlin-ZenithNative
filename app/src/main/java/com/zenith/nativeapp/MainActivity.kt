package com.zenith.nativeapp

import android.Manifest
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.launch
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.lifecycleScope
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.zenith.nativeapp.ui.ZenithApp
import com.zenith.nativeapp.ui.ZenithViewModel
import com.zenith.nativeapp.ui.theme.ZenithTheme
import com.zenith.nativeapp.util.ProfileCardRenderer
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var speechReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        createNotificationChannel()

        setContent {
            val vm: ZenithViewModel = viewModel()
            val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri != null) handleImport(uri, vm)
            }
            val backupLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json")
            ) { uri: Uri? ->
                if (uri != null) {
                    lifecycleScope.launch {
                        runCatching { vm.exportBackup() }
                            .onSuccess { json -> contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) } }
                            .onFailure { Toast.makeText(this@MainActivity, "فشل التصدير: ${it.message}", Toast.LENGTH_LONG).show() }
                    }
                }
            }
            val profileCardLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("image/png")
            ) { uri ->
                if (uri != null) {
                    runCatching {
                        val bitmap = ProfileCardRenderer.render(vm.state.value)
                        contentResolver.openOutputStream(uri)?.use { output -> bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, output) }
                        bitmap.recycle()
                    }.onFailure { Toast.makeText(this@MainActivity, "فشل تصدير البطاقة: ${it.message}", Toast.LENGTH_LONG).show() }
                }
            }
            val unansweredExportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("text/plain")
            ) { uri ->
                if (uri != null) contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(vm.exportUnansweredText()) }
            }
            val statsExportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("text/plain")
            ) { uri ->
                if (uri != null) contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(vm.exportStatsText()) }
            }
            val backgroundLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                    vm.setBackgroundUri(uri.toString())
                    Toast.makeText(this@MainActivity, "تم تحديث خلفية المحادثة", Toast.LENGTH_SHORT).show()
                }
            }
            val voiceLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) { result ->
                val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                if (!spoken.isNullOrBlank()) vm.sendMessage(spoken)
            }

            val currentState by vm.state.collectAsState()
            ZenithTheme(themeName = currentState.theme, accentName = currentState.accent) {
                ZenithApp(
                    viewModel = vm,
                    onImportFile = { importLauncher.launch(arrayOf("text/plain", "application/pdf", "application/json")) },
                    onExportBackup = { backupLauncher.launch("zenith_v4_backup.json") },
                    onPickBackground = { backgroundLauncher.launch(arrayOf("image/*")) },
                    onVoiceInput = {
                        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 41)
                        } else launchSpeech { intent -> voiceLauncher.launch(intent) }
                    },
                    onSpeak = { text -> if (speechReady) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "zenith-${System.currentTimeMillis()}") },
                    onReminder = { showReminderDialog() },
                    onAutoDelete = { showAutoDeleteDialog() },
                    onExportUnanswered = { unansweredExportLauncher.launch("zenith_unanswered.txt") },
                    onExportStats = { statsExportLauncher.launch("zenith_stats.txt") },
                    onExportCard = { profileCardLauncher.launch("zenith_profile.png") }
                )
            }
        }
    }

    private fun handleImport(uri: Uri, vm: ZenithViewModel) {
        lifecycleScope.launch {
            runCatching {
                val name = queryDisplayName(uri) ?: "imported_file"
                val text = if (name.endsWith(".pdf", true) || contentResolver.getType(uri) == "application/pdf") {
                    contentResolver.openInputStream(uri)?.use { vm.extractPdf(it) }.orEmpty()
                } else contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                if (name.endsWith(".json", true)) vm.importBackup(text) else vm.importText(text, name)
            }.onSuccess { count -> Toast.makeText(this@MainActivity, "تم استيراد المحتوى", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(this@MainActivity, "تعذر قراءة الملف: ${it.message}", Toast.LENGTH_LONG).show() }
        }
    }

    private fun queryDisplayName(uri: Uri): String? = contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }

    private fun launchSpeech(launch: (Intent) -> Unit) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-IQ")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث الآن")
        }
        runCatching { launch(intent) }.onFailure { Toast.makeText(this, "التعرف الصوتي غير متاح على هذا الجهاز", Toast.LENGTH_LONG).show() }
    }

    private fun showReminderDialog() {
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 12, 48, 4) }
        val minutes = EditText(this).apply { hint = "المدة بالدقائق"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText("30") }
        val message = EditText(this).apply { hint = "نص التذكير"; setText("حان وقت العودة إلى ZENITH") }
        layout.addView(minutes); layout.addView(message)
        AlertDialog.Builder(this).setTitle("ضبط تذكير").setView(layout)
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("حفظ") { _, _ ->
                val delay = minutes.text.toString().toLongOrNull()?.coerceAtLeast(1L) ?: 30L
                if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 42)
                }
                scheduleReminder(delay, message.text.toString())
            }.show()
    }

    private fun scheduleReminder(minutes: Long, message: String) {
        val intent = Intent(this, ReminderReceiver::class.java).putExtra("message", message)
        val pending = PendingIntent.getBroadcast(this, 1001, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarm = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAt = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(minutes)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        else alarm.set(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        Toast.makeText(this, "تم ضبط التذكير بعد $minutes دقيقة", Toast.LENGTH_SHORT).show()
    }

    private fun showAutoDeleteDialog() {
        val input = EditText(this).apply { hint = "الساعات"; inputType = android.text.InputType.TYPE_CLASS_NUMBER; setText("24") }
        AlertDialog.Builder(this).setTitle("حذف المحادثة تلقائياً")
            .setMessage("سيتم حذف رسائل المحادثة بعد المدة المحددة. قاعدة المعرفة تبقى محفوظة.")
            .setView(input).setNegativeButton("إلغاء", null)
            .setPositiveButton("تفعيل") { _, _ ->
                val hours = input.text.toString().toLongOrNull()?.coerceAtLeast(1) ?: 24L
                val request = OneTimeWorkRequestBuilder<ClearMessagesWorker>()
                    .setInitialDelay(hours, TimeUnit.HOURS).build()
                WorkManager.getInstance(this).enqueueUniqueWork("zenith-auto-delete", ExistingWorkPolicy.REPLACE, request)
                Toast.makeText(this, "تم جدولة حذف المحادثة بعد $hours ساعة", Toast.LENGTH_SHORT).show()
            }.show()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel("zenith_reminders", "ZENITH reminders", NotificationManager.IMPORTANCE_DEFAULT)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onInit(status: Int) {
        speechReady = status == TextToSpeech.SUCCESS
        if (speechReady) tts?.language = Locale("ar")
    }

    override fun onDestroy() { tts?.stop(); tts?.shutdown(); super.onDestroy() }
}