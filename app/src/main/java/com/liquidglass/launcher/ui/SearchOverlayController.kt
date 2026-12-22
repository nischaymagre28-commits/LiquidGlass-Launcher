package com.liquidglass.launcher.ui

import android.app.Activity
import android.content.Context
import android.graphics.Typeface
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.liquidglass.launcher.R
import com.liquidglass.launcher.core.AppRepository
import com.liquidglass.launcher.core.Haptics
import com.liquidglass.launcher.core.HomeLayoutStore
import com.liquidglass.launcher.glass.LiquidGlassView
import com.liquidglass.launcher.model.AppInfo
import com.liquidglass.launcher.model.LauncherPrefs

class SearchOverlayController(
    private val activity: Activity,
    private val overlayRoot: FrameLayout,
    private val onAppClick: (AppInfo, View) -> Unit
) {
    private var backdrop: FrameLayout? = null
    private var searchEt: EditText? = null
    private var resultsContainer: LinearLayout? = null
    private var apps: List<AppInfo> = emptyList()

    fun isShowing(): Boolean = backdrop != null

    fun setApps(list: List<AppInfo>) {
        apps = list
    }

    fun show() {
        if (isShowing()) return
        Haptics.tap(overlayRoot)
        val ctx = activity
        val primary = LauncherPrefs.primaryTextColor(ctx)
        val secondary = LauncherPrefs.secondaryTextColor(ctx)
        val topId = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
        val topPad = (if (topId > 0) ctx.resources.getDimensionPixelSize(topId) else UiHelpers.dp(ctx, 28f)) + UiHelpers.dp(ctx, 18f)

        val bg = FrameLayout(ctx).apply {
            setBackgroundColor(0x78000000)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isClickable = true
            setOnClickListener { hide() }
        }

        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            ).apply {
                setMargins(UiHelpers.dp(ctx, 16f), topPad, UiHelpers.dp(ctx, 16f), 0)
            }
            isClickable = true
        }

        val bar = LiquidGlassView(ctx).apply {
            configureGlass(cornerRadiusDp = 26f, emphasized = true, opacityBoost = 24, strokeWidthDp = 1.2f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                UiHelpers.dp(ctx, 54f)
            )
        }
        val barInner = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(UiHelpers.dp(ctx, 16f), 0, UiHelpers.dp(ctx, 12f), 0)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        val sIcon = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_search)
            setColorFilter(UiHelpers.accentColor(ctx))
            layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(ctx, 20f), UiHelpers.dp(ctx, 20f))
        }
        val et = EditText(ctx).apply {
            hint = ctx.getString(R.string.search_hint)
            setHintTextColor(secondary)
            setTextColor(primary)
            textSize = 15.5f
            background = null
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                leftMargin = UiHelpers.dp(ctx, 12f)
            }
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    val q = text.toString().trim()
                    if (q.isNotEmpty()) {
                        hide()
                        UiHelpers.openWebSearch(ctx, q)
                    }
                    true
                } else false
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) { updateResults(s?.toString()?.trim().orEmpty()) }
            })
        }
        searchEt = et
        val closeBtn = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_close)
            setColorFilter(secondary)
            val p = UiHelpers.dp(ctx, 6f)
            setPadding(p, p, p, p)
            layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(ctx, 32f), UiHelpers.dp(ctx, 32f))
            setOnClickListener { hide() }
        }
        barInner.addView(sIcon)
        barInner.addView(et)
        barInner.addView(closeBtn)
        bar.addView(barInner)
        col.addView(bar)

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                UiHelpers.dp(ctx, 420f)
            ).apply { topMargin = UiHelpers.dp(ctx, 10f) }
        }
        val resCol = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        resultsContainer = resCol
        scroll.addView(resCol)
        col.addView(scroll)

        bg.addView(col)
        overlayRoot.addView(bg)
        backdrop = bg

        updateResults("")
        bg.alpha = 0f
        bg.animate().alpha(1f).setDuration(180).start()
        et.postDelayed({
            et.requestFocus()
            val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(et, InputMethodManager.SHOW_IMPLICIT)
        }, 80)
    }

    private fun updateResults(query: String) {
        val container = resultsContainer ?: return
        container.removeAllViews()
        val ctx = activity
        val primary = LauncherPrefs.primaryTextColor(ctx)
        val secondary = LauncherPrefs.secondaryTextColor(ctx)
        val accent = UiHelpers.accentColor(ctx)

        // Instant calculator answer
        val calcResult = UiHelpers.tryEvalMath(query)
        if (calcResult != null) {
            val calcCard = LiquidGlassView(ctx).apply {
                configureGlass(cornerRadiusDp = 20f, emphasized = true, opacityBoost = 22, strokeWidthDp = 1.1f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = UiHelpers.dp(ctx, 8f) }
                setPadding(UiHelpers.dp(ctx, 18f), UiHelpers.dp(ctx, 14f), UiHelpers.dp(ctx, 18f), UiHelpers.dp(ctx, 14f))
            }
            calcCard.addView(TextView(ctx).apply {
                text = "= $calcResult"
                textSize = 24f
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                setTextColor(accent)
            })
            container.addView(calcCard)
        }

        val q = query.lowercase()
        val hidden = HomeLayoutStore.getHiddenApps(ctx)
        val matches = apps.filter {
            it.componentKey !in hidden && (q.isEmpty() || it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q))
        }.take(8)

        if (matches.isNotEmpty()) {
            val card = LiquidGlassView(ctx).apply {
                configureGlass(cornerRadiusDp = 22f, opacityBoost = 20, strokeWidthDp = 1f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = UiHelpers.dp(ctx, 8f) }
                setPadding(UiHelpers.dp(ctx, 10f), UiHelpers.dp(ctx, 8f), UiHelpers.dp(ctx, 10f), UiHelpers.dp(ctx, 8f))
            }
            val listCol = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            val iconPx = UiHelpers.dp(ctx, 40f)
            matches.forEach { app ->
                val row = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(UiHelpers.dp(ctx, 8f), UiHelpers.dp(ctx, 8f), UiHelpers.dp(ctx, 8f), UiHelpers.dp(ctx, 8f))
                    setOnClickListener {
                        hide()
                        onAppClick(app, this)
                    }
                }
                val iv = ImageView(ctx).apply {
                    layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
                }
                AppRepository.loadIconAsync(ctx, app, iconPx) { bmp ->
                    if (bmp != null) iv.setImageBitmap(bmp)
                }
                val infoCol = LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(UiHelpers.dp(ctx, 12f), 0, 0, 0)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                infoCol.addView(TextView(ctx).apply {
                    text = app.label
                    textSize = 15f
                    setTextColor(primary)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                })
                infoCol.addView(TextView(ctx).apply {
                    text = app.category.title
                    textSize = 11f
                    setTextColor(secondary)
                })
                row.addView(iv)
                row.addView(infoCol)
                listCol.addView(row)
            }
            card.addView(listCol)
            container.addView(card)
        }

        if (query.isNotEmpty()) {
            val webCard = LiquidGlassView(ctx).apply {
                configureGlass(cornerRadiusDp = 20f, opacityBoost = 16, strokeWidthDp = 0.9f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    UiHelpers.dp(ctx, 50f)
                )
                setPadding(UiHelpers.dp(ctx, 16f), 0, UiHelpers.dp(ctx, 16f), 0)
                setOnClickListener {
                    hide()
                    UiHelpers.openWebSearch(ctx, query)
                }
            }
            val wr = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            }
            wr.addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_globe)
                setColorFilter(accent)
                layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(ctx, 20f), UiHelpers.dp(ctx, 20f))
            })
            wr.addView(TextView(ctx).apply {
                text = "Search web for \"$query\""
                textSize = 14f
                setTextColor(primary)
                setPadding(UiHelpers.dp(ctx, 12f), 0, 0, 0)
            })
            webCard.addView(wr)
            container.addView(webCard)
        }
    }

    fun hide() {
        val bg = backdrop ?: return
        backdrop = null
        val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val token = searchEt?.windowToken ?: activity.currentFocus?.windowToken
        if (token != null) imm?.hideSoftInputFromWindow(token, 0)
        bg.animate().alpha(0f).setDuration(140).withEndAction {
            overlayRoot.removeView(bg)
        }.start()
    }
}
