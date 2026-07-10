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
    private var sequenceSet: AnimatorSet? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_welcome, container, false)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        sequenceSet?.removeAllListeners()
        sequenceSet?.cancel()
        sequenceSet = null
        nextButton = null
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val textView: TextView = view.findViewById(R.id.swipeText)
        textView.alpha = 0.0f
        createAndStartLoop(textView)
    }

    private fun createAndStartLoop(textView: TextView) {
        val fadeIn = ObjectAnimator.ofFloat(textView, "alpha", 0f, 1f).setDuration(1000)
        val wait = ValueAnimator.ofInt(0, 0).setDuration(2000)
        val fadeOut = ObjectAnimator.ofFloat(textView, "alpha", 1f, 0f).setDuration(1000)

        sequenceSet = AnimatorSet().apply {
            playSequentially(fadeIn, wait, fadeOut)
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    super.onAnimationEnd(animation)
                    if (sequenceSet != null) {
                        animation.start()
                    }
                }
            })
            start()
        }
    }
}