package com.jannike.searchthis

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.material.button.MaterialButton

/**
 * Berechtigungs-Seite: gemeinsames Video-Verhalten aus [VideoPageFragment],
 * zusätzlich die Buttons/Labels für Overlay- und Kontakte-Berechtigung.
 */
class PermissionsFragment : VideoPageFragment() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        // Hier passiert etwas, nachdem der Nutzer geklickt hat (optional)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val overlayPermissionLabel: TextView? = view.findViewById(R.id.overlayPermissionLabel)
        val contactsPermissionLabel: TextView? = view.findViewById(R.id.contactsPermissionLabel)

        overlayPermissionLabel?.setOnClickListener {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${requireContext().packageName}"))
            startActivity(intent)
        }

        contactsPermissionLabel?.setOnClickListener {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            val uri = Uri.fromParts("package", requireContext().packageName, null)
            intent.data = uri
            startActivity(intent)
        }

        val overlayPermissionButton: MaterialButton? = view.findViewById(R.id.overlayPermissionButton)
        overlayPermissionButton?.setOnClickListener {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${requireContext().packageName}"))
            startActivity(intent)
        }

        val contactsPermissionButton: MaterialButton? = view.findViewById(R.id.contactsPermissionButton)
        contactsPermissionButton?.setOnClickListener {
            requestPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    companion object {
        fun newInstance(): PermissionsFragment =
            PermissionsFragment().apply {
                arguments = createArgs(
                    R.layout.fragment_permissions,
                    R.id.video_view,
                    R.raw.animation_permissions_new
                )
            }
    }
}
