package com.jannike.searchthis


import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import android.widget.VideoView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat



class PermissionsFragment : Fragment() {

    // Deklariere videoView als nullable, um den Lebenszyklus-Zustand zu verwalten
    private var videoView: VideoView? = null
    private var videoUri: Uri? = null

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        // Hier passiert etwas, nachdem der Nutzer geklickt hat (optional)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_permissions, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Initialisiere die VideoView, sobald die View erstellt ist
        videoView = view.findViewById(R.id.video_view)

        // Initialisiere die URI nur einmal
        if (videoUri == null) {
            val packageName = requireContext().packageName
            videoUri = Uri.parse("android.resource://$packageName/${R.raw.animation_permissions_new}")
        }

        videoView?.setVideoURI(videoUri)
        videoView?.setOnPreparedListener { mp ->
            mp.isLooping = true
        }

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
            requestPermissionLauncher.launch(android.Manifest.permission.READ_CONTACTS)
        }
    }


    override fun onResume() {
        super.onResume()
        // Startet das Video, wenn das Fragment in den Vordergrund kommt
        videoView?.start()
    }

    override fun onPause() {
        super.onPause()
        // Pausiert das Video, wenn das Fragment nicht mehr sichtbar ist
        videoView?.pause()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Wichtig: Setzt die VideoView auf null, um Memory Leaks zu vermeiden
        videoView?.stopPlayback() // Stoppt die Wiedergabe komplett
        videoView = null // Nullt die Referenz
    }
}