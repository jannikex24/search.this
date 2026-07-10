package com.jannike.searchthis

import android.animation.ObjectAnimator
import android.animation.ObjectAnimator.ofFloat
import android.content.ClipData
import android.content.Intent
import android.os.Build
import android.view.DragEvent
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.RequiresApi
import androidx.collection.emptyLongSet
import androidx.compose.animation.core.animate
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.RecyclerView

// Der Listener, um Klicks an den OverlayService weiterzuleiten
interface FavoriteItemClickListener {
    fun onFavoriteAppClick(appInfo: AppInfo)
    fun onRemoveFavoriteClick(appInfo: AppInfo)
}

class FavoritePagesAdapter(
    private var favoritePages: List<List<AppInfo>>,
    private val itemClickListener: FavoriteItemClickListener,
    private val layoutInflater: LayoutInflater,
    private val context: android.content.Context // Brauchen Kontext für dpToPx
) : RecyclerView.Adapter<FavoritePagesAdapter.FavoritePageViewHolder>() {

    class FavoritePageViewHolder(val view: View) : RecyclerView.ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FavoritePageViewHolder {
        // Für jede "Seite" im RecyclerView erstellen wir einen LinearLayout-Container
        val pageLayout = LinearLayout(parent.context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, // Jede Seite füllt die Breite des RecyclerView aus
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_HORIZONTAL // Zentriert die Favoriten auf dieser Seite
            setPadding(0, 0, 0, 0) // Sicherstellen, dass hier kein padding ist
        }
        return FavoritePageViewHolder(pageLayout)
    }



    @RequiresApi(Build.VERSION_CODES.N)
    override fun onBindViewHolder(holder: FavoritePageViewHolder, position: Int) {
        val currentPageApps = favoritePages[position]
        val pageLayout = holder.view as LinearLayout
        pageLayout.removeAllViews()

        for (appInfo in currentPageApps) {
            val favoriteAppView = layoutInflater.inflate(R.layout.favorite_app_item, pageLayout, false)

            // WICHTIG: Speichere den Package-Namen direkt in der View
            val currentPackageName = appInfo.packageName

            val appIcon: ImageView = favoriteAppView.findViewById(R.id.favoriteAppIcon)
            val appName: TextView = favoriteAppView.findViewById(R.id.favoriteAppName)

            appIcon.setImageDrawable(appInfo.icon)
            appName.text = appInfo.appName

            // Normaler Klick
            favoriteAppView.setOnClickListener {
                itemClickListener.onFavoriteAppClick(appInfo)
            }

            // Im FavoritePagesAdapter.kt in onBindViewHolder

            var startY = 0f

            favoriteAppView.setOnTouchListener { view, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startY = event.rawY
                        false
                    }
                    MotionEvent.ACTION_MOVE -> {

                        val currentY = event.rawY
                        if (startY - currentY > 150) {

                            startY = currentY + 10000

                            android.util.Log.d("ManualDrag", "Schwellenwert erreicht! Starte Freeform...")

                            val intent = Intent(context, WindowLaunchActivity::class.java).apply {
                                putExtra("PACKAGE_NAME", appInfo.packageName)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)


                            event.action = MotionEvent.ACTION_CANCEL
                        }
                        false
                    }
                    else -> false
                }
            }


            favoriteAppView.setOnLongClickListener { view ->
                val data = ClipData.newPlainText("packageName", currentPackageName)
                val shadow = View.DragShadowBuilder(view)

                // WICHTIG: Wir übergeben 'view' als localState (das dritte Argument)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    view.startDragAndDrop(data, shadow, view, 0)
                } else {
                    @Suppress("DEPRECATION")
                    view.startDrag(data, shadow, view, 0)
                }

                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                true
            }

            favoriteAppView.setOnDragListener { v, event ->
                when (event.action) {
                    DragEvent.ACTION_DRAG_STARTED -> true
                    DragEvent.ACTION_DRAG_ENDED -> {
                        // PRÜFUNG: Nur wenn diese View (v) exakt diejenige ist,
                        // die den Drag gestartet hat (event.localState), öffnen wir die App.
                        if (event.localState === v) {
                            android.util.Log.d("DragFix", "Starte richtige App: $currentPackageName")

                            val intent = Intent(context, WindowLaunchActivity::class.java).apply {
                                putExtra("PACKAGE_NAME", currentPackageName)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                        true
                    }
                    else -> true
                }
            }

            pageLayout.addView(favoriteAppView)
        }
    }

    override fun getItemCount(): Int = favoritePages.size

    // Methode zum Aktualisieren der Daten
    fun updatePages(newPages: List<List<AppInfo>>) {
        favoritePages = newPages
        notifyDataSetChanged()
    }


}

