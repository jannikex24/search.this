package com.jannike.searchthis

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.VideoView
import androidx.fragment.app.Fragment
import com.jannike.searchthis.R

class TaskbarExplanationFragment : Fragment() {

    private var videoView: VideoView? = null
    private var videoUri: Uri? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Hier wird die View des Fragments aufgeblasen und zurückgegeben
        return inflater.inflate(R.layout.fragment_taskbar_explanation, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Initialisiere die VideoView, sobald die View erstellt ist
        videoView = view.findViewById(R.id.animation_taskbar)

        // Lade die Video-URI nur einmal
        if (videoUri == null) {
            val packageName = requireContext().packageName
            videoUri = Uri.parse("android.resource://$packageName/${R.raw.animation_taskbar}")
        }

        videoView?.setVideoURI(videoUri)
        videoView?.setOnPreparedListener { mp ->
            mp.isLooping = true
        }
    }


    override fun onResume() {
        super.onResume()
        // Video immer neu starten, wenn das Fragment in den Vordergrund kommt
        videoView?.start()
    }


    override fun onPause() {
        super.onPause()
        // Video anhalten, wenn das Fragment nicht mehr sichtbar ist
        videoView?.pause()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Wichtig: VideoView null setzen, um Memory Leaks zu vermeiden
        videoView = null
    }
}