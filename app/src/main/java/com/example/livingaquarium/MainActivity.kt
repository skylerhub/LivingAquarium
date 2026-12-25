package com.example.livingaquarium

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var tank: AquariumView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 18)
            setBackgroundColor(0xFF061C35.toInt())
        }
        val title = TextView(this).apply {
            text = "LIVING AQUARIUM"
            textSize = 22f; gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
        }
        status = TextView(this).apply {
            textSize = 15f; gravity = Gravity.CENTER
            setTextColor(0xFFBDEEFF.toInt()); setPadding(4, 10, 4, 10)
        }
        tank = AquariumView(this, false)
        val feed = Button(this).apply { text = "FEED FISH  •  +XP"; setOnClickListener { tank.feed(); updateStatus() } }
        val wallpaper = Button(this).apply {
            text = "SET LIVE WALLPAPER"
            setOnClickListener {
                val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                    putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                        ComponentName(this@MainActivity, AquariumWallpaperService::class.java))
                }
                startActivity(intent)
            }
        }
        val hint = TextView(this).apply {
            text = "Tap the aquarium to attract fish. Feed them to earn experience and coins."
            textSize = 13f; gravity = Gravity.CENTER
            setTextColor(0xFFBDEEFF.toInt()); setPadding(4, 8, 4, 8)
        }
        root.addView(title)
        root.addView(status)
        root.addView(tank, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(hint)
        root.addView(feed)
        root.addView(wallpaper)
        setContentView(root)
        updateStatus()
    }

    private fun updateStatus() {
        val prefs = getSharedPreferences("aquarium", MODE_PRIVATE)
        val xp = prefs.getInt("xp", 0)
        val coins = prefs.getInt("coins", 0)
        val level = xp / 100 + 1
        status.text = "LEVEL $level     XP ${xp % 100}/100     COINS $coins"
    }
}
