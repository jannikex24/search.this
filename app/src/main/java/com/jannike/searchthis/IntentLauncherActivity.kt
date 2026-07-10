// IntentLauncherActivity.kt
package com.jannike.searchthis

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log

class IntentLauncherActivity : Activity() {

    private val tag = "IntentLauncherActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(tag, "IntentLauncherActivity: onCreate - Trying to launch intent.")

        // Stellen Sie sicher, dass die Activity transparent ist, damit sie nicht blinkt
        // Requires setting theme in AndroidManifest.xml
        setTheme(android.R.style.Theme_NoDisplay) // Macht die Activity unsichtbar

        val targetIntent = intent.getParcelableExtra<Intent>("target_intent") // Holen Sie den Intent aus den Extras

        if (targetIntent != null) {
            try {
                // Versuchen Sie, den eigentlichen Intent zu starten
                startActivity(targetIntent)
                Log.d(tag, "IntentLauncherActivity: Successfully launched target intent.")
            } catch (e: Exception) {
                Log.e(tag, "IntentLauncherActivity: Failed to launch target intent: ${e.message}", e)
                // Optional: Toast an den Benutzer senden
                // Toast.makeText(this, "Fehler beim Öffnen: ${e.message}", Toast.LENGTH_LONG).show()
            }
        } else {
            Log.e(tag, "IntentLauncherActivity: No target intent found in extras.")
        }

        // Schließen Sie die Trampolin-Activity sofort wieder
        finish()
    }
}