package com.liquidglass.launcher.model

import android.content.ComponentName
import android.content.Intent

data class AppInfo(
    val label: String,
    val packageName: String,
    val activityName: String,
    val category: AppCategory,
    val isSystemApp: Boolean = false
) {
    val componentKey: String
        get() = "$packageName/$activityName"

    fun toLaunchIntent(): Intent {
        return Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            component = ComponentName(packageName, activityName)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
    }
}

enum class AppCategory(val title: String) {
    ALL("All"),
    SOCIAL("Social"),
    MEDIA("Media"),
    GAMES("Games"),
    TOOLS("Tools"),
    GOOGLE("Google")
}
