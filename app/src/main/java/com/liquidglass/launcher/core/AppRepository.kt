package com.liquidglass.launcher.core

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import com.liquidglass.launcher.model.AppCategory
import com.liquidglass.launcher.model.AppInfo
import com.liquidglass.launcher.model.IconShape
import com.liquidglass.launcher.model.LauncherPrefs
import java.util.concurrent.Executors

object AppRepository {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newFixedThreadPool(2)

    // Sized modestly to stay feather-light on 4GB Realme C83 while holding ~120 crisp icons
    private val maxKb = (Runtime.getRuntime().maxMemory() / 1024 / 10).toInt().coerceIn(8 * 1024, 28 * 1024)
    private val iconCache = object : LruCache<String, Bitmap>(maxKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    @Volatile
    private var cachedApps: List<AppInfo> = emptyList()

    @Volatile
    private var cachedShape: IconShape? = null

    fun getCachedApps(): List<AppInfo> = cachedApps

    fun loadAppsAsync(ctx: Context, onLoaded: (List<AppInfo>) -> Unit) {
        val appCtx = ctx.applicationContext
        ioExecutor.execute {
            val apps = queryInstalledApps(appCtx)
            cachedApps = apps
            mainHandler.post { onLoaded(apps) }
        }
    }

    fun queryInstalledApps(ctx: Context): List<AppInfo> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val myPkg = ctx.packageName
        val seen = HashSet<String>()
        val list = ArrayList<AppInfo>(resolved.size)

        for (ri in resolved) {
            val ai = ri.activityInfo ?: continue
            val pkg = ai.packageName ?: continue
            val cls = ai.name ?: continue
            if (pkg == myPkg) continue // don't clutter launcher with itself
            val key = "$pkg/$cls"
            if (!seen.add(key)) continue

            val label = try {
                ri.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
            } catch (_: Throwable) {
                pkg
            }

            val appInfo = ai.applicationInfo
            val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val category = classifyApp(pkg, label, appInfo)
            list.add(AppInfo(label = label, packageName = pkg, activityName = cls, category = category, isSystemApp = isSys))
        }

        list.sortBy { it.label.lowercase() }
        return list
    }

    private fun classifyApp(pkg: String, label: String, info: ApplicationInfo?): AppCategory {
        val p = pkg.lowercase()
        val l = label.lowercase()

        if (p.startsWith("com.google.android.") || p == "com.android.vending" || p == "com.android.chrome") {
            return AppCategory.GOOGLE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && info != null) {
            when (info.category) {
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
                ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_IMAGE -> return AppCategory.MEDIA
            }
        }
        return when {
            listOf("whatsapp", "instagram", "facebook", "snapchat", "telegram", "twitter", "x.", "discord", "reddit", "messenger", "linkedin", "threads", "sharechat", "moj").any { p.contains(it) || l.contains(it) } -> AppCategory.SOCIAL
            listOf("youtube", "spotify", "netflix", "prime", "hotstar", "jio", "music", "gallery", "photos", "camera", "video", "vlc", "player", "wynk", "gaana", "mxplayer", "capcut").any { p.contains(it) || l.contains(it) } -> AppCategory.MEDIA
            listOf("game", "pubg", "bgmi", "freefire", "cod", "clash", "minecraft", "roblox", "ludo", "candy", "subway", "chess", "temple", "ea.", "supercell", "genshin").any { p.contains(it) || l.contains(it) } -> AppCategory.GAMES
            else -> AppCategory.TOOLS
        }
    }

    fun getIcon(ctx: Context, app: AppInfo, targetSizePx: Int): Bitmap? {
        val shape = LauncherPrefs.getIconShape(ctx)
        val addRim = LauncherPrefs.isPrismGlint(ctx)
        if (cachedShape != shape) {
            iconCache.evictAll()
            cachedShape = shape
        }
        val key = "${app.componentKey}|${shape.id}|${targetSizePx}|$addRim"
        return iconCache.get(key)
    }

    fun loadIconAsync(ctx: Context, app: AppInfo, targetSizePx: Int, callback: (Bitmap?) -> Unit) {
        val existing = getIcon(ctx, app, targetSizePx)
        if (existing != null && !existing.isRecycled) {
            callback(existing)
            return
        }
        val appCtx = ctx.applicationContext
        val shape = LauncherPrefs.getIconShape(appCtx)
        val addRim = LauncherPrefs.isPrismGlint(appCtx)
        val key = "${app.componentKey}|${shape.id}|${targetSizePx}|$addRim"

        ioExecutor.execute {
            val bmp = try {
                val pm = appCtx.packageManager
                val drawable = pm.getActivityIcon(app.toLaunchIntent().component!!)
                IconShaper.createShapedIcon(drawable, targetSizePx, shape, addRim)
            } catch (_: Throwable) {
                try {
                    val drawable = appCtx.packageManager.getApplicationIcon(app.packageName)
                    IconShaper.createShapedIcon(drawable, targetSizePx, shape, addRim)
                } catch (_: Throwable) {
                    null
                }
            }
            if (bmp != null) {
                iconCache.put(key, bmp)
            }
            mainHandler.post { callback(bmp) }
        }
    }

    fun invalidateIconCache() {
        iconCache.evictAll()
    }

    fun trimIconCache(aggressive: Boolean): Int {
        val beforeKb = iconCache.size()
        if (aggressive) {
            iconCache.evictAll()
        } else {
            iconCache.trimToSize((beforeKb * 0.45).toInt())
        }
        return (beforeKb - iconCache.size()).coerceAtLeast(0)
    }

    fun findByKey(key: String): AppInfo? = cachedApps.find { it.componentKey == key }

    fun pickSmartDockApps(apps: List<AppInfo>): List<AppInfo> {
        val targets = listOf(
            listOf("dialer", "phone", "telecom", "call"),
            listOf("messaging", "messages", "mms", "sms", "whatsapp"),
            listOf("chrome", "browser", "firefox", "brave", "opera"),
            listOf("camera", "cam")
        )
        val chosen = ArrayList<AppInfo>()
        val used = HashSet<String>()
        for (keywords in targets) {
            val match = apps.firstOrNull { app ->
                !used.contains(app.componentKey) && keywords.any { kw ->
                    app.packageName.lowercase().contains(kw) || app.label.lowercase() == kw
                }
            }
            if (match != null) {
                chosen.add(match)
                used.add(match.componentKey)
            }
        }
        // Fill up to 4 dock apps if any missing
        for (app in apps) {
            if (chosen.size >= 4) break
            if (used.add(app.componentKey)) chosen.add(app)
        }
        return chosen
    }

    fun pickSmartHomeApps(apps: List<AppInfo>, dockKeys: Set<String>): List<AppInfo> {
        val preferredKeywords = listOf(
            "settings", "play store", "vending", "youtube", "photos", "gallery",
            "whatsapp", "instagram", "maps", "gmail", "clock", "calculator",
            "calendar", "contacts", "files", "spotify", "chrome", "telegram",
            "drive", "keep", "music", "recorder", "notes"
        )
        val chosen = ArrayList<AppInfo>()
        val used = HashSet<String>(dockKeys)

        for (kw in preferredKeywords) {
            val match = apps.firstOrNull { app ->
                !used.contains(app.componentKey) &&
                    (app.label.lowercase().contains(kw) || app.packageName.lowercase().contains(kw))
            }
            if (match != null) {
                chosen.add(match)
                used.add(match.componentKey)
            }
        }
        // Append remaining apps so user gets rich multi-page home immediately
        for (app in apps) {
            if (chosen.size >= 28) break
            if (used.add(app.componentKey)) chosen.add(app)
        }
        return chosen
    }
}
