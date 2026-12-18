package com.jannike.searchthis

import android.app.Activity
import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import androidx.annotation.RequiresApi

class WindowLaunchActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 1. Paketnamen aus dem Intent holen, den der OverlayService gesendet hat
        val packageName = intent.getStringExtra("PACKAGE_NAME")

        if (packageName != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                launchAppInFreeform(packageName)
            } else {
                // ActivityOptions.launchBounds gibt es erst ab API 24: normal starten
                launchAppNormally(packageName)
            }
        }

        // 2. Die Activity sofort wieder schließen, da sie nur als "Starter" dient
        finish()
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun launchAppInFreeform(packageName: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)

        if (launchIntent != null) {
            val options = ActivityOptions.makeBasic()

            try {
                // Fenster-Modus setzen (Reflection)
                val setLaunchWindowingMode = ActivityOptions::class.java.getMethod(
                    "setLaunchWindowingMode",
                    Int::class.javaPrimitiveType
                )
                setLaunchWindowingMode.invoke(options, 5) // 5 = WINDOWING_MODE_FREEFORM
            } catch (e: Exception) {
                // Fallback für einige Hersteller, die andere interne IDs nutzen
            }

            // Initiale Bounds setzen
            val displayMetrics = resources.displayMetrics
            val bounds = Rect(150, 150, displayMetrics.widthPixels - 150, displayMetrics.heightPixels - 560)
            options.launchBounds = bounds

            // DIE WICHTIGEN ZUSÄTZLICHEN FLAGS:
            launchIntent.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) // Erforderlich für Start aus Service/Starter
                addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK) // Erlaubt separates Fenster

                // Verhindert, dass die App im alten Fullscreen-Task "gefangen" bleibt
                addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION)
            }

            try {
                startActivity(launchIntent, options.toBundle())
            } catch (e: Exception) {
                // Falls der Freeform-Start komplett crashed, normal starten
                launchIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                try {
                    startActivity(launchIntent)
                } catch (notFound: ActivityNotFoundException) {
                    // App nicht (mehr) startbar
                }
            }
        }
    }

    private fun launchAppNormally(packageName: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: return
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(launchIntent)
        } catch (e: ActivityNotFoundException) {
            // App nicht (mehr) startbar
        }
    }
}