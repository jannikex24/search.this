package com.jannike.searchthis

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.VideoView
import androidx.annotation.IdRes
import androidx.annotation.LayoutRes
import androidx.annotation.RawRes
import androidx.fragment.app.Fragment

/**
 * Setup-Wizard-Seite, die ein Layout aufbläst und darin ein Video in Endlosschleife abspielt.
 * Layout, VideoView-ID und Video-Ressource kommen aus den Fragment-Argumenten,
 * damit das System das Fragment über den leeren Konstruktor neu erzeugen kann.
 */
open class VideoPageFragment : Fragment() {

    private var videoView: VideoView? = null
    private var videoUri: Uri? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Hier wird die View des Fragments aufgeblasen und zurückgegeben
        return inflater.inflate(requireArguments().getInt(ARG_LAYOUT), container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Initialisiere die VideoView, sobald die View erstellt ist
        videoView = view.findViewById(requireArguments().getInt(ARG_VIDEO_VIEW_ID))

        // Lade die Video-URI nur einmal
        if (videoUri == null) {
            val packageName = requireContext().packageName
            videoUri = Uri.parse("android.resource://$packageName/${requireArguments().getInt(ARG_VIDEO)}")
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
        // Wichtig: Setzt die VideoView auf null, um Memory Leaks zu vermeiden
        videoView?.stopPlayback()
        videoView = null
    }

    companion object {
        private const val ARG_LAYOUT = "arg_layout"
        private const val ARG_VIDEO_VIEW_ID = "arg_video_view_id"
        private const val ARG_VIDEO = "arg_video"

        /** Baut das Argument-Bundle; auch von Unterklassen (z. B. [PermissionsFragment]) genutzt. */
        fun createArgs(@LayoutRes layout: Int, @IdRes videoViewId: Int, @RawRes video: Int): Bundle =
            Bundle().apply {
                putInt(ARG_LAYOUT, layout)
                putInt(ARG_VIDEO_VIEW_ID, videoViewId)
                putInt(ARG_VIDEO, video)
            }

        fun newInstance(@LayoutRes layout: Int, @IdRes videoViewId: Int, @RawRes video: Int): VideoPageFragment =
            VideoPageFragment().apply {
                arguments = createArgs(layout, videoViewId, video)
            }
    }
}
