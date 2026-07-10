package com.jannike.searchthis

// Datenklasse für ein Suchergebnis
data class SearchResult(
    val type: SearchResultType,
    val displayName: String,
    val identifier: String, // Paketname für Apps, Name für Kontakte, Action-String für Einstellungen
    val contactId: Long, // Nur für Kontakte relevant
    val lookupKey: String? = null, // Für Kontakte, kann null sein
    var isFavorite: Boolean = false // <<< HIER IST DAS NEUE FELD: isFavorite!
)

// Enum für den Typ des Suchergebnisses
enum class SearchResultType {
    APP,
    CONTACT,
    SETTING
}

// Enum für die Aktion, die beim Klicken auf ein Element ausgeführt werden soll
enum class ItemClickAction {
    OPEN,
    TOGGLE_FAVORITE
}
