package com.jannike.searchthis

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.button.MaterialButton
import androidx.fragment.app.Fragment

class SetupCompleteFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_setup_complete, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val finishButton = view.findViewById<MaterialButton>(R.id.finishButton)

        finishButton.setOnClickListener {
            // Speichere, dass der Setup abgeschlossen ist
            val sharedPref = requireActivity().getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            with (sharedPref.edit()) {
                putBoolean(PREF_SETUP_COMPLETED, true)
                apply()
            }

            // Starte die MainActivity, die dann die Overlay-Berechtigung prüft und den Service startet.
            // NICHT den OverlayService direkt hier starten, da die Berechtigung eventuell noch fehlt.
            val intent = Intent(requireContext(), MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(intent)
            requireActivity().finishAffinity() // Beendet den gesamten Setup-Task
        }
    }
}