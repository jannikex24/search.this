package com.jannike.searchthis

import AdjustHeightFragment
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2


class SetupWizardActivity : AppCompatActivity() {

    private lateinit var viewPagerSetup: ViewPager2
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_setup_wizard)

        viewPagerSetup = findViewById(R.id.setupViewPager)

        val fragments = listOf(
            WelcomeFragment(),
            PermissionsExplanationFragment(),
            PermissionsFragment(),
            TaskbarExplanationFragment(),
            AdjustHeightFragment(),
            SettingsExplanationFragment (),
            AppContainerExplanationFragment(),
            AssistantFragment(),
            SetupCompleteFragment()

        )
        val adapter = SetupPagerAdapter(this, fragments)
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
