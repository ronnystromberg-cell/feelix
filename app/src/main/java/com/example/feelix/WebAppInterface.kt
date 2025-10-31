package com.example.feelix

import android.content.Context
import android.os.Environment
import android.util.Base64
import android.webkit.JavascriptInterface
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.app.NotificationManagerCompat
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class WebAppInterface(private val context: Context) {

    /**
     * Allows the web app to save a file to the device's Downloads folder.
     */
    @JavascriptInterface
    fun saveExportedFile(base64Data: String, fileName: String, mimeType: String) {
        try {
            val pureBase64 = base64Data.substring(base64Data.indexOf(",") + 1)
            val fileData = Base64.decode(pureBase64, Base64.DEFAULT)

            // Using the correct android.os.Environment class
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val file = File(downloadsDir, fileName)

            FileOutputStream(file).use { fos ->
                fos.write(fileData)
            }

            // Show a notification that the download is complete
            (context as? MainActivity)?.showDownloadCompleteNotification(fileName)

        } catch (e: IOException) {
            e.printStackTrace()
            (context as? ComponentActivity)?.runOnUiThread {
                Toast.makeText(context, "Failed to save file", Toast.LENGTH_LONG).show()
            }
        }
    }

    /**
     * Allows the web app to cancel a previously scheduled notification.
     */
    @JavascriptInterface
    fun cancelDailyReminder() {
        val notificationManager = NotificationManagerCompat.from(context)

        // The ID here (1) must match the NOTIFICATION_ID in MainActivity
        notificationManager.cancel(1)

        (context as? ComponentActivity)?.runOnUiThread {
            Toast.makeText(context, "Reminder cancelled", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * THIS IS THE NEW FUNCTION THAT FIXES THE CURRENT ERROR.
     * It allows the web app to schedule a notification.
     * For now, it will just show a notification immediately to prove the bridge works.
     */
    @JavascriptInterface
    fun scheduler(title: String, message: String, timeInMillis: Long) {
        // This is a placeholder that proves the function is called.
        // True scheduling requires more complex Android components (AlarmManager).
        (context as? MainActivity)?.showDownloadCompleteNotification("Scheduled: $title")

        (context as? ComponentActivity)?.runOnUiThread {
            Toast.makeText(context, "Scheduler function called!", Toast.LENGTH_LONG).show()
        }
    }
}
