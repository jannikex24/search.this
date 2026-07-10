package com.jannike.searchthis

import android.os.Bundle
import android.content.Intent
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import android.net.Uri
import android.widget.Button
import android.widget.Toast

class BugFoundActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_bug_found)

        val OpenEmailButton = findViewById<TextView>(R.id.open_email_app)

        OpenEmailButton.setOnClickListener {
            // Erstelle eine implizite Intent, um eine E-Mail zu senden
            val emailIntent = Intent(Intent.ACTION_SENDTO)
            emailIntent.data = Uri.parse("mailto:") // Stellt sicher, dass nur E-Mail-Apps reagieren

            // Füge optionale Informationen wie Empfänger, Betreff und Text hinzu
            emailIntent.putExtra(Intent.EXTRA_EMAIL, arrayOf("duck.developement@gmail.com"))
            emailIntent.putExtra(Intent.EXTRA_SUBJECT, "Search_this")
            emailIntent.putExtra(Intent.EXTRA_TEXT,  getString(R.string.bug_found_6))

            // Überprüfe, ob eine App diese Intent verarbeiten kann, bevor du sie startest
            if (emailIntent.resolveActivity(packageManager) != null) {
                startActivity(emailIntent)
            } else {
                // Optional: Zeige eine Fehlermeldung, falls keine E-Mail-App gefunden wurde
                Toast.makeText(this, getString(R.string.bug_found_7), Toast.LENGTH_SHORT).show()
            }
        }
    }
}