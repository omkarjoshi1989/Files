package com.gmail.omkarjoshi1989.util

import android.content.Context
import android.os.Build
import java.io.File

enum class GallerySortOption(val label: String, val defaultAscending: Boolean) {
    DATE_CREATED("Date created", false),
    DATE_MODIFIED("Date modified", false),
    NAME("Name", true),
    SIZE("Size", false),
    TYPE("Type", true)
}

data class GallerySort(
    val option: GallerySortOption = GallerySortOption.DATE_CREATED,
    val ascending: Boolean = false
)

object GallerySortManager {
    private const val PREFS = "gallery_folder_sort_settings"

    fun get(context: Context, folderPath: String): GallerySort {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val option = prefs.getString("${folderPath}_option", null)
            ?.let { name -> GallerySortOption.entries.firstOrNull { it.name == name } }
            ?: return GallerySort()
        return GallerySort(option, prefs.getBoolean("${folderPath}_ascending", option.defaultAscending))
    }

    fun save(context: Context, folderPath: String, sort: GallerySort) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("${folderPath}_option", sort.option.name)
            .putBoolean("${folderPath}_ascending", sort.ascending)
            .apply()
    }

    fun creationTime(file: File): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                java.nio.file.Files.readAttributes(
                    file.toPath(),
                    java.nio.file.attribute.BasicFileAttributes::class.java
                ).creationTime().toMillis()
            } catch (_: Exception) {
                file.lastModified()
            }
        } else file.lastModified()

    fun sort(files: List<File>, sort: GallerySort): List<File> {
        val nameKey: (Pair<File, Long>) -> String = { it.first.name.lowercase() }
        val keyed: List<Pair<File, Long>> = when (sort.option) {
            GallerySortOption.DATE_CREATED -> files.map { it to creationTime(it) }
            GallerySortOption.DATE_MODIFIED -> files.map { it to it.lastModified() }
            GallerySortOption.SIZE -> files.map { it to it.length() }
            GallerySortOption.NAME, GallerySortOption.TYPE -> files.map { it to 0L }
        }
        val comparator: Comparator<Pair<File, Long>> = when (sort.option) {
            GallerySortOption.NAME -> compareBy(nameKey)
            GallerySortOption.TYPE -> compareBy<Pair<File, Long>> { it.first.extension.lowercase() }
                .thenBy(nameKey)
            else -> compareBy<Pair<File, Long>> { it.second }.thenBy(nameKey)
        }
        val sorted = keyed.sortedWith(comparator).map { it.first }
        return if (sort.ascending) sorted else sorted.asReversed()
    }
}
