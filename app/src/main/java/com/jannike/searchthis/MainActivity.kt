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
// Optional: Eine Meldung an den Nutzer anzeigen, dass die Berechtigung fehlt
// oder die App schließen, wenn sie ohne Overlay nicht funktioniert.
                } else {
                    println(getString(R.string.checkandrequestpermissions_2))
// Berechtigung erteilt, jetzt können wir den Service starten
                    requestContactsPermission
                }
            } else {
// Auf älteren Android-Versionen ist die Berechtigung immer da, also Service starten
                println(getString(R.string.checkandrequestpermissions_3))
                requestContactsPermission
            }
        }

    private fun checkAndRequestOverlayPermission() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
// Berechtigung ist nicht erteilt, fordere sie an
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            requestOverlayPermission.launch(intent)
        } else {
// Berechtigung ist bereits erteilt oder nicht erforderlich (alte Android-Version)
            println(getString(R.string.checkandrequestpermissions_2))
            requestContactsPermission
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
                // Berechtigung ERTEILT: Fahren Sie direkt mit der Kontakte-Logik fort
                startOverlayServiceAndFinish()
            } else {
                // BERECHTIGUNG VERWEIGERT: Rufen Sie die Handler-Funktion auf
                showSettingsDialog()
            }
        }

    // In Ihrer Activity-Klasse

    private fun handlePermissionDenied() {
        // 1. Crash verhindern und Benutzer informieren
        Toast.makeText(this, getString(R.string.Contactpermission_1), Toast.LENGTH_LONG).show()

        // 2. Prüfen, ob der Benutzer DAUERHAFT abgelehnt hat
        // (shouldShowRequestPermissionRationale gibt false zurück, wenn "Nicht mehr fragen" gewählt wurde)
        if (!ActivityCompat.shouldShowRequestPermissionRationale(this, CONTACTS_PERMISSION)) {
            // Der Benutzer hat dauerhaft abgelehnt. Hier müssen wir zu den Einstellungen leiten.
            showSettingsDialog()
        }
        // Wenn shouldShowRequestPermissionRationale == true, hat der Benutzer nur einmal abgelehnt
        // und kann beim nächsten Versuch erneut gefragt werden. Wir müssen hier nichts weiter tun.
    }

    private fun showSettingsDialog() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.Contactpermissiondialog_1))
            .setMessage(getString((R.string.Contactpermissiondialog_2)))
            .setPositiveButton(getString(R.string.Contactpermissiondialog_3)) { dialog, which ->
                // Leitet den Benutzer direkt zu den App-Einstellungen weiter
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                val uri = Uri.fromParts("package", packageName, null)
                intent.data = uri
                startActivity(intent)
            }
            .setNegativeButton(getString(R.string.Contactpermissiondialog_4)) { dialog, which ->
                // Der Benutzer entscheidet, die Funktion nicht zu nutzen. Die App stürzt nicht ab.
                dialog.dismiss()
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
