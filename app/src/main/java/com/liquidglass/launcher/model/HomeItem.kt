package com.liquidglass.launcher.model

sealed class HomeItem {
    abstract val id: String

    data class AppShortcut(
        override val id: String,
        val componentKey: String
    ) : HomeItem()

    data class Folder(
        override val id: String,
        var name: String,
        val appKeys: MutableList<String>
    ) : HomeItem()
}
