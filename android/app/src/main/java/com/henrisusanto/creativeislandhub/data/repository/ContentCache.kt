package com.henrisusanto.creativeislandhub.data.repository

import java.io.File

/** Persistent copy of the last successfully loaded catalog payload. */
interface ContentCache {
    fun read(): String?

    fun write(payload: String)
}

/**
 * Stores the catalog in a single file inside app-private storage.
 *
 * Writes are best-effort: a cache failure must never break a successful network load.
 */
class FileContentCache(private val file: File) : ContentCache {

    override fun read(): String? = runCatching {
        if (file.exists()) file.readText() else null
    }.getOrNull()

    override fun write(payload: String) {
        runCatching {
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, "${file.name}.tmp")
            temp.writeText(payload)
            if (!temp.renameTo(file)) {
                file.writeText(payload)
                temp.delete()
            }
        }
    }
}
