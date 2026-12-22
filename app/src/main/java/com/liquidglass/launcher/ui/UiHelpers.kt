package com.liquidglass.launcher.ui

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.provider.Settings
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.Toast
import com.liquidglass.launcher.core.Haptics
import com.liquidglass.launcher.model.AppInfo
import com.liquidglass.launcher.model.LaunchAnim
import com.liquidglass.launcher.model.LauncherPrefs

object UiHelpers {

    fun dp(ctx: Context, v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics).toInt()

    fun dpf(ctx: Context, v: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics)

    fun attachSpringPress(view: View, scaleDown: Float = 0.91f) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(scaleDown).scaleY(scaleDown).setDuration(90).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(220)
                        .setInterpolator(OvershootInterpolator(2.2f))
                        .start()
                }
            }
            false
        }
    }

    fun launchApp(activity: Activity, app: AppInfo, sourceView: View?) {
        Haptics.tap(sourceView ?: activity.window.decorView)
        val intent = app.toLaunchIntent()
        val animMode = LauncherPrefs.getLaunchAnim(activity)

        try {
            val opts = when (animMode) {
                LaunchAnim.SPRING_ZOOM -> {
                    if (sourceView != null) {
                        ActivityOptions.makeScaleUpAnimation(
                            sourceView, 0, 0, sourceView.width, sourceView.height
                        ).toBundle()
                    } else null
                }
                LaunchAnim.FADE_GLIDE -> {
                    ActivityOptions.makeCustomAnimation(
                        activity, android.R.anim.fade_in, android.R.anim.fade_out
                    ).toBundle()
                }
                LaunchAnim.INSTANT -> null
            }
            if (opts != null) {
                activity.startActivity(intent, opts)
            } else {
                activity.startActivity(intent)
            }
        } catch (_: Throwable) {
            Toast.makeText(activity, "Could not open ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    fun openAppInfo(ctx: Context, pkg: String) {
        try {
            val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$pkg")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            ctx.startActivity(i)
        } catch (_: Throwable) {
            Toast.makeText(ctx, "Unable to open App Info", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestUninstall(ctx: Context, pkg: String) {
        try {
            val i = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.parse("package:$pkg")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            ctx.startActivity(i)
        } catch (_: Throwable) {
            Toast.makeText(ctx, "System app cannot be uninstalled", Toast.LENGTH_SHORT).show()
        }
    }

    fun openWebSearch(ctx: Context, query: String) {
        try {
            val uri = Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))
            val i = Intent(Intent.ACTION_VIEW, uri).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            ctx.startActivity(i)
        } catch (_: Throwable) {
            Toast.makeText(ctx, "No browser found", Toast.LENGTH_SHORT).show()
        }
    }

    fun openSystemWallpaperPicker(ctx: Context) {
        try {
            val intent = Intent(Intent.ACTION_SET_WALLPAPER)
            ctx.startActivity(Intent.createChooser(intent, "Choose Wallpaper").apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            })
        } catch (_: Throwable) {
            Toast.makeText(ctx, "Wallpaper picker unavailable", Toast.LENGTH_SHORT).show()
        }
    }

    /** Safe tiny arithmetic evaluator for quick search calculator (supports +, -, *, /, parentheses) */
    fun tryEvalMath(expr: String): String? {
        val clean = expr.replace(" ", "").replace("×", "*").replace("÷", "/")
        if (clean.length < 3 || !clean.any { it in "+-*/" }) return null
        if (!clean.all { it.isDigit() || it in "+-*/.()" }) return null
        return try {
            val res = MathParser(clean).parse()
            if (res.isNaN() || res.isInfinite()) null
            else if (res == res.toLong().toDouble()) res.toLong().toString()
            else "%.4f".format(res).trimEnd('0').trimEnd('.')
        } catch (_: Throwable) {
            null
        }
    }

    private class MathParser(private val s: String) {
        private var pos = 0

        fun parse(): Double {
            val v = parseExpr()
            if (pos != s.length) throw IllegalArgumentException("Trailing chars")
            return v
        }

        private fun parseExpr(): Double {
            var v = parseTerm()
            while (pos < s.length && (s[pos] == '+' || s[pos] == '-')) {
                val op = s[pos++]
                val rhs = parseTerm()
                v = if (op == '+') v + rhs else v - rhs
            }
            return v
        }

        private fun parseTerm(): Double {
            var v = parseFactor()
            while (pos < s.length && (s[pos] == '*' || s[pos] == '/')) {
                val op = s[pos++]
                val rhs = parseFactor()
                v = if (op == '*') v * rhs else v / rhs
            }
            return v
        }

        private fun parseFactor(): Double {
            if (pos < s.length && s[pos] == '+') { pos++; return parseFactor() }
            if (pos < s.length && s[pos] == '-') { pos++; return -parseFactor() }
            if (pos < s.length && s[pos] == '(') {
                pos++
                val v = parseExpr()
                if (pos >= s.length || s[pos++] != ')') throw IllegalArgumentException("Missing )")
                return v
            }
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            if (start == pos) throw IllegalArgumentException("Expected number")
            return s.substring(start, pos).toDouble()
        }
    }

    fun accentColor(ctx: Context): Int {
        return when (LauncherPrefs.getGlassTheme(ctx)) {
            com.liquidglass.launcher.model.GlassTheme.LIGHT_CRYSTAL -> Color.parseColor("#0284C7")
            com.liquidglass.launcher.model.GlassTheme.AURORA_GLASS -> Color.parseColor("#5EEAD4")
            else -> Color.parseColor("#67E8F9")
        }
    }
}
