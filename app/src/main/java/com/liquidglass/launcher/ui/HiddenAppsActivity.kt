package com.liquidglass.launcher.ui

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.liquidglass.launcher.R
import com.liquidglass.launcher.core.AppRepository
import com.liquidglass.launcher.core.HomeLayoutStore
import com.liquidglass.launcher.glass.LiquidGlassView
import com.liquidglass.launcher.model.LauncherPrefs

class HiddenAppsActivity : AppCompatActivity() {

    private lateinit var listCol: LinearLayout
    private lateinit var hiddenSet: MutableSet<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        hiddenSet = HomeLayoutStore.getHiddenApps(this)

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#060B18"))
        }
        val mainCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(UiHelpers.dp(this@HiddenAppsActivity, 16f), 0, UiHelpers.dp(this@HiddenAppsActivity, 16f), 0)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = UiHelpers.dp(this@HiddenAppsActivity, 12f) }
        }
        val backBtn = LiquidGlassView(this).apply {
            configureGlass(cornerRadiusDp = 16f, opacityBoost = 10, strokeWidthDp = 0.9f)
            layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(this@HiddenAppsActivity, 42f), UiHelpers.dp(this@HiddenAppsActivity, 42f))
            setOnClickListener { finish() }
        }
        backBtn.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_back)
            setColorFilter(Color.WHITE)
            layoutParams = FrameLayout.LayoutParams(UiHelpers.dp(this@HiddenAppsActivity, 20f), UiHelpers.dp(this@HiddenAppsActivity, 20f), Gravity.CENTER)
        })
        header.addView(backBtn)
        header.addView(TextView(this).apply {
            text = "Hidden Apps"
            textSize = 21f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(UiHelpers.dp(this@HiddenAppsActivity, 14f), 0, 0, 0)
        })
        mainCol.addView(header)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listCol)
        mainCol.addView(scroll)
        root.addView(mainCol)
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            mainCol.setPadding(
                UiHelpers.dp(this, 16f),
                bars.top + UiHelpers.dp(this, 12f),
                UiHelpers.dp(this, 16f),
                bars.bottom + UiHelpers.dp(this, 16f)
            )
            insets
        }

        AppRepository.loadAppsAsync(this) { apps ->
            listCol.removeAllViews()
            val iconPx = UiHelpers.dp(this, 40f)
            apps.forEach { app ->
                val card = LiquidGlassView(this).apply {
                    configureGlass(cornerRadiusDp = 18f, opacityBoost = 8, strokeWidthDp = 0.8f)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = UiHelpers.dp(this@HiddenAppsActivity, 7f) }
                    setPadding(UiHelpers.dp(this@HiddenAppsActivity, 12f), UiHelpers.dp(this@HiddenAppsActivity, 10f), UiHelpers.dp(this@HiddenAppsActivity, 12f), UiHelpers.dp(this@HiddenAppsActivity, 10f))
                }
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                val iv = ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
                }
                AppRepository.loadIconAsync(this, app, iconPx) { bmp ->
                    if (bmp != null) iv.setImageBitmap(bmp)
                }
                val tv = TextView(this).apply {
                    text = app.label
                    textSize = 14.5f
                    setTextColor(LauncherPrefs.primaryTextColor(this@HiddenAppsActivity))
                    setPadding(UiHelpers.dp(this@HiddenAppsActivity, 12f), 0, 0, 0)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                val cb = CheckBox(this).apply {
                    isChecked = app.componentKey in hiddenSet
                    setOnCheckedChangeListener { _, isChecked ->
                        if (isChecked) hiddenSet.add(app.componentKey) else hiddenSet.remove(app.componentKey)
                        HomeLayoutStore.setHiddenApps(this@HiddenAppsActivity, hiddenSet)
                    }
                }
                card.setOnClickListener { cb.toggle() }
                row.addView(iv)
                row.addView(tv)
                row.addView(cb)
                card.addView(row)
                listCol.addView(card)
            }
        }
    }
}
