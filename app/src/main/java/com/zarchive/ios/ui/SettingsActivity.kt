package com.zarchive.ios.ui

import android.content.SharedPreferences
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager
import com.zarchive.ios.R
import com.zarchive.ios.app.ZArchiveApp
import com.zarchive.ios.databinding.ActivitySettingsBinding
import com.zarchive.ios.glass.LiquidAnimationHelper
import com.zarchive.ios.glass.LiquidGlassConfig
import com.zarchive.ios.glass.LiquidGlassHelper

class SettingsActivity : AppCompatActivity() {

    lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener {
            if (supportFragmentManager.backStackEntryCount > 0) supportFragmentManager.popBackStack()
            else finish()
        }
        LiquidGlassHelper.applyLiquidBar(binding.settingsToolbar, LiquidGlassConfig.load(this))

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.settingsContainer, HeaderFragment())
                .commit()
        }

        supportFragmentManager.addOnBackStackChangedListener {
            val top = supportFragmentManager.findFragmentById(R.id.settingsContainer)
            binding.previewHost.visibility = if (top is LiquidGlassSettingsFragment) View.VISIBLE else View.GONE
            if (top is HeaderFragment) binding.tvSettingsTitle.text = getString(R.string.settings_title)
        }
    }

    fun updatePreviewCard() {
        val cfg = LiquidGlassConfig.load(this)
        LiquidGlassHelper.applyCardGlass(binding.previewCard, cfg)
        LiquidGlassHelper.applyLiquidBar(binding.settingsToolbar, cfg)
        LiquidAnimationHelper.attachClickAnimation(binding.previewCard, cfg)
    }

    class HeaderFragment : PreferenceFragmentCompat() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.pref_header, rootKey)
            val open: (String, String, PreferenceFragmentCompat) -> Boolean = { _, title, frag ->
                (activity as? SettingsActivity)?.binding?.tvSettingsTitle?.text = title
                parentFragmentManager.beginTransaction()
                    .replace(R.id.settingsContainer, frag)
                    .addToBackStack(title)
                    .commit()
                true
            }
            findPreference<Preference>("pref_sec_liquid")?.setOnPreferenceClickListener {
                open("liquid", getString(R.string.pref_liquid_title), LiquidGlassSettingsFragment())
            }
            findPreference<Preference>("pref_sec_general")?.setOnPreferenceClickListener {
                open("general", getString(R.string.pref_general), SectionFragment.newInstance(R.xml.pref_general))
            }
            findPreference<Preference>("pref_sec_interface")?.setOnPreferenceClickListener {
                open("interface", getString(R.string.pref_interface), SectionFragment.newInstance(R.xml.pref_interface))
            }
            findPreference<Preference>("pref_sec_filelist")?.setOnPreferenceClickListener {
                open("filelist", getString(R.string.pref_filelist), SectionFragment.newInstance(R.xml.pref_filelist))
            }
            findPreference<Preference>("pref_sec_compression")?.setOnPreferenceClickListener {
                open("compression", getString(R.string.pref_compression), SectionFragment.newInstance(R.xml.pref_compression))
            }
            findPreference<Preference>("pref_sec_root")?.setOnPreferenceClickListener {
                open("root", getString(R.string.pref_root), SectionFragment.newInstance(R.xml.pref_root))
            }
        }
    }

    class LiquidGlassSettingsFragment : PreferenceFragmentCompat(),
        SharedPreferences.OnSharedPreferenceChangeListener {

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.pref_liquid_glass, rootKey)
            findPreference<ListPreference>("lgPreset")?.setOnPreferenceChangeListener { _, newValue ->
                val prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())
                LiquidGlassConfig.applyPreset(prefs, newValue.toString())
                setPreferencesFromResource(R.xml.pref_liquid_glass, rootKey)
                (activity as? SettingsActivity)?.updatePreviewCard()
                true
            }
        }

        override fun onResume() {
            super.onResume()
            preferenceScreen.sharedPreferences?.registerOnSharedPreferenceChangeListener(this)
            (activity as? SettingsActivity)?.let {
                it.binding.previewHost.visibility = View.VISIBLE
                it.updatePreviewCard()
            }
        }

        override fun onPause() {
            preferenceScreen.sharedPreferences?.unregisterOnSharedPreferenceChangeListener(this)
            super.onPause()
        }

        override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
            (activity as? SettingsActivity)?.updatePreviewCard()
        }
    }

    class SectionFragment : PreferenceFragmentCompat(), SharedPreferences.OnSharedPreferenceChangeListener {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            val xmlId = requireArguments().getInt("xml")
            setPreferencesFromResource(xmlId, rootKey)
        }

        override fun onResume() {
            super.onResume()
            preferenceScreen.sharedPreferences?.registerOnSharedPreferenceChangeListener(this)
        }

        override fun onPause() {
            preferenceScreen.sharedPreferences?.unregisterOnSharedPreferenceChangeListener(this)
            super.onPause()
        }

        override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
            if (key == "themeMode") {
                (requireActivity().application as? ZArchiveApp)?.applySavedTheme()
            }
        }

        companion object {
            fun newInstance(xmlRes: Int) = SectionFragment().apply {
                arguments = Bundle().apply { putInt("xml", xmlRes) }
            }
        }
    }
}
