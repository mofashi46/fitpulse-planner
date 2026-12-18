package com.fitpulse.planner.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/** 应用主题背景只保存在私有目录，不写入备份。 */
object ThemeBackgroundStore {
    private const val FILE_NAME = "theme_background.jpg"
    private const val MAX_BYTES = 5 * 1024 * 1024

    fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    suspend fun saveFromUri(context: Context, uri: Uri): Boolean {
        val bytes = MealPhotoStore.encodeForCloud(context, uri, maxEdge = 1600) ?: return false
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) return false
        val target = file(context)
        val temp = File(context.filesDir, "$FILE_NAME.tmp")
        return runCatching {
            FileOutputStream(temp).use { it.write(bytes) }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            target.isFile
        }.getOrDefault(false).also { temp.delete() }
    }

    fun clear(context: Context) {
        val target = file(context)
        if (target.exists()) target.delete()
        File(context.filesDir, "$FILE_NAME.tmp").delete()
    }
}
