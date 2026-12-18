package com.jannike.searchthis

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.viewpager2.widget.ViewPager2


class SetupWizardActivity : AppCompatActivity() {

    private lateinit var viewPagerSetup: ViewPager2
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup_wizard)

        viewPagerSetup = findViewById(R.id.setupViewPager)

        val pages: List<() -> Fragment> = listOf(
            { WelcomeFragment() },
            { PermissionsExplanationFragment() },
            { PermissionsFragment.newInstance() },
            // Taskbar
            { VideoPageFragment.newInstance(R.layout.fragment_taskbar_explanation, R.id.animation_taskbar, R.raw.animation_taskbar) },
            // Höhe anpassen
            { VideoPageFragment.newInstance(R.layout.fragment_adjust_height, R.id.animation_adjust, R.raw.animation_adjust_height) },
            // Einstellungen
            { VideoPageFragment.newInstance(R.layout.fragment_settings_explanation, R.id.animation_settings, R.raw.animation_settings) },
            // App-Container / Favoriten
            { VideoPageFragment.newInstance(R.layout.fragment_appcontainer_explanation, R.id.animation_appcontainer, R.raw.animation_favorites) },
            // Assistent
            { VideoPageFragment.newInstance(R.layout.fragment_assistant, R.id.animation_assistant, R.raw.animation_assistant) },
            { SetupCompleteFragment() }
        )
        val adapter = SetupPagerAdapter(this, pages)
        viewPagerSetup.adapter = adapter
    }

    // Die goToNextPage() Funktion bleibt unverändert
    fun goToNextPage() {
        val currentItem = viewPagerSetup.currentItem
        if (currentItem < (viewPagerSetup.adapter?.itemCount ?: 0) - 1) {
            viewPagerSetup.currentItem = currentItem + 1
        }
    }
}
