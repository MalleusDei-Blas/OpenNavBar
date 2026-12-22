package com.zariep.opennavbar

import android.annotation.SuppressLint
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.Toolbar
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroupAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator

class SettingsActivity : AppCompatActivity() {
	override fun onCreate(savedInstanceState: Bundle?) {
		delegate.localNightMode = AppCompatDelegate.MODE_NIGHT_NO
		super.onCreate(savedInstanceState)
		supportFragmentManager.registerFragmentLifecycleCallbacks(object : FragmentManager.FragmentLifecycleCallbacks() {
			override fun onFragmentViewCreated(fm: FragmentManager, f: Fragment, v: View, s: Bundle?) {
				if (f is PreferenceFragmentCompat) {
					f.setDivider(null)
					f.listView.addItemDecoration(ComicCards())
				}
			}
		}, false)
		setContentView(R.layout.activity_settings)
		val toolbar = findViewById<Toolbar>(R.id.settings_toolbar)
		setSupportActionBar(toolbar)
		supportActionBar?.setDisplayHomeAsUpEnabled(true)
		(toolbar.parent as View).setBackgroundColor(0xFFF2E8CF.toInt())
		toolbar.setBackgroundColor(RED)
		toolbar.setTitleTextColor(PAPER)
		toolbar.navigationIcon?.setTint(PAPER)
		toolbar.setNavigationOnClickListener { finish() }
		for (i in 0 until toolbar.childCount) {
			(toolbar.getChildAt(i) as? TextView)?.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC))
		}
		val viewPager = findViewById<ViewPager2>(R.id.settings_viewpager)
		val tabLayout = findViewById<TabLayout>(R.id.settings_tabs)
		tabLayout.setBackgroundColor(INK)
		tabLayout.setTabTextColors(PAPER, 0xFFFFD23F.toInt())
		tabLayout.setSelectedTabIndicatorColor(0xFFFFD23F.toInt())
		viewPager.adapter = SettingsPagerAdapter(this)
		TabLayoutMediator(tabLayout, viewPager) { tab, position ->
			tab.text = when (position) {
				0 -> getString(R.string.tab_appearance)
				1 -> getString(R.string.tab_dimensions)
				2 -> getString(R.string.tab_actions)
				else -> null
			}
		}.attach()
		viewPager.setCurrentItem(intent.getIntExtra("tab", 0), false)
	}

	private inner class ComicCards : RecyclerView.ItemDecoration() {
		private val d = resources.displayMetrics.density
		private val paint = Paint()

		@SuppressLint("RestrictedApi")
		private fun isHeader(v: View, p: RecyclerView): Boolean {
			val pos = p.getChildAdapterPosition(v)
			return pos >= 0 && (p.adapter as? PreferenceGroupAdapter)?.getItem(pos) is PreferenceCategory
		}

		override fun getItemOffsets(out: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
			if (!isHeader(view, parent)) out.set((12 * d).toInt(), (6 * d).toInt(), (14 * d).toInt(), (10 * d).toInt())
		}

		override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
			for (i in 0 until parent.childCount) {
				val v = parent.getChildAt(i)
				if (isHeader(v, parent)) continue
				val l = v.left.toFloat()
				val t = v.top + v.translationY
				val r = v.right.toFloat()
				val b = v.bottom + v.translationY
				paint.color = INK
				c.drawRect(l + 5 * d, t + 5 * d, r + 5 * d, b + 5 * d, paint)
				c.drawRect(l - 3 * d, t - 3 * d, r + 3 * d, b + 3 * d, paint)
				paint.color = PAPER
				c.drawRect(l, t, r, b, paint)
			}
		}
	}

	private inner class SettingsPagerAdapter(a: AppCompatActivity) : FragmentStateAdapter(a) {
		override fun getItemCount(): Int = 3
		override fun createFragment(position: Int): Fragment = when (position) {
			1 -> LayoutSettingsFragment()
			2 -> ActionSettingsFragment()
			else -> AppearanceSettingsFragment()
		}
	}
}
	private inner class ComicCards : RecyclerView.ItemDecoration() {
		private val d = resources.displayMetrics.density
		private val paint = Paint()

		@SuppressLint("RestrictedApi")
		private fun isHeader(v: View, p: RecyclerView): Boolean {
			val pos = p.getChildAdapterPosition(v)
			return pos >= 0 && (p.adapter as? PreferenceGroupAdapter)?.getItem(pos) is PreferenceCategory
		}

		override fun getItemOffsets(out: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
			if (!isHeader(view, parent)) out.set((12 * d).toInt(), (6 * d).toInt(), (14 * d).toInt(), (10 * d).toInt())
		}

		override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
			for (i in 0 until parent.childCount) {
				val v = parent.getChildAt(i)
				if (isHeader(v, parent)) continue
				val l = v.left.toFloat()
				val t = v.top + v.translationY
				val r = v.right.toFloat()
				val b = v.bottom + v.translationY
				paint.color = INK
				c.drawRect(l + 5 * d, t + 5 * d, r + 5 * d, b + 5 * d, paint)
				c.drawRect(l - 3 * d, t - 3 * d, r + 3 * d, b + 3 * d, paint)
				paint.color = PAPER
				c.drawRect(l, t, r, b, paint)
			}
		}
	}

	private inner class SettingsPagerAdapter(a: AppCompatActivity) : FragmentStateAdapter(a) {
		override fun getItemCount(): Int = 3
		override fun createFragment(position: Int): Fragment = when (position) {
			1 -> LayoutSettingsFragment()
			2 -> ActionSettingsFragment()
			else -> AppearanceSettingsFragment()
		}
	}
}
