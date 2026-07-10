package com.jannike.searchthis

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

// 1. Interface für Klick-Events
interface AppSelectionListener {
    fun onAppSelected(packageName: String)
    fun onAppLongPressed(packageName: String)

}

// 2. Der Adapter
class AppSelectionAdapter(
    private val appList: List<AppInfo>,
    private val listener: AppSelectionListener
) : RecyclerView.Adapter<AppSelectionAdapter.AppViewHolder>() {

    class AppViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        // NEU: Ersetzen Sie die Android-Standard-IDs durch Ihre eigenen IDs
        val appName: TextView = view.findViewById(R.id.app_name_text) // Beispiel für Ihre ID
        val appIcon: ImageView = view.findViewById(R.id.app_icon_image) // Beispiel für Ihre ID
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val view = LayoutInflater.from(parent.context)
            // NEU: Verwenden Sie Ihr eigenes Layout!
            .inflate(R.layout.item_app_selection, parent, false)
        return AppViewHolder(view)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val app = appList[position]

        holder.appName.text = app.appName
        // NEU: Icon setzen (muss vorhanden sein!)
        holder.appIcon.setImageDrawable(app.icon)

        holder.itemView.setOnClickListener {
            listener.onAppSelected(app.packageName)
        }

        holder.itemView.setOnLongClickListener {
            listener.onAppLongPressed(app.packageName)

            // Wichtig: true signalisiert, dass wir das Ereignis konsumiert haben
            true
        }

    }

    override fun getItemCount() = appList.size
}