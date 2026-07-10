package com.jannike.searchthis

import com.jannike.searchthis.OverlayService
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

class AssistantActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)


        window.setBackgroundDrawableResource(android.R.color.transparent)


        Toast.makeText(this, getString(R.string.assistant_4), Toast.LENGTH_SHORT).show()
        Intent(this, OverlayService::class.java).also { intent ->
            startService(intent)
        }
        val assistIntent = intent

        finish()
    }

}