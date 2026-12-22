package com.liquidglass.launcher.ui

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.liquidglass.launcher.R
import com.liquidglass.launcher.core.AppRepository
import com.liquidglass.launcher.core.Haptics
import com.liquidglass.launcher.core.HomeLayoutStore
import com.liquidglass.launcher.glass.LiquidGlassView
import com.liquidglass.launcher.model.AppCategory
import com.liquidglass.launcher.model.AppInfo
import com.liquidglass.launcher.model.LauncherPrefs

class AppDrawerController(
    private val activity: Activity,
    private val parentOverlay: FrameLayout,
    private val onAppClick: (AppInfo, View) -> Unit,
    private val onAppLongClick: (AppInfo, View) -> Unit,
    private val onVisibilityChanged: (Boolean) -> Unit
) {
    private var rootSheet: LiquidGlassView? = null
    private var recyclerView: RecyclerView? = null
    private var searchEt: EditText? = null
    private var countTv: TextView? = null
    private var chipsRow: LinearLayout? = null
    private var adapter: DrawerAdapter? = null

    private var allApps: List<AppInfo> = emptyList()
    private var selectedCategory: AppCategory = AppCategory.ALL
    private var isOpen = false

    fun isShowing(): Boolean = isOpen

    fun setApps(apps: List<AppInfo>) {
        allApps = apps
        if (isOpen) applyFilter()
    }

    fun show(focusSearch: Boolean = false) {
        if (isOpen) {
            if (focusSearch) requestSearchFocus()
            return
        }
        isOpen = true
        onVisibilityChanged(true)
        Haptics.tap(parentOverlay)

        val view = buildView()
        rootSheet = view
        parentOverlay.addView(view)
        applyFilter()

        view.alpha = 0f
        view.translationY = parentOverlay.height.toFloat().coerceAtLeast(1000f) * 0.28f
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(260)
            .setInterpolator(DecelerateInterpolator(2.2f))
            .withEndAction {
                if (focusSearch) requestSearchFocus()
            }
            .start()
    }

    fun hide() {
        if (!isOpen) return
        isOpen = false
        hideKeyboard()
        val v = rootSheet ?: return
        rootSheet = null
        v.animate()
            .alpha(0f)
            .translationY(parentOverlay.height.toFloat().coerceAtLeast(1000f) * 0.24f)
            .setDuration(190)
            .withEndAction {
                parentOverlay.removeView(v)
                onVisibilityChanged(false)
            }
            .start()
    }

    private fun buildView(): LiquidGlassView {
        val ctx = activity
        val primary = LauncherPrefs.primaryTextColor(ctx)
        val secondary = LauncherPrefs.secondaryTextColor(ctx)
        val topPad = getStatusBarHeight(ctx) + UiHelpers.dp(ctx, 14f)
        val botPad = getNavBarHeight(ctx) + UiHelpers.dp(ctx, 12f)

        val sheet = LiquidGlassView(ctx).apply {
            configureGlass(cornerRadiusDp = 0f, emphasized = true, opacityBoost = 28, strokeWidthDp = 0f)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            isClickable = true
            isFocusable = true
        }

        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            setPadding(UiHelpers.dp(ctx, 16f), topPad, UiHelpers.dp(ctx, 16f), botPad)
        }

        // Top handle + title row
        val handle = View(ctx).apply {
            setBackgroundColor(if (LauncherPrefs.isLightGlass(ctx)) 0x550F172A else 0x55FFFFFF)
            layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(ctx, 44f), UiHelpers.dp(ctx, 4f)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = UiHelpers.dp(ctx, 12f)
            }
        }
        col.addView(handle)

        val headerRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = UiHelpers.dp(ctx, 10f)
            }
        }

        val titleTv = TextView(ctx).apply {
            text = "All Apps"
            textSize = 22f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(primary)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val cTv = TextView(ctx).apply {
            textSize = 12f
            setTextColor(secondary)
            setPadding(0, 0, UiHelpers.dp(ctx, 10f), 0)
        }
        countTv = cTv

        val closeBtn = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_close)
            setColorFilter(primary)
            val p = UiHelpers.dp(ctx, 8f)
            setPadding(p, p, p, p)
            layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(ctx, 36f), UiHelpers.dp(ctx, 36f))
            setOnClickListener { hide() }
        }
        headerRow.addView(titleTv)
        headerRow.addView(cTv)
        headerRow.addView(closeBtn)
        col.addView(headerRow)

        // Liquid Glass Search Bar
        val searchBox = LiquidGlassView(ctx).apply {
            configureGlass(cornerRadiusDp = 22f, opacityBoost = 10, strokeWidthDp = 1.0f)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                UiHelpers.dp(ctx, 48f)
            ).apply {
                bottomMargin = UiHelpers.dp(ctx, 10f)
            }
        }
        val searchInner = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(UiHelpers.dp(ctx, 14f), 0, UiHelpers.dp(ctx, 12f), 0)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        val sIcon = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_search)
            setColorFilter(secondary)
            layoutParams = LinearLayout.LayoutParams(UiHelpers.dp(ctx, 18f), UiHelpers.dp(ctx, 18f))
        }
        val et = EditText(ctx).apply {
            hint = ctx.getString(R.string.drawer_search_hint)
            setHintTextColor(secondary)
            setTextColor(primary)
            textSize = 14.5f
            background = null
            maxLines = 1
            isSingleLine = true
            setPadding(UiHelpers.dp(ctx, 10f), 0, UiHelpers.dp(ctx, 8f), 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) { applyFilter() }
            })
        }
        searchEt = et
        searchInner.addView(sIcon)
        searchInner.addView(et)
        searchBox.addView(searchInner)
        col.addView(searchBox)

        // Category Filter Chips
        val chipScroll = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = UiHelpers.dp(ctx, 10f)
            }
        }
        val cRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        chipsRow = cRow
        chipScroll.addView(cRow)
        col.addView(chipScroll)
        rebuildChips()

        // Smooth RecyclerView Grid
        val cols = LauncherPrefs.getGridCols(ctx)
        val iconPx = UiHelpers.dp(ctx, LauncherPrefs.getIconSizeDp(ctx).toFloat())
        val rvAdapter = DrawerAdapter(iconPx, primary, { app, v ->
            hide()
            onAppClick(app, v)
        }, { app, v ->
            onAppLongClick(app, v)
        })
        adapter = rvAdapter

        val rv = RecyclerView(ctx).apply {
            layoutManager = GridLayoutManager(ctx, cols)
            adapter = rvAdapter
            setHasFixedSize(true)
            setItemViewCacheSize(24)
            clipToPadding = false
            setPadding(0, UiHelpers.dp(ctx, 4f), 0, UiHelpers.dp(ctx, 24f))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            overScrollMode = View.OVER_SCROLL_ALWAYS
        }
        recyclerView = rv
        col.addView(rv)

        sheet.addView(col)
        return sheet
    }

    private fun rebuildChips() {
        val row = chipsRow ?: return
        row.removeAllViews()
        val ctx = activity
        val accent = UiHelpers.accentColor(ctx)
        val primary = LauncherPrefs.primaryTextColor(ctx)

        AppCategory.values().forEach { cat ->
            val active = cat == selectedCategory
            val chip = LiquidGlassView(ctx).apply {
                configureGlass(
                    cornerRadiusDp = 16f,
                    emphasized = active,
                    opacityBoost = if (active) 22 else -6,
                    strokeWidthDp = if (active) 1.3f else 0.7f
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    UiHelpers.dp(ctx, 32f)
                ).apply {
                    rightMargin = UiHelpers.dp(ctx, 7f)
                }
                setPadding(UiHelpers.dp(ctx, 13f), 0, UiHelpers.dp(ctx, 13f), 0)
                setOnClickListener {
                    Haptics.tap(this)
                    selectedCategory = cat
                    rebuildChips()
                    applyFilter()
                }
            }
            val tv = TextView(ctx).apply {
                text = cat.title
                textSize = 12f
                typeface = if (active) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setTextColor(if (active) accent else primary)
                gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    Gravity.CENTER
                )
            }
            chip.addView(tv)
            row.addView(chip)
        }
    }

    private fun applyFilter() {
        val query = searchEt?.text?.toString()?.trim()?.lowercase().orEmpty()
        val hidden = HomeLayoutStore.getHiddenApps(activity)
        val filtered = allApps.filter { app ->
            if (app.componentKey in hidden) return@filter false
            val catOk = selectedCategory == AppCategory.ALL || app.category == selectedCategory
            val qOk = query.isEmpty() || app.label.lowercase().contains(query) || app.packageName.lowercase().contains(query)
            catOk && qOk
        }
        adapter?.submitList(filtered)
        countTv?.text = "${filtered.size} apps"
    }

    private fun requestSearchFocus() {
        searchEt?.let { et ->
            et.requestFocus()
            val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(et, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun hideKeyboard() {
        val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val token = searchEt?.windowToken ?: activity.currentFocus?.windowToken
        if (token != null) imm?.hideSoftInputFromWindow(token, 0)
    }

    private fun getStatusBarHeight(ctx: Context): Int {
        val id = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) ctx.resources.getDimensionPixelSize(id) else UiHelpers.dp(ctx, 28f)
    }

    private fun getNavBarHeight(ctx: Context): Int {
        val id = ctx.resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (id > 0) ctx.resources.getDimensionPixelSize(id) else UiHelpers.dp(ctx, 24f)
    }

    private class DrawerAdapter(
        private val iconPx: Int,
        private val labelColor: Int,
        private val onClick: (AppInfo, View) -> Unit,
        private val onLongClick: (AppInfo, View) -> Unit
    ) : RecyclerView.Adapter<DrawerAdapter.VH>() {

        private var items: List<AppInfo> = emptyList()

        fun submitList(newItems: List<AppInfo>) {
            items = newItems
            notifyDataSetChanged()
        }

        override fun getItemCount(): Int = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val ctx = parent.context
            val box = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(UiHelpers.dp(ctx, 4f), UiHelpers.dp(ctx, 10f), UiHelpers.dp(ctx, 4f), UiHelpers.dp(ctx, 10f))
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            val iv = ImageView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            val tv = TextView(ctx).apply {
                textSize = 11.5f
                setTextColor(labelColor)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setPadding(0, UiHelpers.dp(ctx, 6f), 0, 0)
                setShadowLayer(4f, 0f, 1f, 0x77000000)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            box.addView(iv)
            box.addView(tv)
            UiHelpers.attachSpringPress(box, 0.88f)
            return VH(box, iv, tv)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val app = items[position]
            holder.tv.text = app.label
            holder.iv.tag = app.componentKey
            val cached = AppRepository.getIcon(holder.itemView.context, app, iconPx)
            if (cached != null) {
                holder.iv.setImageBitmap(cached)
            } else {
                holder.iv.setImageDrawable(null)
                AppRepository.loadIconAsync(holder.itemView.context, app, iconPx) { bmp ->
                    if (holder.iv.tag == app.componentKey && bmp != null) {
                        holder.iv.setImageBitmap(bmp)
                    }
                }
            }
            holder.itemView.setOnClickListener { onClick(app, holder.iv) }
            holder.itemView.setOnLongClickListener {
                onLongClick(app, holder.itemView)
                true
            }
        }

        class VH(root: View, val iv: ImageView, val tv: TextView) : RecyclerView.ViewHolder(root)
    }
}
