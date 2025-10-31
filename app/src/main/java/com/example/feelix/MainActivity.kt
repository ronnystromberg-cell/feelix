package com.example.feelix

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.feelix.ui.theme.FeelixTheme

class MainActivity : ComponentActivity() {

    private val CHANNEL_ID = "file_downloads"
    private val NOTIFICATION_ID = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNotificationChannel()
        requestNotificationPermission()
        setContent {
            FeelixTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val firebaseUrl = "https://studio--studio-6478231204-89434.us-central1.hosted.app/"
                    WebAppScreen(
                        url = firebaseUrl,
                        modifier = Modifier
                            .padding(innerPadding)
                            .fillMaxSize()
                    )
                }
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = Manifest.permission.POST_NOTIFICATIONS
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}
                permissionLauncher.launch(permission)
            }
        }
    }

    // THIS FUNCTION IS WHERE THE CHANGE IS
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "File Downloads"
            val descriptionText = "Notifications for file export status"
            // THIS IS THE CHANGE: Use IMPORTANCE_DEFAULT to include sound.
            // IMPORTANCE_HIGH would make it a "heads-up" notification.
            // IMPORTANCE_LOW would have no sound.
            // IMPORTANCE_DEFAULT is the standard choice.
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    // Your other functions are correct and do not need changes.
    fun showDownloadCompleteNotification(fileName: String) {
        runOnUiThread {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return@runOnUiThread
            }
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            val pendingIntent: PendingIntent = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)

            val builder = NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_feelix) // Your custom icon
                .setContentTitle("Download Complete")
                .setContentText("$fileName has been saved to your Downloads folder.")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)

            with(NotificationManagerCompat.from(this)) {
                notify(NOTIFICATION_ID + 1, builder.build())
            }
        }
    }

    fun scheduleReminderFromUrl(uri: Uri) {
        runOnUiThread {
            val title = uri.getQueryParameter("title") ?: "Reminder"
            val message = uri.getQueryParameter("message") ?: "Time for your journal entry."
            val timeInMillis = uri.getQueryParameter("time")?.toLongOrNull() ?: System.currentTimeMillis()

            val intent = Intent(this, NotificationReceiver::class.java).apply {
                putExtra("EXTRA_TITLE", title)
                putExtra("EXTRA_MESSAGE", message)
            }

            val pendingIntent = PendingIntent.getBroadcast(
                this,
                NOTIFICATION_ID,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager

            val canSchedule = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }

            if (canSchedule) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    timeInMillis,
                    pendingIntent
                )
                Toast.makeText(this, "Reminder set!", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "Permission needed to set reminders.", Toast.LENGTH_LONG).show()
                val settingsIntent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                startActivity(settingsIntent)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Composable
    fun WebAppScreen(url: String, modifier: Modifier = Modifier) {
        var filePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

        val fileChooserLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            filePathCallback?.onReceiveValue(uris)
            filePathCallback = null
        }

        AndroidView(
            modifier = modifier,
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                            val uri = Uri.parse(url)
                            if (uri.scheme == "feelix-app") {
                                when (uri.host) {
                                    "scheduler" -> (context as? MainActivity)?.scheduleReminderFromUrl(uri)
                                }
                                return true
                            }
                            return false
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onShowFileChooser(
                            webView: WebView?,
                            callback: ValueCallback<Array<Uri>>?,
                            fileChooserParams: FileChooserParams?
                        ): Boolean {
                            filePathCallback = callback
                            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                                addCategory(Intent.CATEGORY_OPENABLE)
                                type = "*/*"
                            }
                            try {
                                fileChooserLauncher.launch(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Cannot open file chooser", Toast.LENGTH_LONG).show()
                            }
                            return true
                        }
                    }
                    addJavascriptInterface(WebAppInterface(context), "Android")
                    loadUrl(url)
                }
            }
        )
    }
}
