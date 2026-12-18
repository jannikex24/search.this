package com.jannike.searchthis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchLogicTest {

    @Test
    fun parseFavorites_nullOrEmpty_returnsEmptyList() {
        assertEquals(emptyList<String>(), parseFavorites(null))
        assertEquals(emptyList<String>(), parseFavorites(""))
    }

    @Test
    fun parseFavorites_trimsDropsEmptyAndDuplicates() {
        assertEquals(listOf("a", "b"), parseFavorites(" a , b,,a "))
    }

    @Test
    fun serializeAndParse_roundTrip() {
        val favorites = listOf("com.example.one", "com.example.two", "org.sample.app")
        val serialized = serializeFavorites(favorites)
        assertEquals("com.example.one,com.example.two,org.sample.app", serialized)
        assertEquals(favorites, parseFavorites(serialized))
    }

    @Test
    fun serializeEmptyList_parsesBackToEmpty() {
        assertEquals(emptyList<String>(), parseFavorites(serializeFavorites(emptyList())))
    }

    private val settingsEntries = listOf(
        "wlan" to "android.settings.WIFI_SETTINGS",
        "bluetooth" to "android.settings.BLUETOOTH_SETTINGS",
        "akku" to "android.settings.BATTERY_SAVER_SETTINGS",
        "sicherheit" to "android.settings.SECURITY_SETTINGS",
        "nfc" to "android.settings.NFC_SETTINGS"
    )

    @Test
    fun matchSettings_ignoresCommonActionPrefixAndSuffix() {
        // "s" steckt in "android.settings." und "_SETTINGS" jeder Action; das darf nicht alles treffen
        assertEquals(listOf("akku", "sicherheit"), matchSettings(settingsEntries, "s").map { it.first })
        assertEquals(emptyList<String>(), matchSettings(settingsEntries, "settings").map { it.first })
    }

    @Test
    fun matchSettings_matchesActionKeyword() {
        assertEquals(listOf("wlan"), matchSettings(settingsEntries, "wifi").map { it.first })
    }

    @Test
    fun matchSettings_isCaseInsensitive() {
        assertEquals(
            listOf("wlan" to "android.settings.WIFI_SETTINGS"),
            matchSettings(settingsEntries, "WLAN")
        )
    }

    @Test
    fun matchSettings_trimsQuery() {
        assertEquals(listOf("nfc"), matchSettings(settingsEntries, "  nfc ").map { it.first })
    }

    @Test
    fun matchSettings_blankQuery_returnsEmpty() {
        assertEquals(emptyList<Pair<String, String>>(), matchSettings(settingsEntries, ""))
        assertEquals(emptyList<Pair<String, String>>(), matchSettings(settingsEntries, "   "))
    }
}
