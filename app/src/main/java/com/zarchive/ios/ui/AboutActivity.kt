package com.zarchive.ios.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.zarchive.ios.databinding.ActivityAboutBinding
import com.zarchive.ios.glass.LiquidGlassConfig
import com.zarchive.ios.glass.LiquidGlassHelper

class AboutActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        LiquidGlassHelper.applyCardGlass(binding.aboutCard, LiquidGlassConfig.load(this))
    }
}
