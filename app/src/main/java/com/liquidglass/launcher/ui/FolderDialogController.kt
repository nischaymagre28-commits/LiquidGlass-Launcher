package com.liquidglass.launcher.ui

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.liquidglass.launcher.R
import com.liquidglass.launcher.core.AppRepository
import com.liquidglass.launcher.core.Haptics
import com.liquidglass.launcher.glass.LiquidGlassView
import com.liquidglass.launcher.model.AppInfo
import com.liquidglass.launcher.model.HomeItem
import com.liquidglass.launcher.model.LauncherPrefs

class FolderDialogController(
    private val activity: Activity,
    private val overlayRoot: FrameLayout,
    private val onAppClick: (AppInfo, View) -> Unit,
    private val onFolderChanged: () -> Unit
) {
    private var backdrop: FrameLayout? = null

    fun isShowing(): Boolean = backdrop != null

    fun show(folder: HomeItem.Folder) {
        hide()
        Haptics.tap(overlayRoot)

        val ctx = activity
        val primary = LauncherPrefs.primaryTextColor(ctx)
        val secondary = LauncherPrefs.secondaryTextColor(ctx)

        val bg = FrameLayout(ctx).apply {
            setBackgroundColor(0x66000000)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isClickable = true
            setOnClickListener { hide() }
        }

        val card = LiquidGlassView(ctx).apply {
            configureGlass(cornerRadiusDp = 30f, emphasized = true, opacityBoost = 24, strokeWidthDp = 1.3f)
            layoutParams = FrameLayout.LayoutParams(
                UiHelpers.dp(ctx, 320f),
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
            setPadding(UiHelpers.dp(ctx, 20f), UiHelpers.dp(ctx, 18f), UiHelpers.dp(ctx, 20f), UiHelpers.dp(ctx, 20f))
            isClickable = true
        }

        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }

        // Editable folder name header
        val titleRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = UiHelpers.dp(ctx, 14f)
            }
        }
        val titleEt = EditText(ctx).apply {
            setText(folder.name)
            setTextColor(primary)
            setHintTextColor(secondary)
            textSize = 20f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            background = null
            isSingleLine = true
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val saveBtn = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_check)
            setColorFilter(UiHelpers.accentColor(ctx))
            val p = UiHelpers.dp(ctx, 8f)
            setPadding(p, p, p, p)
            layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(ctx, 36f), UiHelpers.dp(ctx, 36f))
            setOnClickListener {
                val n = titleEt.text.toString().trim()
                if (n.isNotEmpty()) {
                    folder.name = n
                    onFolderChanged()
                }
                hide()
            }
        }
        titleRow.addView(titleEt)
        titleRow.addView(saveBtn)
        content.addView(titleRow)

        val grid = GridLayout(ctx).apply {
            columnCount = 3
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val iconPx = UiHelpers.dp(ctx, 54f)

        folder.appKeys.forEach { key ->
            val app = AppRepository.findByKey(key) ?: return@forEach
            val cell = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(UiHelpers.dp(ctx, 6f), UiHelpers.dp(ctx, 8f), UiHelpers.dp(ctx, 6f), UiHelpers.dp(ctx, 8f))
                layoutParams = GridLayout.LayoutParams().apply {
                    width = 0
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                }
            }
            val iv = ImageView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
            }
            AppRepository.loadIconAsync(ctx, app, iconPx) { bmp ->
                if (bmp != null) iv.setImageBitmap(bmp)
            }
            val tv = TextView(ctx).apply {
                text = app.label
                textSize = 11.5f
                setTextColor(primary)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setPadding(0, UiHelpers.dp(ctx, 5f), 0, 0)
            }
            cell.addView(iv)
            cell.addView(tv)
            UiHelpers.attachSpringPress(cell, 0.88f)
            cell.setOnClickListener {
                hide()
                onAppClick(app, iv)
            }
            cell.setOnLongClickListener {
                Haptics.heavy(cell)
                folder.appKeys.remove(key)
                onFolderChanged()
                show(folder)
                true
            }
            grid.addView(cell)
        }

        content.addView(grid)
        val hint = TextView(ctx).apply {
            text = "Long-press an app to remove from folder"
            textSize = 11f
            setTextColor(secondary)
            gravity = Gravity.CENTER
            setPadding(0, UiHelpers.dp(ctx, 14f), 0, 0)
        }
        content.addView(hint)
        card.addView(content)
        bg.addView(card)

        overlayRoot.addView(bg)
        backdrop = bg

        bg.alpha = 0f
        bg.animate().alpha(1f).setDuration(180).start()
        card.scaleX = 0.78f
        card.scaleY = 0.78f
        card.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(260)
            .setInterpolator(OvershootInterpolator(1.6f))
            .start()
    }

    fun hide() {
        val bg = backdrop ?: return
        backdrop = null
        bg.animate().alpha(0f).setDuration(150).withEndAction {
            overlayRoot.removeView(bg)
        }.start()
    }
}
