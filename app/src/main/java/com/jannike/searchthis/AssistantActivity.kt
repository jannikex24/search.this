package com.jannike.searchthis

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast

class AssistantActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)


        window.setBackgroundDrawableResource(android.R.color.transparent)


        Toast.makeText(this, getString(R.string.assistant_4), Toast.LENGTH_SHORT).show()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            startActivity(Intent(this, MainActivity::class.java))
        } else {
            Intent(this, OverlayService::class.java).also { intent ->
                startService(intent)
            }
        }

        finish()
    }

}