package com.liquidglass.launcher.core

import android.content.Context
import com.liquidglass.launcher.model.AppInfo
import com.liquidglass.launcher.model.HomeItem
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object HomeLayoutStore {
    private const val PREF_NAME = "liquid_glass_layout"
    private const val KEY_PAGES = "pages_json"
    private const val KEY_DOCK = "dock_json"
    private const val KEY_HIDDEN = "hidden_apps"

    data class LayoutData(
        val pages: MutableList<MutableList<HomeItem>>,
        val dock: MutableList<String>
    )

    fun loadOrSeed(ctx: Context, installed: List<AppInfo>): LayoutData {
        val prefs = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val pagesJson = prefs.getString(KEY_PAGES, null)
        val dockJson = prefs.getString(KEY_DOCK, null)
        val validKeys = installed.map { it.componentKey }.toSet()

        if (!pagesJson.isNullOrEmpty() && !dockJson.isNullOrEmpty()) {
            try {
                val pages = parsePages(pagesJson, validKeys)
                val dock = parseStringList(dockJson).filter { it in validKeys }.toMutableList()
                if (pages.isNotEmpty() || dock.isNotEmpty()) {
                    if (pages.isEmpty()) pages.add(mutableListOf())
                    return LayoutData(pages, dock)
                }
            } catch (_: Throwable) {
                // fall through and re-seed cleanly
            }
        }

        // Seed fresh sleek multi-page Liquid Glass layout
        val dockApps = AppRepository.pickSmartDockApps(installed)
        val dockKeys = dockApps.map { it.componentKey }.toMutableList()
        val homeApps = AppRepository.pickSmartHomeApps(installed, dockKeys.toSet())

        val page0 = mutableListOf<HomeItem>()
        val page1 = mutableListOf<HomeItem>()

        // Put up to 12 primary apps on Page 0 (below the Liquid Glass clock & quick bar)
        val p0Limit = 12.coerceAtMost(homeApps.size)
        for (i in 0 until p0Limit) {
            page0.add(HomeItem.AppShortcut(UUID.randomUUID().toString(), homeApps[i].componentKey))
        }

        // Group Google apps into a sleek Liquid Glass folder on Page 1 if available
        val googleApps = installed.filter {
            it.packageName.startsWith("com.google.android.") &&
                it.componentKey !in dockKeys &&
                homeApps.take(p0Limit).none { h -> h.componentKey == it.componentKey }
        }.take(6)

        if (googleApps.size >= 2) {
            page1.add(
                HomeItem.Folder(
                    id = UUID.randomUUID().toString(),
                    name = "Google",
                    appKeys = googleApps.map { it.componentKey }.toMutableList()
                )
            )
        }

        val usedInFolder = googleApps.map { it.componentKey }.toSet()
        for (i in p0Limit until homeApps.size) {
            val k = homeApps[i].componentKey
            if (k !in usedInFolder) {
                page1.add(HomeItem.AppShortcut(UUID.randomUUID().toString(), k))
            }
        }

        val pages = mutableListOf(page0)
        if (page1.isNotEmpty()) pages.add(page1)

        val layout = LayoutData(pages, dockKeys)
        save(ctx, layout)
        return layout
    }

    fun save(ctx: Context, layout: LayoutData) {
        val pagesArr = JSONArray()
        for (page in layout.pages) {
            val arr = JSONArray()
            for (item in page) {
                val obj = JSONObject()
                when (item) {
                    is HomeItem.AppShortcut -> {
                        obj.put("type", "app")
                        obj.put("id", item.id)
                        obj.put("key", item.componentKey)
                    }
                    is HomeItem.Folder -> {
                        obj.put("type", "folder")
                        obj.put("id", item.id)
                        obj.put("name", item.name)
                        val keysArr = JSONArray()
                        item.appKeys.forEach { keysArr.put(it) }
                        obj.put("keys", keysArr)
                    }
                }
                arr.put(obj)
            }
            pagesArr.put(arr)
        }
        val dockArr = JSONArray()
        layout.dock.forEach { dockArr.put(it) }

        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_PAGES, pagesArr.toString())
            .putString(KEY_DOCK, dockArr.toString())
            .apply()
    }

    fun reset(ctx: Context) {
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .remove(KEY_PAGES)
            .remove(KEY_DOCK)
            .apply()
    }

    fun getHiddenApps(ctx: Context): MutableSet<String> {
        val set = ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_HIDDEN, emptySet()) ?: emptySet()
        return HashSet(set)
    }

    fun setHiddenApps(ctx: Context, hidden: Set<String>) {
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
            .putStringSet(KEY_HIDDEN, HashSet(hidden))
            .apply()
    }

    private fun parsePages(json: String, validKeys: Set<String>): MutableList<MutableList<HomeItem>> {
        val pages = mutableListOf<MutableList<HomeItem>>()
        val root = JSONArray(json)
        for (i in 0 until root.length()) {
            val arr = root.getJSONArray(i)
            val page = mutableListOf<HomeItem>()
            for (j in 0 until arr.length()) {
                val obj = arr.getJSONObject(j)
                val type = obj.optString("type", "app")
                val id = obj.optString("id", UUID.randomUUID().toString())
                if (type == "folder") {
                    val name = obj.optString("name", "Folder")
                    val keysArr = obj.optJSONArray("keys") ?: JSONArray()
                    val keys = mutableListOf<String>()
                    for (k in 0 until keysArr.length()) {
                        val key = keysArr.optString(k)
                        if (key in validKeys) keys.add(key)
                    }
                    if (keys.isNotEmpty()) {
                        page.add(HomeItem.Folder(id, name, keys))
                    }
                } else {
                    val key = obj.optString("key")
                    if (key in validKeys) {
                        page.add(HomeItem.AppShortcut(id, key))
                    }
                }
            }
            pages.add(page)
        }
        return pages
    }

    private fun parseStringList(json: String): List<String> {
        val arr = JSONArray(json)
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            out.add(arr.getString(i))
        }
        return out
    }
}
