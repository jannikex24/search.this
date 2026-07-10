package com.jannike.searchthis

import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.jannike.searchthis.R.layout.activity_add_favorites
import androidx.core.content.edit
import android.util.Log

class AddFavoritesActivity : AppCompatActivity(), AppSelectionListener {

    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var appsRecyclerView: RecyclerView
    private lateinit var addButton: TextView // Füge dies hinzu, falls du es verwendest

    private val FAVORITES_PREFS_NAME = "favorite_app_packages"
    private val FAVORITES_KEY = "pinned_apps"
    private val TAG = "FAV_DEBUG"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(activity_add_favorites)

        appsRecyclerView = findViewById(R.id.appsRecyclerView)

        addButton = findViewById<TextView>(R.id.Add_button) // Korrekte Initialisierung
        val installedApps = loadInstalledApps()
        // Initialisierung von SharedPreferences (KEIN 'private' oder 'val' verwenden)
        sharedPreferences = getSharedPreferences(FAVORITES_PREFS_NAME, MODE_PRIVATE)

        appsRecyclerView.layoutManager = LinearLayoutManager(this)



        addButton.setOnClickListener {
            // 1. Alle Apps laden
            val installedApps = loadInstalledApps()

            // 2. Adapter einrichten (Beachten Sie das 'this', da die Activity den Listener implementiert)
            val adapter = AppSelectionAdapter(installedApps, this)
            appsRecyclerView.adapter = adapter
        }




    }

    // In der AddFavoritesActivity Klasse:

    override fun onAppSelected(packageName: String) {
        Log.d(TAG, "App ausgewählt: $packageName")
        addFavoriteApp(packageName)
    }

    override fun onAppLongPressed(packageName: String) {
        removeFavoriteApp(packageName)
    }

    private fun removeFavoriteApp(packageName: String) {
        val currentFavorites = getSavedFavoritePackages()
        val trimmedPackageName = packageName.trim()

        if (currentFavorites.remove(trimmedPackageName)) {
            // 1. Liste neu speichern
            saveFavoritePackages(currentFavorites)

            // 2. Benachrichtigung
            Toast.makeText(this, (getString(R.string.Favorites_1)), Toast.LENGTH_SHORT).show()

        } else {
            // Optionale Meldung, falls man eine App entfernt, die kein Favorit war
            Toast.makeText(this, (getString(R.string.Favorites_2)), Toast.LENGTH_SHORT).show()
        }
    }


    private fun loadInstalledApps(): List<AppInfo> {
        val pm = packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null)
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER)

        val resolveInfoList = pm.queryIntentActivities(mainIntent, 0)
        val appList = mutableListOf<AppInfo>()

        for (resolveInfo in resolveInfoList) {
            val packageName = resolveInfo.activityInfo.packageName

            // Eigene App herausfiltern (optional)
            if (packageName == applicationContext.packageName) continue

            val appName = resolveInfo.loadLabel(pm).toString()
            val appIcon = resolveInfo.loadIcon(pm)
            val launchIntent = pm.getLaunchIntentForPackage(packageName)

            // NEU: AppInfo mit allen benötigten Feldern erstellen
            appList.add(
                AppInfo(
                    packageName,
                    appName,
                    appIcon, // Wichtig: appIcon ist hier ein Drawable
                    launchIntent,
                    isFavorite = false
                )
            )
        }
        return appList.sortedBy { it.appName } // Statt return emptyList()
    }


    private fun getSavedFavoritePackages(): MutableList<String> {
        val favoritesString = sharedPreferences.getString(FAVORITES_KEY, null)
        Log.d(TAG, "Laden: favoritesString vor Split: $favoritesString")
        return if (favoritesString.isNullOrEmpty()) {
            mutableListOf()
        } else {
            // NEU: Verwenden Sie .map { it.trim() } um ALLE Leerzeichen zu entfernen
            val list = favoritesString.split(",")
                .map { it.trim() }
                .toMutableList()

            // Log, was nach dem Trimmen geladen wird
            Log.d(TAG, "Laden: Favoriten-Liste nach Trimmen: $list")
            return list
        }
    }

    private fun saveFavoritePackages(favorites: List<String>) {
        val favoritesString = favorites.joinToString(",")
        Log.d(TAG, "Speichern: favoritesString: $favoritesString")
        sharedPreferences.edit { putString(FAVORITES_KEY, favoritesString) }
    }

    private fun addFavoriteApp(packageName: String) {
        val trimmedPackageName = packageName.trim() // Paketnamen bereinigen
        Log.d(TAG, "Hinzufügen: Verarbeitetes Paket: $trimmedPackageName")
        val currentFavorites = getSavedFavoritePackages()

        if (!currentFavorites.contains(trimmedPackageName)) {
            currentFavorites.add(trimmedPackageName)
            saveFavoritePackages(currentFavorites)
            Toast.makeText(this, (getString(R.string.Favorites_3)), Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, (getString(R.string.Favorites_4)), Toast.LENGTH_SHORT).show()
        }
    }

}