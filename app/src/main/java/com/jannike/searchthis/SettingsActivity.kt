package com.jannike.searchthis

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.materialswitch.MaterialSwitch
import androidx.core.content.edit

class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        val openWizardButton = findViewById<TextView>(R.id.open_wizard_button)
        openWizardButton.setOnClickListener {
            // Hier startest du die Activity für den Einrichtungsassistenten.
            // Ersetze WizardActivity::class.java durch den Namen deiner tatsächlichen Activity.
            val intent = Intent(this, SetupWizardActivity::class.java)
            startActivity(intent)
        }

        val openBugfoundButton = findViewById<TextView>(R.id.open_bugfound_button)
        openBugfoundButton.setOnClickListener {
            // Hier startest du die Activity für den Einrichtungsassistenten.
            // Ersetze WizardActivity::class.java durch den Namen deiner tatsächlichen Activity.
            val intent = Intent(this, BugFoundActivity::class.java)
            startActivity(intent)
        }

        val openInfoButton = findViewById<TextView>(R.id.open_app_info_button)
        openInfoButton.setOnClickListener {
            val intent = Intent(this, AppInfoActivity::class.java)
            startActivity(intent)

        }

        val openAddFavoritesButton = findViewById<TextView>(R.id.open_add_favorites_button)
        openAddFavoritesButton.setOnClickListener {
            val intent = Intent(this, AddFavoritesActivity::class.java)
            startActivity(intent)

        }

        val keyboardSwitch = findViewById<MaterialSwitch>(R.id.Taskbar_Switch)
        val sharedPref = getSharedPreferences("taskbar_settings", MODE_PRIVATE)

        keyboardSwitch.isChecked = sharedPref.getBoolean("auto_keyboard", false)

        // Speichern, wenn der User den Status ändert
        keyboardSwitch.setOnCheckedChangeListener { _, isChecked ->
            sharedPref.edit { putBoolean("auto_keyboard", isChecked) }
        }


    }

}