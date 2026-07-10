package com.jannike.searchthis
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.Manifest
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Context // Importieren Sie Context für getSharedPreferences
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.app.AlertDialog

const val PREF_SETUP_COMPLETED = "setup_completed"
private const val CONTACTS_PERMISSION = Manifest.permission.READ_CONTACTS
class MainActivity : ComponentActivity() {

    private val requestOverlayPermission =

        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { _ ->
// Dieser Callback wird aufgerufen, NACHDEM der Benutzer aus den Systemeinstellungen zurückkehrt.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (!Settings.canDrawOverlays(this)) {
                    println(getString(R.string.checkandrequestpermissions_1))
                } else {
                    println(getString(R.string.checkandrequestpermissions_2))
                    checkAndRequestContactsPermission()
                }
            } else {
                println(getString(R.string.checkandrequestpermissions_3))
                checkAndRequestContactsPermission()
            }
        }

    private fun checkAndRequestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            requestOverlayPermission.launch(intent)
        } else {
            println(getString(R.string.checkandrequestpermissions_2))
            checkAndRequestContactsPermission()
        }
    }

    private fun startOverlayServiceAndFinish() {
        Intent(this, OverlayService::class.java).also { intent ->
            startService(intent)
        }
        finish()
    }

    private val requestContactsPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) {
                startOverlayServiceAndFinish()
            } else {
                handlePermissionDenied()
            }
        }

    private fun handlePermissionDenied() {
        Toast.makeText(this, getString(R.string.Contactpermission_1), Toast.LENGTH_LONG).show()

        if (!ActivityCompat.shouldShowRequestPermissionRationale(this, CONTACTS_PERMISSION)) {
            showSettingsDialog()
        } else {
            startOverlayServiceAndFinish()
        }
    }

    private fun showSettingsDialog() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.Contactpermissiondialog_1))
            .setMessage(getString((R.string.Contactpermissiondialog_2)))
            .setPositiveButton(getString(R.string.Contactpermissiondialog_3)) { _, _ ->
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                val uri = Uri.fromParts("package", packageName, null)
                intent.data = uri
                startActivity(intent)
                finish()
            }
            .setNegativeButton(getString(R.string.Contactpermissiondialog_4)) { dialog, _ ->
                dialog.dismiss()
                startOverlayServiceAndFinish()
            }
            .show()
    }

    private fun checkAndRequestContactsPermission() {
        // 1. Prüfen, ob die Berechtigung bereits erteilt wurde
        if (ContextCompat.checkSelfPermission(this, CONTACTS_PERMISSION) == PackageManager.PERMISSION_GRANTED) {
            // Berechtigung ist erteilt: Fahren Sie direkt fort.
            println(getString(R.string.Contactpermissiondialog_5))
            startOverlayServiceAndFinish()
        } else {
            // 2. Berechtigung anfordern
            requestContactsPermission.launch(CONTACTS_PERMISSION)
        }
    }



    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)
        val sharedPref = getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val setupCompleted = sharedPref.getBoolean(PREF_SETUP_COMPLETED, false)

        if (!setupCompleted) {

// Starte den Einrichtungsassistenten
            val intent = Intent(this, SetupWizardActivity::class.java)
            startActivity(intent)
            finish() // MainActivity beenden, damit SetupWizardActivity der Task-Root ist
        } else {
// Setup ist abgeschlossen. Jetzt die Overlay-Berechtigung prüfen/anfordern
            checkAndRequestOverlayPermission()
            checkAndRequestContactsPermission()
        }

        if (intent.action == "com.jannike.searchthis.WIDGET_SEARCH") {
            // Hier können Sie Ihre Suchfunktion starten
            startOverlayServiceAndFinish()

    }
}


}
