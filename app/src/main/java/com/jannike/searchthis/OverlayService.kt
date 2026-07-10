package com.jannike.searchthis

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.animation.Animator // Import für Animator
import android.animation.AnimatorListenerAdapter // Import für AnimatorListenerAdapter
import android.app.ActivityOptions
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipDescription
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.DragEvent
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper // Import für PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import android.view.accessibility.AccessibilityEvent // Hinzugefügt: Import für AccessibilityEvent
import com.google.android.material.materialswitch.MaterialSwitch
import androidx.core.content.edit

// Definiere die maximale Anzahl von Favoriten pro Seite


class OverlayService : AccessibilityService(), SearchResultAdapter.OnItemClickListener, FavoriteItemClickListener {

    private val tag = "OverlayService"
    private var overlayView: View? = null
    private var windowManager: WindowManager? = null
    private lateinit var searchEditText: EditText
    private var searchResultAdapter: SearchResultAdapter? = null
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)
    private val searchHandler = Handler(Looper.getMainLooper())
    private var searchRunnable: Runnable? = null
    private var searchJob: Job? = null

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

    private var initialViewY: Int = 0
    private var initialY: Int = 0
    private var isDragging = false    // Flag, um zu steuern, ob wir gerade ziehen
    private var dragStartedInArea = false // NEU: Flag, ob der Drag im korrekten Bereich gestartet wurde
    private val touchSlop: Int by lazy { ViewConfiguration.get(applicationContext).scaledTouchSlop }
    private var lastX = 0f


    private var params: WindowManager.LayoutParams? = null

    private lateinit var settingsIcon: ImageView // Einstellungen No1


    override fun onCreate() {
        super.onCreate()
        Log.d(tag, "OverlayService onCreate")

        favoriteSharedPreferences = getSharedPreferences(FAVORITES_PREFS_NAME, MODE_PRIVATE)

        settingsSharedPreferences = getSharedPreferences("SearchThisPrefs", MODE_PRIVATE)



        val keyboardSwitch = overlayView?.findViewById<MaterialSwitch>(R.id.Taskbar_Switch)

        favoriteSharedPreferences = getSharedPreferences(FAVORITES_PREFS_NAME, MODE_PRIVATE)
        settingsSharedPreferences = getSharedPreferences("SearchThisPrefs", MODE_PRIVATE)
        val sharedPref = getSharedPreferences("taskbar_settings", MODE_PRIVATE)

        val isAutoKeyboardEnabled = sharedPref.getBoolean("auto_keyboard", false)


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


// Die Positionen der Suchleiste und Favoriten abrufen, um sie später zu prüfen
            val searchRect = Rect()
            searchEditText.getHitRect(searchRect)
            val favoritesRect = Rect()
            favoritesRecyclerView.getHitRect(favoritesRect)

            overlayView?.post {
                val searchRect = Rect()
                searchEditText.getHitRect(searchRect)
                val favoritesRect = Rect()
                favoritesRecyclerView.getHitRect(favoritesRect)

                overlayView?.setOnTouchListener { v, event ->
                    val params = overlayView?.layoutParams as? WindowManager.LayoutParams
                    if (params == null) return@setOnTouchListener false

                    val isTouchInDragArea = searchRect.contains(event.x.toInt(), event.y.toInt()) ||
                            favoritesRect.contains(event.x.toInt(), event.y.toInt())

                    when (event.action) {

                        // 1. ACTION_DOWN: Prüfen, ob wir ziehen dürfen
                        MotionEvent.ACTION_DOWN -> {
                            // Nur wenn der Touch im Zieh-Bereich startet, setzen wir die Flags
                            if (isTouchInDragArea) {
                                initialY = event.rawY.toInt()
                                initialViewY = params.y
                                lastX = event.rawX
                                isDragging = false // Status zurücksetzen
                                dragStartedInArea = true // WICHTIG: Erlaubnis zum Ziehen speichern
                                return@setOnTouchListener true
                            } else {
                                // Wenn außerhalb des Ziehbereichs gestartet, sofort beenden/schließen
                                dragStartedInArea = false
                                val imm =
                                    getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                                imm.hideSoftInputFromWindow(searchEditText.windowToken, 0)
                                hideOverlayAnimated()
                                return@setOnTouchListener true
                            }
                        }

                        // 2. ACTION_MOVE: Ziehen fortsetzen, wenn erlaubt (unabhängig von aktueller Fingerposition)
                        MotionEvent.ACTION_MOVE -> {
                            // Nur weiterziehen, wenn der Drag im korrekten Bereich gestartet wurde
                            if (!dragStartedInArea) return@setOnTouchListener false

                            val currentRawY = event.rawY.toInt()
                            val currentRawX = event.rawX

                            val dy = currentRawY - initialY
                            val dx = currentRawX - lastX

                            if (!isDragging) {
                                // Wir starten den Drag erst, wenn die Slop-Toleranz überschritten ist
                                if (Math.abs(dy) > touchSlop && Math.abs(dy) > Math.abs(dx)) {
                                    isDragging = true
                                }
                                return@setOnTouchListener true
                            }

                            // Wenn isDragging true ist, bewegen wir die View
                            if (isDragging) {
                                var newY = initialViewY + dy

                                // Begrenzung der Bewegung
                                val displayMetrics = applicationContext.resources.displayMetrics
                                val screenHeight = displayMetrics.heightPixels
                                val minLimit = -10000
                                val maxLimit = screenHeight - (overlayView?.height ?: 0)

                                newY = newY.coerceIn(minLimit, maxLimit)

                                params.y = newY
                                windowManager?.updateViewLayout(overlayView, params)
                                return@setOnTouchListener true
                            }
                            return@setOnTouchListener true
                        }

                        // 3. ACTION_UP: Speichern und Status zurücksetzen
                        MotionEvent.ACTION_UP -> {
                            // Speichern nur, wenn tatsächlich gezogen wurde
                            if (isDragging) {
                                settingsSharedPreferences.edit()
                                    .putInt("overlay_y_position", params.y)
                                    .apply()
                            }
                            isDragging = false
                            dragStartedInArea = false // Status zurücksetzen
                            return@setOnTouchListener true
                        }

                        // 4. Andere Events
                        else -> return@setOnTouchListener false
                    }
                }

            }
        }
    }

    override fun onServiceConnected() {
        Log.d(tag, "onServiceConnected")
        val info = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPES_ALL_MASK
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
        }
        this.serviceInfo = info
    }

    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) {
        // Nicht benötigt für diese App-Logik, aber muss implementiert werden
    }

    override fun onInterrupt() {
        Log.d(tag, "onInterrupt")
    }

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
                    Toast.makeText(this, "Nur Apps können zu Favoriten hinzugefügt werden.", Toast.LENGTH_SHORT).show()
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
            .setTitle("Favorit entfernen?")
            .setMessage("Möchten Sie ${appInfo.appName} wirklich aus Ihren Favoriten entfernen?")
            .setPositiveButton("Entfernen") { dialog, _ ->
                removeFavoriteApp(appInfo.packageName)
                dialog.dismiss()
            }
            .setNegativeButton("Abbrechen") { dialog, _ ->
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

                val appPackageNames = appResultsDeferred.await()
                val contactSearchResults = contactResultsDeferred.await()
                val settingActions = settingResultsDeferred.await()

                withContext(Dispatchers.Main) {
                    val combinedResults = mutableListOf<SearchResult>()

                    for (appPackageName in appPackageNames) {
                        try {
                            val appInfo = packageManager.getApplicationInfo(appPackageName, 0)
                            if (appInfo != null) {
                                val appName = packageManager.getApplicationLabel(appInfo).toString()
                                combinedResults.add(
                                    SearchResult(
                                        SearchResultType.APP,
                                        "App: $appName",
                                        appPackageName,
                                        0L,
                                        null,
                                        isFavoriteApp(appPackageName)
                                    )
                                )
                                Log.d(tag, "Added App: $appName, Package: $appPackageName, Is Favorite: ${isFavoriteApp(appPackageName)}")
                            }
                        } catch (e: PackageManager.NameNotFoundException) {
                            Log.w(tag, "App '$appPackageName' nicht gefunden während der Suche, wird übersprungen.")
                        }
                    }

                    combinedResults.addAll(contactSearchResults)

                    for (settingAction in settingActions) {
                        val settingDisplayName = settingAction.removePrefix("android.settings.").replace("_", " ").capitalizeWords()
                        combinedResults.add(
                            SearchResult(
                                SearchResultType.SETTING,
                                "Einstellung: $settingDisplayName",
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
                                Toast.makeText(this@OverlayService, "Fehler beim Öffnen von ${singleResult.displayName}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) {
                    Log.d(tag, "Suchjob abgebrochen für Query: $query")
                } else {
                    Log.e(tag, "Fehler bei asynchroner Suche: ${e.message}", e)
                    Toast.makeText(this@OverlayService, "Fehler bei der Suche: ${e.message}", Toast.LENGTH_SHORT).show()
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


    private fun performAppSearch(query: String): List<String> {
        val packageManager = applicationContext.packageManager
        val apps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
        val filteredApps = mutableListOf<String>()

        val lowerCaseQuery = query.lowercase()

        for (app in apps) {
            try {
                val appName = packageManager.getApplicationLabel(app).toString()
                if (appName.lowercase().contains(lowerCaseQuery) &&
                    (packageManager.getLaunchIntentForPackage(app.packageName) != null)
                ) {
                    filteredApps.add(app.packageName)
                }
            } catch (e: Exception) {
                Log.e(tag, "Fehler beim Verarbeiten von App ${app.packageName}: ${e.message}")
            }
        }
        Log.d(tag, "App search for '$query' found ${filteredApps.size} results.")
        return filteredApps
    }

    private fun openApp(packageName: String) {
        try {
            val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                launchIntentViaTrampoline(launchIntent, "Fehler beim Starten von App '$packageName': ")
            } else {
                Toast.makeText(this, "App '$packageName' kann nicht gestartet werden.", Toast.LENGTH_SHORT).show()
                Log.w(tag, "Launch-Intent für App '$packageName' ist null.")
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Fehler beim Starten von App '$packageName': ${e.message}", Toast.LENGTH_SHORT).show()
            Log.e(tag, "Allgemeiner Fehler beim Starten von App '$packageName': ${e.message}", e)
        }
    }

    private fun performContactSearch(query: String): List<SearchResult> {
        val contactResults = mutableListOf<SearchResult>()
        val lowerCaseQuery = query.lowercase()
        val contentResolver = contentResolver

        val projection = arrayOf(
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.LOOKUP_KEY
        )

        val cursor = contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            projection,
            "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} LIKE ?",
            arrayOf("%$lowerCaseQuery%"),
            null
        )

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
                                "Kontakt: $name",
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
            Toast.makeText(this, "Fehler beim Öffnen von Kontakt '$contactName': Keine passende App gefunden.", Toast.LENGTH_SHORT).show()
            Log.e(tag, "openContactDetails: ActivityNotFoundException für Kontakt '$contactName': ${e.message}. Kontakt konnte nicht geöffnet werden.", e)
        } catch (e: Exception) {
            Toast.makeText(this, "openContactDetails: Allgemeiner Fehler beim Öffnen von Kontakt '$contactName': ${e.message}", Toast.LENGTH_SHORT).show()
            Log.e(tag, "openContactDetails: Allgemeiner Fehler beim Öffnen von Kontakt '$contactName': ${e.message}", e)
        }
    }


    private fun performSettingsSearch(query: String): List<String> {
        val settingsActions = mutableListOf<String>()
        val lowerCaseQuery = query.lowercase()

        val settingsMap = mapOf(
            "wlan" to Settings.ACTION_WIFI_SETTINGS,
            "bluetooth" to Settings.ACTION_BLUETOOTH_SETTINGS,
            "display" to Settings.ACTION_DISPLAY_SETTINGS,
            "ton" to Settings.ACTION_SOUND_SETTINGS,
            "speicher" to Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
            "akku" to Settings.ACTION_BATTERY_SAVER_SETTINGS,
            "netzwerk" to Settings.ACTION_WIRELESS_SETTINGS,
            "datenverbrauch" to Settings.ACTION_DATA_USAGE_SETTINGS,
            "app info" to Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            "apps" to Settings.ACTION_APPLICATION_SETTINGS,
            "standort" to Settings.ACTION_LOCATION_SOURCE_SETTINGS,
            "sicherheit" to Settings.ACTION_SECURITY_SETTINGS,
            "sprache" to Settings.ACTION_LOCALE_SETTINGS,
            "datum" to Settings.ACTION_DATE_SETTINGS,
            "über das telefon" to Settings.ACTION_DEVICE_INFO_SETTINGS,
            "bedienungshilfen" to Settings.ACTION_ACCESSIBILITY_SETTINGS,
            "entwicklereinstellungen" to Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
            "datenschutz" to Settings.ACTION_PRIVACY_SETTINGS,
            "launcher" to Settings.ACTION_HOME_SETTINGS,
            "tastatur" to Settings.ACTION_INPUT_METHOD_SETTINGS,
            "drucker" to Settings.ACTION_PRINT_SETTINGS,
            "nfc" to Settings.ACTION_NFC_SETTINGS,
            "vpn" to Settings.ACTION_VPN_SETTINGS,
            "benachrichtigungen" to Settings.ACTION_APP_NOTIFICATION_SETTINGS
        )

        for ((settingName, action) in settingsMap) {
            if (settingName.contains(lowerCaseQuery) || action.lowercase().contains(lowerCaseQuery)) {
                val intent = Intent(action)
                if (intent.resolveActivity(packageManager) != null) {
                    settingsActions.add(action)
                }
            }
        }
        Log.d(tag, "Settings search for '$query' found ${settingsActions.size} results.")
        return settingsActions
    }

    private fun openSetting(action: String) {
        try {
            val intent = Intent(action)
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            launchIntentViaTrampoline(intent, "Fehler beim Öffnen von Einstellung '$action': ")
        } catch (e: Exception) {
            Toast.makeText(this, "Einstellung '$action' nicht gefunden oder kann nicht geöffnet werden.", Toast.LENGTH_SHORT).show()
            Log.e(tag, "Allgemeiner Fehler beim Öffnen von Einstellung '$action': ${e.message}", e)
        }
    }


    // ANPASSUNG: Geänderte Speichermethode von Set<String> zu einem kommagetrennten String
    private fun getSavedFavoritePackages(): MutableList<String> {
        val favoritesString = favoriteSharedPreferences.getString(FAVORITES_KEY, null)
        // NEUES LOGGING: Was kommt aus den Prefs
        Log.d(tag, "FAV_LADE_DEBUG: favoritesString aus Prefs: $favoritesString")

        return if (favoritesString.isNullOrEmpty()) {
            mutableListOf()
        } else {
            // KORRIGIERT: Splitten, Leerzeichen entfernen (.trim()) und leere Einträge filtern (.filter)
            val packageList = favoritesString.split(",")
                .map { it.trim() }          // Leerzeichen entfernen
                .filter { it.isNotEmpty() } // Leere Strings entfernen (wichtig bei z.B. führendem Komma)
                .toMutableList()

            Log.d(tag, "FAV_LADE_DEBUG: Paket-Liste nach Bereinigung: $packageList")
            return packageList
        }
    }

    // ANPASSUNG: Geänderte Speichermethode von Set<String> zu einem kommagetrennten String
    private fun saveFavoritePackages(favorites: List<String>) {
        val favoritesString = favorites.joinToString(",")
        favoriteSharedPreferences.edit().putString(FAVORITES_KEY, favoritesString).apply()
    }

    // ANPASSUNG: Arbeitet jetzt mit der geordneten Liste
    private fun addFavoriteApp(packageName: String) {
        val currentFavorites = getSavedFavoritePackages()
        if (!currentFavorites.contains(packageName)) { // Prüfe, ob die App nicht bereits in der Liste ist
            currentFavorites.add(packageName) // Füge am Ende hinzu, um Reihenfolge zu wahren
            saveFavoritePackages(currentFavorites)
            Toast.makeText(this, "App zu Favoriten hinzugefügt.", Toast.LENGTH_SHORT).show()
            loadFavoriteApps() // Lade neu, um Anzeige zu aktualisieren
        } else {
            Toast.makeText(this, "App bereits in Favoriten.", Toast.LENGTH_SHORT).show()
        }
    }

    // ANPASSUNG: Arbeitet jetzt mit der geordneten Liste
    private fun removeFavoriteApp(packageName: String) {
        val currentFavorites = getSavedFavoritePackages()
        if (currentFavorites.remove(packageName)) { // Entferne aus der Liste
            saveFavoritePackages(currentFavorites)
            Toast.makeText(this, "App aus Favoriten entfernt.", Toast.LENGTH_SHORT).show()
            loadFavoriteApps() // Lade neu, um Anzeige zu aktualisieren
        } else {
            Toast.makeText(this, "App nicht in Favoriten gefunden.", Toast.LENGTH_SHORT).show()
        }
    }

    // ANPASSUNG: Prüft gegen die geordnete Liste
    private fun isFavoriteApp(packageName: String): Boolean { // Auf 'fun' geändert, da es von außen aufgerufen wird
        return getSavedFavoritePackages().contains(packageName)
    }

    // ANPASSUNG: Entfernt .sorted() und verwendet die gespeicherte Reihenfolge
    private fun loadFavoriteApps() {
        Log.d(tag, "Lade Favoriten-Apps...")
        // HIER WICHTIG: KEIN .sorted() MEHR AUFRUFEN! Die Reihenfolge kommt jetzt aus dem Speicher.
        val allFavoritePackages = getSavedFavoritePackages() // Gibt bereits eine Liste in der richtigen Reihenfolge zurück
        val allFavoriteAppInfos = mutableListOf<AppInfo>()

        // Liste der zu entfernenden Pakete, falls Apps deinstalliert wurden
        val packagesToRemove = mutableListOf<String>()

        for (packageName in allFavoritePackages) {
            try {
                val appInfo = packageManager.getApplicationInfo(packageName, 0)
                val appName = packageManager.getApplicationLabel(appInfo).toString()
                val appIcon = packageManager.getApplicationIcon(appInfo)
                // Passe den AppInfo-Konstruktor an deine Definition an.
                // Ich nehme an, er ist: AppInfo(packageName, appName, appIcon, launchIntent, isFavorite)
                allFavoriteAppInfos.add(AppInfo(packageName, appName, appIcon, packageManager.getLaunchIntentForPackage(packageName), true))
            } catch (e: PackageManager.NameNotFoundException) {
                Log.w(tag, "Favoriten-App '$packageName' nicht gefunden, markiere sie zum Entfernen.", e)
                packagesToRemove.add(packageName) // Füge zur Liste der zu entfernenden Pakete hinzu
            }
        }

        // Entferne alle markierten Apps NACHDEM die Iteration abgeschlossen ist
        if (packagesToRemove.isNotEmpty()) {
            val currentFavorites = getSavedFavoritePackages().toMutableList()
            currentFavorites.removeAll(packagesToRemove)
            saveFavoritePackages(currentFavorites)
            // Nach dem Entfernen und Speichern, die Favoriten erneut laden,
            // um sicherzustellen, dass die Anzeige dem neuen Zustand entspricht.
            loadFavoriteApps()
            return // Beende die aktuelle Ausführung, da loadFavoriteApps() sich selbst neu aufruft
        }

        //Neue Favoritenanzahl Logik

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
            updatePageIndicators(0) // Startseite auswählen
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
            Toast.makeText(this, "${errorMessagePrefix}Fehler: ${e.message}", Toast.LENGTH_SHORT).show()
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


    private fun String.capitalizeWords(): String =
        split(" ").joinToString(" ") { it.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() } }

    companion object {
        private fun Int.dpToPx(overlayService: OverlayService): Int {
            // 'resources' ist direkt im OverlayService (der ein Context ist) verfügbar
            return (this * overlayService.resources.displayMetrics.density).toInt()
        }
    }


}

