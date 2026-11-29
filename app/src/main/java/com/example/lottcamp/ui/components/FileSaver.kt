package com.example.lottcamp.ui.components

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.lottcamp.domain.Campsite
import com.example.lottcamp.domain.Reservation
import com.example.lottcamp.domain.toCsv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream

/** Saves files to shared storage through MediaStore. */
object FileSaver {

    /**
     * Writes a new file into [collection] under [relativePath]. Needs Android 10+. Returns true on success.
     *
     * @param collection MediaStore collection, for example the Downloads or Images content URI.
     * @param write Writes the file contents to the stream.
     */
    suspend fun save(
        context: Context,
        collection: Uri,
        fileName: String,
        mimeType: String,
        relativePath: String,
        write: (OutputStream) -> Unit,
    ): Boolean =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(collection, values) ?: return@withContext false
            try {
                resolver.openOutputStream(uri)?.use(write) ?: error("Couldn't open the file")
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                false
            }
        }

    /**
     * Saves [reservation] as a CSV file in Downloads/LottCamp and returns a message describing the result.
     *
     * @param campsite Campsite the reservation is for, or null when it is unknown.
     */
    suspend fun saveReservationCsv(context: Context, reservation: Reservation, campsite: Campsite?): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return "Saving files needs Android 10 or newer."
        val saved = save(
            context,
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            "lottcamp-reservation-${reservation.id}.csv",
            "text/csv",
            "Download/LottCamp",
        ) { it.write(reservation.toCsv(campsite).toByteArray()) }
        return if (saved) "CSV saved to Downloads/LottCamp." else "Couldn't save the CSV."
    }
}
