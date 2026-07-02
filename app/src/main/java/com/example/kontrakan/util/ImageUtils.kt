package com.example.kontrakan.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.*

object ImageUtils {
    fun compressAndSaveImage(context: Context, uri: Uri, fileNamePrefix: String): String? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            val file = File(context.filesDir, "${fileNamePrefix}_${UUID.randomUUID()}.jpg")
            val out = FileOutputStream(file)
            
            // Compress with 80% quality to reduce file size without changing dimensions significantly
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
            
            out.flush()
            out.close()
            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
