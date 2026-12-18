package com.jannike.searchthis

import android.Manifest
import android.animation.Animator // Import für Animator
import android.animation.AnimatorListenerAdapter // Import für AnimatorListenerAdapter
import android.app.AlertDialog
import android.app.Service
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper // Import für PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.core.content.edit

// Definiere die maximale Anzahl von Favoriten pro Seite

data class CachedAppItem(
    val packageName: String,
    val appName: String,
    val lowerCaseAppName: String
)

class OverlayService : Service(), SearchResultAdapter.OnItemClickListener, FavoriteItemClickListener {

    private val tag = "OverlayService"
    private var overlayView: View? = null
    private var windowManager: WindowManager? = null
    private lateinit var searchEditText: EditText
    private var searchResultAdapter: SearchResultAdapter? = null

    private val isAutoKeyboardEnabled: Boolean
        get() = getSharedPreferences("taskbar_settings", MODE_PRIVATE).getBoolean("auto_keyboard", false)
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)
    private val searchHandler = Handler(Looper.getMainLooper())
    private var searchRunnable: Runnable? = null
    private var searchJob: Job? = null

    // Wird einmalig in onCreate gestartet; die App-Suche wartet darauf
    private lateinit var installedAppsDeferred: Deferred<List<CachedAppItem>>

    // Unveränderliche Caches: werden bei Änderungen ersetzt, nie verändert (sicher für Zugriffe von Dispatchers.IO)
    @Volatile
    private var cachedFavoritesList: List<String>? = null
    @Volatile
    private var cachedFavoritesSet: Set<String>? = null

    private val FAVORITES_PREFS_NAME = "favorite_app_packages"
    private val FAVORITES_KEY = "pinned_apps"

    private lateinit var favoriteSharedPreferences: SharedPreferences
    private lateinit var settingsSharedPreferences: SharedPreferences

    // Geändert von LinearLayout zu RecyclerView für Paginierung
    private lateinit var favoritesRecyclerView: RecyclerView
    private var favoritePagesAdapter: FavoritePagesAdapter? = null
    private lateinit var pageIndicatorContainer: LinearLayout // Für die Seitenindikatoren

    // Korrektur: searchResultsRecyclerView als Klassen-Property deklarieren
    private lateinit var searchResultsRecyclerView: RecyclerView


    private var params: WindowManager.LayoutParams? = null

    private lateinit var settingsIcon: ImageView // Einstellungen No1


    override fun onCreate() {
        super.onCreate()
        Log.d(tag, "OverlayService onCreate")

        favoriteSharedPreferences = getSharedPreferences(FAVORITES_PREFS_NAME, MODE_PRIVATE)
        settingsSharedPreferences = getSharedPreferences("SearchThisPrefs", MODE_PRIVATE)

        installedAppsDeferred = serviceScope.async(Dispatchers.IO) {
            loadInstalledAppCache()
        }


        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val layoutInflater = getSystemService(LAYOUT_INFLATER_SERVICE) as LayoutInflater

        overlayView = layoutInflater.inflate(R.layout.overlay_layout, null)
        val frameLayout = overlayView?.findViewById<FrameLayout>(R.id.overlay_root)

        settingsIcon = overlayView?.findViewById(R.id.settingsIcon)!!//Einstellungen No2
        settingsIcon.setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            hideOverlayAnimated() // Das Overlay schließen, wenn die Einstellungsseite geöffnet wird
        }


        if (frameLayout != null) {
            searchEditText = frameLayout.findViewById(R.id.searchEditText)
            searchResultsRecyclerView = frameLayout.findViewById(R.id.searchResultsRecyclerView) // Initialisierung
            favoritesRecyclerView = frameLayout.findViewById(R.id.favoritesRecyclerView) // Initialisierung des RecyclerView
            pageIndicatorContainer = frameLayout.findViewById(R.id.pageIndicatorContainer) // Initialisierung des Indikator-Containers

            // Einrichten des favoritesRecyclerView
            favoritesRecyclerView.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
            favoritePagesAdapter = FavoritePagesAdapter(mutableListOf(), this, layoutInflater, this) // 'this' als Context übergeben
            favoritesRecyclerView.adapter = favoritePagesAdapter

            // PagerSnapHelper für das Einrasten der Seiten
            val snapHelper = PagerSnapHelper()
            snapHelper.attachToRecyclerView(favoritesRecyclerView)

            // Listener für Seitenwechsel, um Indikatoren zu aktualisieren
            favoritesRecyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
                override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                    super.onScrollStateChanged(recyclerView, newState)
                    if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                        val layoutManager = recyclerView.layoutManager as LinearLayoutManager
                        val position = layoutManager.findFirstVisibleItemPosition()
                        updatePageIndicators(position)
                    }
                }
            })


            searchResultAdapter = SearchResultAdapter(mutableListOf(), this)

            searchResultsRecyclerView.layoutManager = LinearLayoutManager(this)
            searchResultsRecyclerView.adapter = searchResultAdapter

            searchEditText.setOnEditorActionListener { v, actionId, event ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH ||
                    (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
                ) {
                    val query = searchEditText.text.toString().trim()
                    if (query.isNotBlank()) {
                        performCombinedSearchAsync(query)
                    }
                    val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                    imm.hideSoftInputFromWindow(v.windowToken, 0)
                    true
                } else {
                    false
                }
            }

            searchEditText.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    val query = s?.toString() ?: ""

                    searchRunnable?.let { searchHandler.removeCallbacks(it) }

                    if (query.isNotBlank()) {
                        searchResultsRecyclerView.visibility = View.VISIBLE
                        favoritesRecyclerView.visibility = View.GONE // Favoriten-RecyclerView ausblenden
                        pageIndicatorContainer.visibility = View.GONE // Indikatoren ausblenden
                        searchRunnable = Runnable {
                            Log.d(tag, "Debounced search triggered for query: $query")
                            performCombinedSearchAsync(query)
                        }
                        searchHandler.postDelayed(searchRunnable!!, 200)
                        settingsIcon.visibility = View.GONE// Einstellungen No2
                    } else {
                        searchResultAdapter?.updateResults(mutableListOf())
                        searchResultsRecyclerView.visibility = View.GONE
                        favoritesRecyclerView.visibility = View.VISIBLE // Favoriten-RecyclerView einblenden
                        loadFavoriteApps() // Favoriten laden und Indikatoren aktualisieren
                        settingsIcon.visibility = View.VISIBLE// Einstellungen No3
                    }
                }
                override fun afterTextChanged(s: Editable?) {}
            })

            // Setze den initialen Zustand für die Animation
            overlayView?.alpha = 0f

            // Wenn Taskleistenmodus an ist, die Bar von unten ausfahren

            if (!isAutoKeyboardEnabled) {
                overlayView?.translationY = -50.dpToPx().toFloat()
            }
            else overlayView?.translationY = 50.dpToPx().toFloat()

            params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    WindowManager.LayoutParams.TYPE_PHONE
                },
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )

            // Laden der gespeicherten Y-Position
            val savedY = settingsSharedPreferences.getInt("overlay_y_position", 0)
            params!!.y = savedY


            windowManager?.addView(overlayView, params)


            showOverlayAnimated()

            // Sicherstellen, dass der Favoriten-Container beim Start sichtbar ist und die Favoriten geladen werden.
            favoritesRecyclerView.visibility = View.VISIBLE
            searchResultsRecyclerView.visibility = View.GONE
            loadFavoriteApps() // Hier wird auch updatePageIndicators aufgerufen

            if (!isAutoKeyboardEnabled) {
                searchEditText.postDelayed({
                    searchEditText.requestFocus()
                    try {
                        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                        imm.showSoftInput(searchEditText, InputMethodManager.SHOW_IMPLICIT)
                    } catch (e: Exception) {
                        Log.e(tag, "Fehler: ${e.message}")
                    }
                }, 300)
            }


            (overlayView as? DraggableOverlayLayout)?.setupDrag(
                windowManager = windowManager!!,
                params = params!!,
                sharedPrefs = settingsSharedPreferences,
                onHideRequested = {
                    val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                    imm.hideSoftInputFromWindow(searchEditText.windowToken, 0)
                    hideOverlayAnimated()
                }
            )
        }
    }

    // Der Service wird nur per startService gestartet, nicht gebunden
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        Log.d(tag, "OverlayService onDestroy")
        windowManager?.removeView(overlayView)
        serviceJob.cancel()
        searchRunnable?.let { searchHandler.removeCallbacks(it) }
        searchJob?.cancel()

    }

    // Implementierung des SearchResultAdapter.OnItemClickListener Interfaces
    override fun onItemClick(result: SearchResult, action: ItemClickAction) {
        when (action) {
            ItemClickAction.OPEN -> {
                Log.d(tag, "Item Clicked: ${result.displayName}")
                when (result.type) {
                    SearchResultType.APP -> openApp(result.identifier)
                    SearchResultType.CONTACT -> openContactDetails(result.displayName, result.contactId, result.lookupKey)
                    SearchResultType.SETTING -> openSetting(result.identifier)
                }
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(searchEditText.windowToken, 0)
                hideOverlayAnimated()
            }
            ItemClickAction.TOGGLE_FAVORITE -> {
                if (result.type == SearchResultType.APP) {
                    val packageName = result.identifier
                    if (isFavoriteApp(packageName)) {
                        removeFavoriteApp(packageName)
                    } else {
                        addFavoriteApp(packageName)
                    }
                } else {
                    Toast.makeText(this, getString(R.string.overlay_only_apps_favorites), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }


    override fun onFavoriteAppClick(appInfo: AppInfo) {
        Log.d(tag, "Favorite App Clicked: ${appInfo.appName}")
        openApp(appInfo.packageName)
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(searchEditText.windowToken, 0)
        hideOverlayAnimated()
    }


    override fun onRemoveFavoriteClick(appInfo: AppInfo) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.remove_favorite_title))
            .setMessage(getString(R.string.remove_favorite_message, appInfo.appName))
            .setPositiveButton(getString(R.string.remove_favorite_confirm)) { dialog, _ ->
                removeFavoriteApp(appInfo.packageName)
                dialog.dismiss()
            }
            .setNegativeButton(getString(R.string.Contactpermissiondialog_4)) { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    // --- HILFSFUNKTIONEN FÜR DIE SUCHE ---

    private fun performCombinedSearchAsync(query: String) {
        searchJob?.cancel()

        searchJob = serviceScope.launch {
            try {
                val appResultsDeferred = async(Dispatchers.IO) { performAppSearch(query) }
                val contactResultsDeferred = async(Dispatchers.IO) { performContactSearch(query) }
                val settingResultsDeferred = async(Dispatchers.Default) { performSettingsSearch(query) }

                val appSearchResults = appResultsDeferred.await()
                val contactSearchResults = contactResultsDeferred.await()
                val settingMatches = settingResultsDeferred.await()

                withContext(Dispatchers.Main) {
                    val combinedResults = mutableListOf<SearchResult>()
                    combinedResults.addAll(appSearchResults)
                    combinedResults.addAll(contactSearchResults)

                    for ((settingDisplayName, settingAction) in settingMatches) {
                        combinedResults.add(
                            SearchResult(
                                SearchResultType.SETTING,
                                getString(R.string.search_result_setting, settingDisplayName),
                                settingAction,
                                0L,
                                null,
                                false
                            )
                        )
                    }

                    combinedResults.sortBy {
                        when (it.type) {
                            SearchResultType.APP -> 1
                            SearchResultType.CONTACT -> 2
                            SearchResultType.SETTING -> 3
                        }
                    }

                    searchResultAdapter?.updateResults(combinedResults)
                    Log.d(tag, "Suchergebnisse aktualisiert: ${combinedResults.size} Elemente.")

                    if (combinedResults.size == 1 && query.isNotBlank()) {
                        val singleResult = combinedResults.first()
                        Log.d(tag, "Nur ein Ergebnis gefunden: '${singleResult.displayName}'. Versuche, automatisch zu öffnen.")

                        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                        imm.hideSoftInputFromWindow(searchEditText.windowToken, 0)

                        launch {
                            kotlinx.coroutines.delay(100)

                            val success = when (singleResult.type) {
                                SearchResultType.APP -> try { openApp(singleResult.identifier); true } catch (e: Exception) { false }
                                SearchResultType.CONTACT -> try { openContactDetails(singleResult.displayName, singleResult.contactId, singleResult.lookupKey); true } catch (e: Exception) { false }
                                SearchResultType.SETTING -> try { openSetting(singleResult.identifier); true } catch (e: Exception) { false }
                            }

                            if (success) {
                                hideOverlayAnimated()
                            } else {
                                Log.e(tag, "Fehler beim automatischen Öffnen von '${singleResult.displayName}', Overlay bleibt offen.")
                                Toast.makeText(this@OverlayService, getString(R.string.error_opening, singleResult.displayName), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) {
                    Log.d(tag, "Suchjob abgebrochen für Query: $query")
                } else {
                    Log.e(tag, "Fehler bei asynchroner Suche: ${e.message}", e)
                    Toast.makeText(this@OverlayService, getString(R.string.error_search, e.message), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun findContactsAppPackage(): String? {
        val intent = Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI)
        val resolveInfoList = packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)

        Log.d(tag, "findContactsAppPackage: Found ${resolveInfoList.size} activities for Contacts intent.")
        for (info in resolveInfoList) {
            Log.d(tag, "  Activity: ${info.activityInfo.packageName}/${info.activityInfo.name}")
        }

        val prioritizedKeywords = listOf("contacts", "dialer", "telefon", "phone")
        val prioritizedPackages = resolveInfoList.filter {
            prioritizedKeywords.any { keyword ->
                it.activityInfo.packageName.contains(keyword, ignoreCase = true) ||
                        it.activityInfo.name.contains(keyword, ignoreCase = true)
            }
        }.map { it.activityInfo.packageName }

        if (prioritizedPackages.isNotEmpty()) {
            val mostPrioritized = prioritizedPackages.first()
            Log.d(tag, "Found prioritized contacts package: $mostPrioritized (from keywords: $prioritizedKeywords)")
            return mostPrioritized
        }

        val defaultResolveInfo = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        val defaultPackage = defaultResolveInfo?.activityInfo?.packageName
        if (defaultPackage != null) {
            Log.d(tag, "Found default contacts package via resolveActivity: $defaultPackage")
            return defaultPackage
        }

        val firstFoundPackage = resolveInfoList.firstOrNull()?.activityInfo?.packageName
        if (firstFoundPackage != null) {
            Log.d(tag, "No prioritized or default contacts package found, returning first found: $firstFoundPackage")
        } else {
            Log.d(tag, "No suitable contacts app package found.")
        }
        return firstFoundPackage
    }


    // Lädt alle startbaren Apps mit EINER PackageManager-Abfrage (läuft auf Dispatchers.IO).
    // Wirft nie, da ein Fehler hier sonst die gesamte Suche (und damit die App) abstürzen ließe.
    private fun loadInstalledAppCache(): List<CachedAppItem> {
        return try {
            val pm = packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(launcherIntent, 0)
                .distinctBy { it.activityInfo.packageName }
                .map { resolveInfo ->
                    val label = resolveInfo.loadLabel(pm).toString()
                    CachedAppItem(resolveInfo.activityInfo.packageName, label, label.lowercase())
                }
        } catch (e: Exception) {
            Log.e(tag, "Fehler beim Laden der installierten Apps: ${e.message}", e)
            emptyList()
        }
    }

    private suspend fun performAppSearch(query: String): List<SearchResult> {
        val apps = installedAppsDeferred.await()
        val lowerCaseQuery = query.lowercase()
        val filteredApps = apps.filter { it.lowerCaseAppName.contains(lowerCaseQuery) }
        Log.d(tag, "App search for '$query' found ${filteredApps.size} results.")
        return filteredApps.map { app ->
            SearchResult(
                SearchResultType.APP,
                getString(R.string.search_result_app, app.appName),
                app.packageName,
                0L,
                null,
                isFavoriteApp(app.packageName)
            )
        }
    }

    private fun openApp(packageName: String) {
        try {
            val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                launchIntentViaTrampoline(launchIntent, "Fehler beim Starten von App '$packageName': ")
            } else {
                Toast.makeText(this, getString(R.string.error_app_cannot_start, packageName), Toast.LENGTH_SHORT).show()
                Log.w(tag, "Launch-Intent für App '$packageName' ist null.")
            }
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.error_app_start, packageName, e.message), Toast.LENGTH_SHORT).show()
            Log.e(tag, "Allgemeiner Fehler beim Starten von App '$packageName': ${e.message}", e)
        }
    }

    private fun performContactSearch(query: String): List<SearchResult> {
        // Ohne Kontakt-Berechtigung würde query() eine SecurityException werfen und die Suche abstürzen lassen
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            Log.d(tag, "Contact search skipped: READ_CONTACTS not granted.")
            return emptyList()
        }

        val contactResults = mutableListOf<SearchResult>()
        val contentResolver = contentResolver

        val projection = arrayOf(
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.LOOKUP_KEY
        )

        // CONTENT_FILTER_URI: der Provider übernimmt das Matching (Groß-/Kleinschreibung, Umlaute, keine LIKE-Wildcards)
        val filterUri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(query))
        val cursor = try {
            contentResolver.query(
                filterUri,
                projection,
                null,
                null,
                null
            )
        } catch (e: SecurityException) {
            Log.w(tag, "Contact search failed: missing permission.", e)
            return emptyList()
        }

        cursor?.use {
            val nameColumnIndex = it.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
            val idColumnIndex = it.getColumnIndex(ContactsContract.Contacts._ID)
            val lookupKeyColumnIndex = it.getColumnIndex(ContactsContract.Contacts.LOOKUP_KEY)

            if (nameColumnIndex != -1 && idColumnIndex != -1 && lookupKeyColumnIndex != -1) {
                while (it.moveToNext()) {
                    val name = it.getString(nameColumnIndex)
                    val id = it.getLong(idColumnIndex)
                    val lookupKey = it.getString(lookupKeyColumnIndex)

                    if (name != null && name.isNotBlank()) {
                        contactResults.add(
                            SearchResult(
                                SearchResultType.CONTACT,
                                getString(R.string.search_result_contact, name),
                                name,
                                id,
                                lookupKey
                            )
                        )
                    }
                }
            } else {
                Log.w(tag, "DISPLAY_NAME_PRIMARY, _ID, or LOOKUP_KEY column not found in contacts cursor.")
            }
        }
        Log.d(tag, "Contact search for '$query' found ${contactResults.size} results.")
        return contactResults
    }

    private fun openContactDetails(contactName: String, contactId: Long, lookupKey: String?) {
        try {
            val contactUri: Uri? = if (lookupKey != null) {
                ContactsContract.Contacts.getLookupUri(contactId, lookupKey)
            } else if (contactId != -1L) {
                ContactsContract.Contacts.getLookupUri(contactId, null)
            } else {
                null
            }

            if (contactUri != null) {
                val intent = Intent(Intent.ACTION_VIEW, contactUri)
                intent.setDataAndType(contactUri, ContactsContract.Contacts.CONTENT_ITEM_TYPE)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

                Log.d(tag, "openContactDetails: Versuch (Standard-Intent): Öffnen mit URI $contactUri und MIME-Type.")
                launchIntentViaTrampoline(intent, "openContactDetails: Fehler beim Öffnen des Kontakts mit URI $contactUri: ")
                return
            } else {
                Log.w(tag, "openContactDetails: Weder ID noch LookupKey für '$contactName' verfügbar. Versuche Fallback zur Namenssuche.")
            }

            val uriByName = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(contactName))
            val fallbackIntent = Intent(Intent.ACTION_VIEW, uriByName)
            fallbackIntent.setDataAndType(uriByName, ContactsContract.Contacts.CONTENT_TYPE)
            fallbackIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            Log.d(tag, "openContactDetails: Fallback-Versuch (Namenssuche): Öffnen mit URI $uriByName und MIME-Type.")
            launchIntentViaTrampoline(fallbackIntent, "openContactDetails: Letzter Versuch (Namenssuche) fehlgeschlagen für Kontakt '$contactName': ")

        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, getString(R.string.error_contact_no_app, contactName), Toast.LENGTH_SHORT).show()
            Log.e(tag, "openContactDetails: ActivityNotFoundException für Kontakt '$contactName': ${e.message}. Kontakt konnte nicht geöffnet werden.", e)
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.error_contact_open, contactName, e.message), Toast.LENGTH_SHORT).show()
            Log.e(tag, "openContactDetails: Allgemeiner Fehler beim Öffnen von Kontakt '$contactName': ${e.message}", e)
        }
    }


    // Liefert Paare aus lokalisiertem Anzeigenamen und Settings-Action
    private fun performSettingsSearch(query: String): List<Pair<String, String>> {
        val settingsEntries = listOf(
            R.string.setting_name_wifi to Settings.ACTION_WIFI_SETTINGS,
            R.string.setting_name_bluetooth to Settings.ACTION_BLUETOOTH_SETTINGS,
            R.string.setting_name_display to Settings.ACTION_DISPLAY_SETTINGS,
            R.string.setting_name_sound to Settings.ACTION_SOUND_SETTINGS,
            R.string.setting_name_storage to Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
            R.string.setting_name_battery to Settings.ACTION_BATTERY_SAVER_SETTINGS,
            R.string.setting_name_network to Settings.ACTION_WIRELESS_SETTINGS,
            R.string.setting_name_data_usage to Settings.ACTION_DATA_USAGE_SETTINGS,
            R.string.setting_name_app_info to Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            R.string.setting_name_apps to Settings.ACTION_APPLICATION_SETTINGS,
            R.string.setting_name_location to Settings.ACTION_LOCATION_SOURCE_SETTINGS,
            R.string.setting_name_security to Settings.ACTION_SECURITY_SETTINGS,
            R.string.setting_name_language to Settings.ACTION_LOCALE_SETTINGS,
            R.string.setting_name_date to Settings.ACTION_DATE_SETTINGS,
            R.string.setting_name_device_info to Settings.ACTION_DEVICE_INFO_SETTINGS,
            R.string.setting_name_accessibility to Settings.ACTION_ACCESSIBILITY_SETTINGS,
            R.string.setting_name_developer to Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
            R.string.setting_name_privacy to Settings.ACTION_PRIVACY_SETTINGS,
            R.string.setting_name_home to Settings.ACTION_HOME_SETTINGS,
            R.string.setting_name_keyboard to Settings.ACTION_INPUT_METHOD_SETTINGS,
            R.string.setting_name_printing to Settings.ACTION_PRINT_SETTINGS,
            R.string.setting_name_nfc to Settings.ACTION_NFC_SETTINGS,
            R.string.setting_name_vpn to Settings.ACTION_VPN_SETTINGS,
            R.string.setting_name_notifications to Settings.ACTION_APP_NOTIFICATION_SETTINGS
        ).map { (nameResId, action) -> getString(nameResId) to action }

        // Verglichen werden der lokalisierte Name und das Action-Kernwort (siehe matchSettings)
        val settingsMatches = matchSettings(settingsEntries, query).filter { (_, action) ->
            Intent(action).resolveActivity(packageManager) != null
        }
        Log.d(tag, "Settings search for '$query' found ${settingsMatches.size} results.")
        return settingsMatches
    }

    private fun openSetting(action: String) {
        try {
            val intent = Intent(action)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            launchIntentViaTrampoline(intent, "Fehler beim Öffnen von Einstellung '$action': ")
        } catch (e: Exception) {
            Toast.makeText(this, getString(R.string.error_setting_open, action), Toast.LENGTH_SHORT).show()
            Log.e(tag, "Allgemeiner Fehler beim Öffnen von Einstellung '$action': ${e.message}", e)
        }
    }


    // ANPASSUNG: Geänderte Speichermethode von Set<String> zu einem kommagetrennten String
    // Gibt eine unveränderliche Liste zurück; Änderungen erzeugen immer eine neue Liste (siehe saveFavoritePackages)
    private fun getSavedFavoritePackages(): List<String> {
        cachedFavoritesList?.let { return it }

        val favoritesString = favoriteSharedPreferences.getString(FAVORITES_KEY, null)
        Log.d(tag, "FAV_LADE_DEBUG: favoritesString aus Prefs: $favoritesString")

        // Gemeinsames Format mit AddFavoritesActivity (siehe SearchLogic.kt)
        val packageList = parseFavorites(favoritesString)
        cachedFavoritesSet = packageList.toSet()
        cachedFavoritesList = packageList
        Log.d(tag, "FAV_LADE_DEBUG: Paket-Liste nach Bereinigung: $packageList")
        return packageList
    }

    private fun saveFavoritePackages(favorites: List<String>) {
        val favoritesCopy = favorites.toList()
        favoriteSharedPreferences.edit { putString(FAVORITES_KEY, serializeFavorites(favoritesCopy)) }
        cachedFavoritesSet = favoritesCopy.toSet()
        cachedFavoritesList = favoritesCopy
    }

    private fun addFavoriteApp(packageName: String) {
        val currentFavorites = getSavedFavoritePackages()
        if (!currentFavorites.contains(packageName)) {
            saveFavoritePackages(currentFavorites + packageName)
            Toast.makeText(this, getString(R.string.Favorites_3), Toast.LENGTH_SHORT).show()
            loadFavoriteApps()
        } else {
            Toast.makeText(this, getString(R.string.Favorites_4), Toast.LENGTH_SHORT).show()
        }
    }

    private fun removeFavoriteApp(packageName: String) {
        val currentFavorites = getSavedFavoritePackages()
        if (currentFavorites.contains(packageName)) {
            saveFavoritePackages(currentFavorites.filter { it != packageName })
            Toast.makeText(this, getString(R.string.Favorites_1), Toast.LENGTH_SHORT).show()
            loadFavoriteApps()
        } else {
            Toast.makeText(this, getString(R.string.Favorites_2), Toast.LENGTH_SHORT).show()
        }
    }

    private fun isFavoriteApp(packageName: String): Boolean {
        if (cachedFavoritesSet == null) {
            getSavedFavoritePackages()
        }
        return cachedFavoritesSet?.contains(packageName) ?: false
    }

    private fun loadFavoriteApps() {
        Log.d(tag, "Lade Favoriten-Apps...")
        serviceScope.launch {
            val allFavoriteAppInfos = mutableListOf<AppInfo>()
            val packagesToRemove = mutableListOf<String>()

            val allFavoritePackages = getSavedFavoritePackages()

            withContext(Dispatchers.IO) {
                for (packageName in allFavoritePackages) {
                    try {
                        val appInfo = packageManager.getApplicationInfo(packageName, 0)
                        val appName = packageManager.getApplicationLabel(appInfo).toString()
                        val appIcon = packageManager.getApplicationIcon(appInfo)
                        allFavoriteAppInfos.add(AppInfo(packageName, appName, appIcon, true))
                    } catch (e: PackageManager.NameNotFoundException) {
                        Log.w(tag, "Favoriten-App '$packageName' nicht gefunden, markiere sie zum Entfernen.", e)
                        packagesToRemove.add(packageName)
                    }
                }
            }

            if (packagesToRemove.isNotEmpty()) {
                val packagesToRemoveSet = packagesToRemove.toSet()
                saveFavoritePackages(getSavedFavoritePackages().filter { it !in packagesToRemoveSet })
                loadFavoriteApps()
                return@launch
            }

            val sharedPref = getSharedPreferences("taskbar_settings", Context.MODE_PRIVATE)
            val isSwitchActive = sharedPref.getBoolean("auto_keyboard", false)
            Log.d("SearchApp", "Switch ist: $isSwitchActive - Limit gesetzt auf: ${if (isSwitchActive) 7 else 4}")

            val favoritesLimit = if (isSwitchActive) 7 else 4
            val favoritePages = allFavoriteAppInfos.chunked(favoritesLimit)
            favoritePagesAdapter?.updatePages(favoritePages)

            if (favoritePages.isEmpty()) {
                favoritesRecyclerView.visibility = View.GONE
                pageIndicatorContainer.visibility = View.GONE
            } else {
                favoritesRecyclerView.visibility = View.VISIBLE
                pageIndicatorContainer.visibility = View.VISIBLE
                updatePageIndicators(0)
            }
        }
    }

    // ANPASSUNG: dpToPx() als Extension Function für Context
    private fun Int.dpToPx(): Int {
        return (this * resources.displayMetrics.density).toInt()
    }

    private fun updatePageIndicators(currentPage: Int) {
        pageIndicatorContainer.removeAllViews()
        val pageCount = favoritePagesAdapter?.itemCount ?: 0

        if (pageCount <= 1) { // Keine Indikatoren, wenn nur eine Seite
            pageIndicatorContainer.visibility = View.GONE
            return
        }

        val indicatorSize = 6.dpToPx()
        val indicatorMargin = 4.dpToPx()

        for (i in 0 until pageCount) {
            val indicator = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(indicatorSize, indicatorSize).apply {
                    setMargins(indicatorMargin, 0, indicatorMargin, 0)
                }
                background = if (i == currentPage) {
                    resources.getDrawable(R.drawable.page_indicator_active, theme) // Aktiver Punkt
                } else {
                    resources.getDrawable(R.drawable.page_indicator_inactive, theme) // Inaktiver Punkt
                }
            }
            pageIndicatorContainer.addView(indicator)
        }
    }



    private fun launchIntentViaTrampoline(intent: Intent, errorMessagePrefix: String) {
        try {
            val pendingIntent = android.app.PendingIntent.getActivity(
                this,
                0,
                intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
            )
            pendingIntent.send()
            Log.d(tag, "Intent erfolgreich via PendingIntent/Trampoline gestartet.")
        } catch (e: Exception) {
            Log.e(tag, "${errorMessagePrefix}Fehler beim Starten via Trampoline: ${e.message}", e)
            Toast.makeText(this, getString(R.string.error_launch_failed, e.message), Toast.LENGTH_SHORT).show()
            if (e is ActivityNotFoundException) {
                Log.e(tag, "ActivityNotFoundException: Keine passende App/Activity gefunden.")
            }
        }
    }

    private fun showOverlayAnimated() {
        Handler(Looper.getMainLooper()).postDelayed({

            overlayView?.animate()
                ?.alpha(1f)
                ?.translationY(0f)
                ?.setDuration(300)
                ?.setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationStart(animation: Animator) {
                        overlayView?.visibility = View.VISIBLE
                    }
                })
                ?.start()



        }, 250)

    }

    private fun hideOverlayAnimated() {
        overlayView?.animate()
            ?.alpha(0f)
            ?.translationY(-50.dpToPx().toFloat())
            ?.setDuration(300)
            ?.setListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    stopSelf()
                }
            })

    }


}

