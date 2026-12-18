package com.jannike.searchthis

import java.util.Locale

// Reine Kotlin-Logik ohne Android-Abhängigkeiten, damit sie per Unit-Test geprüft werden kann.

/**
 * Liest die gespeicherten Favoriten (kommagetrennter String) ein.
 * Leere Einträge werden verworfen, Leerzeichen entfernt und Duplikate entfernt.
 */
fun parseFavorites(raw: String?): List<String> {
    if (raw.isNullOrEmpty()) return emptyList()
    return raw.split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
}

/** Gegenstück zu [parseFavorites]: speichert die Favoriten als kommagetrennten String. */
fun serializeFavorites(list: List<String>): String = list.joinToString(",")

/**
 * Filtert Einstellungs-Einträge (Anzeigename to Action) nach der Suchanfrage.
 * Verglichen wird mit dem (lokalisierten) Anzeigenamen und dem Kernwort der Action
 * ("android.settings.WIFI_SETTINGS" -> "wifi"), ohne Beachtung der Groß-/Kleinschreibung.
 * Der gemeinsame Präfix/Suffix der Actions zählt nicht, sonst träfe z. B. "s" jede Einstellung.
 * Eine leere Anfrage liefert keine Treffer.
 */
fun matchSettings(entries: List<Pair<String, String>>, query: String): List<Pair<String, String>> {
    val normalizedQuery = query.trim().lowercase(Locale.ROOT)
    if (normalizedQuery.isEmpty()) return emptyList()
    return entries.filter { (name, action) ->
        name.lowercase(Locale.ROOT).contains(normalizedQuery) ||
            settingKeyword(action).contains(normalizedQuery)
    }
}

private fun settingKeyword(action: String): String =
    action.removePrefix("android.settings.").removeSuffix("_SETTINGS").replace('_', ' ').lowercase(Locale.ROOT)
