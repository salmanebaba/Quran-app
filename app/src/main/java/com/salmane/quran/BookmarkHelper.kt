package com.salmane.quran

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

object BookmarkHelper {
    fun saveOrUpdateBookmark(context: Context, bookmark: Bookmark, oldTimestamp: Long?) {
        val prefs = context.getSharedPreferences("SimpleQuranData", Context.MODE_PRIVATE)
        val gson = Gson()
        val list = getBookmarks(context).toMutableList()

        if (oldTimestamp != null) {
            list.removeAll { it.timestamp == oldTimestamp }
        }

        list.add(0, bookmark)
        prefs.edit { putString("bookmarks_list", gson.toJson(list)) }
    }

    fun deleteBookmark(context: Context, bookmark: Bookmark) {
        val prefs = context.getSharedPreferences("SimpleQuranData", Context.MODE_PRIVATE)
        val gson = Gson()
        val list = getBookmarks(context).toMutableList()
        list.removeAll { it.timestamp == bookmark.timestamp }
        prefs.edit { putString("bookmarks_list", gson.toJson(list)) }
    }

    fun renameBookmark(context: Context, bookmark: Bookmark, newName: String) {
        val prefs = context.getSharedPreferences("SimpleQuranData", Context.MODE_PRIVATE)
        val gson = Gson()
        val list = getBookmarks(context).toMutableList()
        val index = list.indexOfFirst { it.timestamp == bookmark.timestamp }
        if (index != -1) {
            list[index] = list[index].copy(surahName = newName)
            prefs.edit { putString("bookmarks_list", gson.toJson(list)) }
        }
    }

    fun getBookmarks(context: Context): List<Bookmark> {
        val prefs = context.getSharedPreferences("SimpleQuranData", Context.MODE_PRIVATE)
        val json = prefs.getString("bookmarks_list", "[]")
        return try {
            val type = object : TypeToken<List<Bookmark>>() {}.type
            Gson().fromJson(json, type) ?: emptyList()
        } catch (_: Exception) { emptyList() }
    }
}
