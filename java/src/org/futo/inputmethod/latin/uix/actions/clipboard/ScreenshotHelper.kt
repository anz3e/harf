package org.futo.inputmethod.latin.uix.actions.clipboard

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.futo.inputmethod.latin.uix.actions.throwIfDebug
import org.futo.inputmethod.latin.uix.getSetting
import org.futo.inputmethod.latin.uix.getSettingFlow

val SupportsAddingScreenshots = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

private const val RECENT_SCREENSHOT_LOOKBACK_SEC = 180L

internal fun buildScreenshotSelection(sdkInt: Int, includeIdFilter: Boolean = true): String {
    val pathCondition = if (sdkInt >= Build.VERSION_CODES.Q) {
        "(${MediaStore.Images.Media.RELATIVE_PATH} LIKE '%Screenshot%' OR ${MediaStore.Images.Media.DISPLAY_NAME} LIKE 'Screenshot%') AND ${MediaStore.Images.Media.IS_PENDING} = 0 AND ${MediaStore.Images.Media.SIZE} > 0"
    } else {
        "(${MediaStore.Images.Media.DATA} LIKE '%Screenshot%' OR ${MediaStore.Images.Media.DISPLAY_NAME} LIKE 'Screenshot%') AND ${MediaStore.Images.Media.SIZE} > 0"
    }
    return if (includeIdFilter) {
        "$pathCondition AND ${MediaStore.Images.Media._ID} > ?"
    } else {
        pathCondition
    }
}

internal fun inferMimeFromDisplayName(displayName: String?): String? {
    val lower = displayName?.lowercase() ?: return null
    return when {
        lower.endsWith(".png") -> "image/png"
        lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
        lower.endsWith(".webp") -> "image/webp"
        else -> null
    }
}

interface ScreenshotListener {
    suspend fun onScreenshotAdded(mime: String, uri: Uri, timestampMs: Long): Boolean
    fun onScreenshotChange(uri: Uri, checkTrashed: suspend () -> Boolean)
}

class ScreenshotHelper(
    val context: Context,
    val lifecycleScope: LifecycleCoroutineScope,
    val listener: ScreenshotListener
) {
    companion object {
        private val TAG = "ScreenshotHelper"
        private const val MAX_TRIES = 3

        val permission =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                Manifest.permission.READ_MEDIA_IMAGES
            else Manifest.permission.READ_EXTERNAL_STORAGE
    }

    // Returns true if we can confirm that the given URI exists and is not trashed
    internal fun safeQueryExists(uri: Uri): Boolean {
        return try {
            if(Build.VERSION.SDK_INT >= 30) {
                // Using the IS_TRASHED column introduced in API 30
                contentResolver.query(
                    uri,
                    arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.IS_TRASHED),
                    null, null, null
                )?.use { cursor ->
                    cursor.count > 0 && cursor.moveToFirst() && run {
                        val idx = cursor.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
                        (idx == -1) || (cursor.getInt(idx) == 0)
                    }
                } == true
            } else {
                contentResolver.query(
                    uri,
                    arrayOf(MediaStore.MediaColumns._ID),
                    null, null, null
                )?.use { cursor ->
                    cursor.count > 0 && cursor.moveToFirst()
                } == true
            }
        } catch (e: Exception) {
            // Assume IllegalStateException / SecurityException means it's gone
            false
        }
    }

    private val contentResolver = context.contentResolver
    private val scanMutex = Mutex()
    private var lastSeenId: Long = -1L
    // Harf: a screenshot that keeps failing is passed over, so that it can't hold back later ones
    private var failedId: Long = -1L
    private var failures = 0
    private var baselineInitialized = false
    private var observer: ContentObserver? = null

    private fun registerObserver() {
        lifecycleScope.launch {
            val needsRetry = handleNewScreenshot()
            if (needsRetry) {
                delay(600L)
                handleNewScreenshot()
            }
        }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)

                if(uri != null) {
                    listener.onScreenshotChange(uri) { withContext(Dispatchers.IO) {
                        !safeQueryExists(uri)
                    } }
                }

                lifecycleScope.launch {
                    delay(150L)
                    val needsRetry = handleNewScreenshot()
                    if (needsRetry) {
                        delay(600L)
                        handleNewScreenshot()
                    }
                }
            }
        }
        this.observer = observer

        try {
            contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
            Log.d(TAG, "ContentObserver registered")
        }catch(e: Exception) {
            throwIfDebug(e)
        }
    }

    private fun unregisterObserver() {
        observer?.let {
            try {
                contentResolver.unregisterContentObserver(it)
            }catch(e: Exception) {
                throwIfDebug(e)
            }
        }
        observer = null
    }

    private fun hasPermission() = ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED

    private var settingsObservingJob = lifecycleScope.launch {
        context.getSettingFlow(ClipboardSaveScreenshots).collect {
            if(it && observer == null && hasPermission()) {
                registerObserver()
            }else if(!it && observer != null) {
                unregisterObserver()
            }
        }
    }

    fun onKeyboardOpened() {
        if (!SupportsAddingScreenshots) return
        if (!context.getSetting(ClipboardSaveScreenshots)) return
        if (!hasPermission()) return

        if (observer == null) {
            registerObserver()
        } else {
            lifecycleScope.launch {
                val needsRetry = handleNewScreenshot()
                if (needsRetry) {
                    delay(600L)
                    handleNewScreenshot()
                }
            }
        }
    }

    fun onDestroy() {
        unregisterObserver()
        settingsObservingJob.cancel()
    }

    private fun seedBaselineLocked(collectionUri: Uri) {
        val cutoffSec = (System.currentTimeMillis() / 1000L) - RECENT_SCREENSHOT_LOOKBACK_SEC
        val selection = "${buildScreenshotSelection(Build.VERSION.SDK_INT, includeIdFilter = false)} AND ${MediaStore.Images.Media.DATE_ADDED} < ?"
        val queryArgs = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(cutoffSec.toString()))
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(MediaStore.Images.Media._ID))
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                putInt(ContentResolver.QUERY_ARG_LIMIT, 1)
            }
        }
        contentResolver.query(
            collectionUri,
            arrayOf(MediaStore.Images.Media._ID),
            queryArgs,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                lastSeenId = cursor.getLong(idIdx)
            }
        }
        baselineInitialized = true
    }

    internal suspend fun handleNewScreenshot(): Boolean = withContext(Dispatchers.IO) {
        if (!SupportsAddingScreenshots) return@withContext false
        if (!context.getSetting(ClipboardSaveScreenshots)) return@withContext false
        if (!hasPermission()) return@withContext false

        scanMutex.withLock {
            val pathKey = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.RELATIVE_PATH
            } else {
                MediaStore.Images.Media.DATA
            }

            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.MIME_TYPE,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATE_ADDED,
                pathKey
            )

            val collectionUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            var needsRetry = false

            try {
                if (!baselineInitialized) {
                    seedBaselineLocked(collectionUri)
                }

                val selection = buildScreenshotSelection(Build.VERSION.SDK_INT, includeIdFilter = true)
                val queryArgs = Bundle().apply {
                    putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                    putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(lastSeenId.toString()))
                    putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(MediaStore.Images.Media._ID))
                    putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_ASCENDING)
                }

                contentResolver.query(
                    collectionUri,
                    projection,
                    queryArgs,
                    null
                )?.use { cursor ->
                    if (!cursor.moveToFirst()) return@withLock false

                    val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
                    val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                    val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                    val now = System.currentTimeMillis()

                    do {
                        val id = cursor.getLong(idIdx)
                        if (id <= lastSeenId) continue

                        val itemUri = ContentUris.withAppendedId(collectionUri, id)
                        val displayName = cursor.getString(nameIdx)
                        val mime = cursor.getString(mimeIdx)?.takeIf { it.isNotBlank() }
                            ?: contentResolver.getType(itemUri)
                            ?: inferMimeFromDisplayName(displayName)
                        if (mime == null) {
                            lastSeenId = id
                            continue
                        }

                        val dateAddedSec = cursor.getLong(dateIdx)
                        val candidateMs = dateAddedSec * 1000L
                        val timestampMs = if (dateAddedSec > 0L && candidateMs in (now - 86_400_000L)..(now + 60_000L)) {
                            candidateMs
                        } else {
                            now
                        }

                        val saved = listener.onScreenshotAdded(mime, itemUri, timestampMs)
                        if (saved) {
                            lastSeenId = id
                        } else if (failedId == id && ++failures >= MAX_TRIES) {
                            lastSeenId = id
                        } else {
                            if (failedId != id) {
                                failedId = id
                                failures = 1
                            }
                            needsRetry = true
                            break
                        }
                    } while (cursor.moveToNext())
                }
            } catch (e: Exception) {
                if (e.message?.let {
                    it.contains("volume", ignoreCase = true)
                        && it.contains("not found", ignoreCase = true)
                } == true) {
                    return@withLock false
                }

                throwIfDebug(e)
            }
            needsRetry
        }
    }


}