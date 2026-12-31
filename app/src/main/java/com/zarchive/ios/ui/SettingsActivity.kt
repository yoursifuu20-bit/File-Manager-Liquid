package com.zarchive.ios.ui

import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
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
import java.io.File

class SettingsActivity : AppCompatActivity() {

    lateinit var binding: ActivitySettingsBinding

    val bgPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            val dest = File(filesDir, "custom_bg.jpg")
            contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            PreferenceManager.getDefaultSharedPreferences(this)
                .edit()
                .putString("lgCustomBgPath", dest.absolutePath)
                .apply()
            applyGlassAndBackground()
            Toast.makeText(this, "Background photo updated!", Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, "Could not load photo: ${it.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Fix status bar (time, battery, network) overlap with Settings toolbar
        LiquidGlassHelper.applySystemBarInsets(
            activity = this,
            topTarget = binding.settingsContent,
            bottomTarget = binding.settingsContainer
        )

        binding.btnBack.setOnClickListener {
            if (supportFragmentManager.backStackEntryCount > 0) supportFragmentManager.popBackStack()
            else finish()
        }
        applyGlassAndBackground()

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.settingsContainer, HeaderFragment())
                .commit()
        }

        supportFragmentManager.addOnBackStackChangedListener {
            val top = supportFragmentManager.findFragmentById(R.id.settingsContainer)
            binding.previewHost.visibility = if (top is LiquidGlassSettingsFragment) View.VISIBLE else View.GONE
            if (top is HeaderFragment) binding.tvSettingsTitle.text = getString(R.string.settings_title)
            applyGlassAndBackground()
        }
    }

    fun applyGlassAndBackground() {
        val cfg = LiquidGlassConfig.load(this)
        LiquidGlassHelper.applyCustomBackground(this, binding.settingsRoot, binding.ivCustomBg, binding.viewBgDim, cfg)
        LiquidGlassHelper.applyCardGlass(binding.previewCard, cfg)
        LiquidGlassHelper.applyLiquidBar(binding.settingsToolbar, cfg)
        LiquidAnimationHelper.attachClickAnimation(binding.previewCard, cfg)
    }

    fun updatePreviewCard() = applyGlassAndBackground()

    class HeaderFragment : PreferenceFragmentCompat() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.pref_header, rootKey)
            val open: (String, PreferenceFragmentCompat) -> Boolean = { title, frag ->
                (activity as? SettingsActivity)?.binding?.tvSettingsTitle?.text = title
                parentFragmentManager.beginTransaction()
                    .replace(R.id.settingsContainer, frag)
                    .addToBackStack(title)
                    .commit()
                true
            }
            findPreference<Preference>("pref_sec_liquid")?.setOnPreferenceClickListener {
                open(getString(R.string.pref_liquid_title), LiquidGlassSettingsFragment())
            }
            findPreference<Preference>("pref_sec_general")?.setOnPreferenceClickListener {
                open(getString(R.string.pref_general), SectionFragment.newInstance(R.xml.pref_general))
            }
            findPreference<Preference>("pref_sec_interface")?.setOnPreferenceClickListener {
                open(getString(R.string.pref_interface), SectionFragment.newInstance(R.xml.pref_interface))
            }
            findPreference<Preference>("pref_sec_filelist")?.setOnPreferenceClickListener {
                open(getString(R.string.pref_filelist), SectionFragment.newInstance(R.xml.pref_filelist))
            }
            findPreference<Preference>("pref_sec_compression")?.setOnPreferenceClickListener {
                open(getString(R.string.pref_compression), SectionFragment.newInstance(R.xml.pref_compression))
            }
            findPreference<Preference>("pref_sec_root")?.setOnPreferenceClickListener {
                open(getString(R.string.pref_root), SectionFragment.newInstance(R.xml.pref_root))
            }
        }
    }

    class LiquidGlassSettingsFragment : PreferenceFragmentCompat(),
        SharedPreferences.OnSharedPreferenceChangeListener {

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.pref_liquid_glass, rootKey)
            bindHandlers()
        }

        private fun bindHandlers() {
            findPreference<ListPreference>("lgPreset")?.setOnPreferenceChangeListener { _, newValue ->
                val prefs = PreferenceManager.getDefaultSharedPreferences(requireContext())
                LiquidGlassConfig.applyPreset(prefs, newValue.toString())
                setPreferencesFromResource(R.xml.pref_liquid_glass, null)
                bindHandlers()
                (activity as? SettingsActivity)?.updatePreviewCard()
                true
            }
            findPreference<Preference>("lgPickBackground")?.setOnPreferenceClickListener {
                (activity as? SettingsActivity)?.bgPicker?.launch(arrayOf("image/*"))
                true
            }
            findPreference<Preference>("lgClearBackground")?.setOnPreferenceClickListener {
                val ctx = requireContext()
                File(ctx.filesDir, "custom_bg.jpg").delete()
                PreferenceManager.getDefaultSharedPreferences(ctx).edit().remove("lgCustomBgPath").apply()
                (activity as? SettingsActivity)?.updatePreviewCard()
                Toast.makeText(ctx, "Background reset", Toast.LENGTH_SHORT).show()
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
                (activity as? SettingsActivity)?.applyGlassAndBackground()
            }
        }

        companion object {
            fun newInstance(xmlRes: Int) = SectionFragment().apply {
                arguments = Bundle().apply { putInt("xml", xmlRes) }
            }
        }
    }
}
