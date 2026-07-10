package com.jannike.searchthis

// In WelcomeFragment.kt

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment

class WelcomeFragment : Fragment() {


    private var nextButton: Button? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Inflate the layout for this fragment
        return inflater.inflate(R.layout.fragment_welcome, container, false)
    }


    override fun onDestroyView() {
        super.onDestroyView()
        nextButton = null // Wichtig, um Memory Leaks zu vermeiden
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 1. Die TextView innerhalb des Fragments-Layouts finden
        val textView: TextView = view.findViewById(R.id.swipeText)

        // Sicherstellen, dass der Text am Anfang unsichtbar ist (alpha=0.0)
        textView.alpha = 0.0f

        createAndStartLoop(textView)
    }

    private fun createAndStartLoop(textView: TextView) {

        // 1. Fade-In (0% Alpha zu 100% Alpha)
        val fadeIn = ObjectAnimator.ofFloat(textView, "alpha", 0f, 1f).setDuration(1000)

        // 2. Wartezeit (Dummy-Animator, 2000ms = 2 Sekunden)
        val wait = ValueAnimator.ofInt(0, 0).setDuration(2000)

        // 3. Fade-Out (100% Alpha zu 0% Alpha)
        val fadeOut = ObjectAnimator.ofFloat(textView, "alpha", 1f, 0f).setDuration(1000)

        // Den AnimatorSet erstellen: Sequenz festlegen: Einblenden -> Warten -> Ausblenden
        val sequenceSet = AnimatorSet().apply {
            playSequentially(fadeIn, wait, fadeOut)
        }

        // Den AnimatorListener hinzufügen, um die Schleife zu steuern
        sequenceSet.addListener(object : AnimatorListenerAdapter() {

            // Wird aufgerufen, wenn die gesamte Sequenz (Fade-In/Warten/Fade-Out) beendet ist
            override fun onAnimationEnd(animation: Animator) {
                super.onAnimationEnd(animation)

                // **Wichtige Zeile:** Starte die Sequenz von Neuem
                animation.start()
            }
        })

        // Die Animation beim ersten Mal starten
        sequenceSet.start()
    }
}