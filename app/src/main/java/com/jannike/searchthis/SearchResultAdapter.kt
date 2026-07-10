package com.jannike.searchthis

import android.content.pm.PackageManager
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.jannike.searchthis.AppInfo

// Wichtige Imports für die Datenklassen und Enums, die sich jetzt in DataModels.kt befinden
import com.jannike.searchthis.SearchResult
import com.jannike.searchthis.SearchResultType
import com.jannike.searchthis.ItemClickAction


class SearchResultAdapter(
    // Der Konstruktor erwartet eine Liste von SearchResult-Objekten und IHREN benutzerdefinierten Listener
    private var results: MutableList<SearchResult>,
    private val listener: OnItemClickListener // <<< HIER MUSS IHR EIGENES INTERFACE STEHEN!
) : RecyclerView.Adapter<SearchResultAdapter.ResultViewHolder>() {

    // Definition Ihres benutzerdefinierten OnItemClickListener Interfaces
    // Dieses Interface ist jetzt hier, um Konflikte mit dem Android-Standard-AdapterView.OnItemClickListener zu vermeiden
    interface OnItemClickListener {
        fun onItemClick(result: SearchResult, action: ItemClickAction)
    }

    // Der ViewHolder, der die Views für ein einzelnes Listenelement hält
    class ResultViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        // Finden der Views aus item_search_result.xml
        val appName: TextView = itemView.findViewById(R.id.appName)
        val appIcon: ImageView = itemView.findViewById(R.id.appIcon)
        val pinIndicator: ImageView = itemView.findViewById(R.id.pinIndicator) // Das ist der Pin/Stern-Indikator
    }

    // Erstellt neue ViewHolders (wird vom LayoutManager aufgerufen)
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ResultViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_search_result, parent, false)
        return ResultViewHolder(view)
    }

    // Ersetzt den Inhalt eines vorhandenen ViewHolders (wird vom LayoutManager aufgerufen)
    override fun onBindViewHolder(holder: ResultViewHolder, position: Int) {
        val currentResult = results[position]

        holder.appName.text = currentResult.displayName

        // Setzt das Icon basierend auf dem Typ des Suchergebnisses
        when (currentResult.type) {
            SearchResultType.APP -> {
                try {
                    val packageManager = holder.itemView.context.packageManager
                    val appInfo = packageManager.getApplicationInfo(currentResult.identifier, 0)
                    holder.appIcon.setImageDrawable(packageManager.getApplicationIcon(appInfo))
                } catch (e: PackageManager.NameNotFoundException) {
                    Log.e("SearchResultAdapter", "App icon not found for ${currentResult.identifier}")
                    holder.appIcon.setImageResource(R.drawable.app_icon_fallback) // Fallback-Icon
                }
            }
            SearchResultType.CONTACT -> holder.appIcon.setImageResource(R.drawable.contact_symbol) // Kontakt-Icon
            SearchResultType.SETTING -> holder.appIcon.setImageResource(R.drawable.setting_result) // Einstellung-Icon
        }

        // Steuerung der Sichtbarkeit des Pin-Indikators
        if (currentResult.type == SearchResultType.APP) {
            holder.pinIndicator.visibility = if (currentResult.isFavorite) View.VISIBLE else View.GONE
        } else {
            // Pin-Indikator ist nur für Apps relevant, sonst verstecken
            holder.pinIndicator.visibility = View.GONE
        }

        // Klick-Listener für das gesamte Item (zum Öffnen der App/Kontakt/Einstellung)
        // HIER IST DIE KORREKTUR DER PARAMETERÜBERGABE!
        holder.itemView.setOnClickListener {
            listener.onItemClick(currentResult, ItemClickAction.OPEN) // Ruft IHREN Listener mit den korrekten Parametern auf
        }

        // Langer Klick auf das Item zum Umschalten des Favoriten-Status (nur für Apps)
        // HIER IST DIE KORREKTUR DER PARAMETERÜBERGABE!
        holder.itemView.setOnLongClickListener {
            if (currentResult.type == SearchResultType.APP) {
                // Den Favoriten-Status im Datenobjekt umschalten
                currentResult.isFavorite = !currentResult.isFavorite
                // Den UI-Indikator sofort aktualisieren, ohne die gesamte Liste neu zu laden
                holder.pinIndicator.visibility = if (currentResult.isFavorite) View.VISIBLE else View.GONE
                Log.d("SearchResultAdapter", "Long click: ${currentResult.displayName}, new isFavorite: ${currentResult.isFavorite}")

                // Dem Listener (OverlayService) mitteilen, dass der Status geändert wurde
                listener.onItemClick(currentResult, ItemClickAction.TOGGLE_FAVORITE) // Ruft IHREN Listener mit den korrekten Parametern auf
                true // Event wurde konsumiert
            } else {
                false // Langklick wird nicht verarbeitet für Nicht-App-Ergebnisse
            }
        }
    }

    // Gibt die Anzahl der Elemente in der Liste zurück
    override fun getItemCount(): Int {
        return results.size
    }

    // Aktualisiert die Daten im Adapter und benachrichtigt den RecyclerView über Änderungen
    fun updateResults(newResults: MutableList<SearchResult>) {
        results.clear()
        results.addAll(newResults)
        notifyDataSetChanged() // Benachrichtigt den Adapter, dass sich die Daten geändert haben
    }
}