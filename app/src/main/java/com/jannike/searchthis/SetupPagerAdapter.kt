package com.jannike.searchthis

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter

/**
 * Hält Fabriken statt fertiger Instanzen: FragmentStateAdapter verlangt in
 * createFragment() eine neue Instanz (z. B. nach Neuaufbau einer Seite).
 */
class SetupPagerAdapter(
    fragmentActivity: FragmentActivity,
    private val fragmentFactories: List<() -> Fragment>
) : FragmentStateAdapter(fragmentActivity) {

    override fun getItemCount(): Int = fragmentFactories.size

    override fun createFragment(position: Int): Fragment = fragmentFactories[position]()
}
