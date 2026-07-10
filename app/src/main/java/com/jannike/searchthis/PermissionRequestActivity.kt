package com.jannike.searchthis

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class PermissionRequestActivity : AppCompatActivity() {

    private var permission: String? = null
    private var actionGranted: String? = null
    private var actionDenied: String? = null

    companion object {
        private const val PERMISSION_REQUEST_CODE = 100
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Kein setContentView, da wir ein transparentes Theme verwenden

        permission = intent.getStringExtra("permission")
        actionGranted = intent.getStringExtra("action_granted")
        actionDenied = intent.getStringExtra("action_denied")

        if (permission == null || actionGranted == null || actionDenied == null) {
            finish() // Ungültige Intent-Daten
            return
        }

        if (ContextCompat.checkSelfPermission(this, permission!!) == PackageManager.PERMISSION_GRANTED) {
            sendResult(actionGranted!!)
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(permission!!), PERMISSION_REQUEST_CODE)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                sendResult(actionGranted!!)
            } else {
                sendResult(actionDenied!!)
            }
        }
    }

    private fun sendResult(action: String) {
        val intent = Intent(action)
        sendBroadcast(intent)
        finish()
    }
}