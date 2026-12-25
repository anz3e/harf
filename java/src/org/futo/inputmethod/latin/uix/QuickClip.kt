package org.futo.inputmethod.latin.uix

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment.Companion.CenterVertically
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.futo.inputmethod.accessibility.AccessibilityUtils
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.common.Constants
import org.futo.inputmethod.latin.uix.actions.clipboard.ClipboardEntry
import org.futo.inputmethod.latin.uix.actions.clipboard.ClipboardQuickClipsEnabled
import org.futo.inputmethod.latin.uix.actions.clipboard.ClipboardThumbCache
import org.futo.inputmethod.latin.uix.actions.clipboard.ClipboardUtil
import org.futo.inputmethod.latin.uix.actions.clipboard.clipboardDir
import org.futo.inputmethod.latin.uix.actions.clipboard.createClipboardImageUri
import org.futo.inputmethod.latin.uix.theme.Typography
import java.io.File

internal const val QUICK_CLIP_WINDOW_MS = 3L * 60L * 1000L
internal const val MAX_QUICK_CLIPS = 4

enum class QuickClipKind {
    FullString,
    NumericCode,
    EmailAddress,
    Link
}

@get:DrawableRes
val QuickClipKind.icon: Int get() =
    when(this) {
        QuickClipKind.FullString -> R.drawable.clipboard
        QuickClipKind.NumericCode -> R.drawable.hash
        QuickClipKind.EmailAddress -> R.drawable.at_sign
        QuickClipKind.Link -> R.drawable.link
    }

@get:StringRes
val QuickClipKind.accessibilityDescription: Int get() =
    when(this) {
        QuickClipKind.FullString -> R.string.quick_clip_full_string
        QuickClipKind.NumericCode -> R.string.quick_clip_numeric_code
        QuickClipKind.EmailAddress -> R.string.quick_clip_email_address
        QuickClipKind.Link -> R.string.quick_clip_url
    }

// The order here defines which ones to favor when theres a duplicate
// (e.g. if the text is only an email, EmailAddress will be favored over FullString)
private val regexes = mapOf(
    QuickClipKind.EmailAddress to """[\w\-\.\+]+@([\w-]+\.)+[\w-]{2,}""".toRegex(),
    QuickClipKind.Link to """https?:\/\/(www\.)?[-a-zA-Z0-9@:%._\+~#=]{1,256}\.[a-zA-Z0-9()]{1,6}\b([-a-zA-Z0-9()@:%_\+.~#?&\/\/=]*)""".toRegex(),
    QuickClipKind.NumericCode to """\b(?=[A-Z0-9]{5,8}\b)(?=.*\d)[A-Z0-9]+\b""".toRegex(),
    QuickClipKind.FullString to """.+""".toRegex(setOf(RegexOption.DOT_MATCHES_ALL)),
)

private val sensitiveRegexes = mapOf(
    QuickClipKind.FullString to """.+""".toRegex(setOf(RegexOption.DOT_MATCHES_ALL))
)

data class QuickClipItem(
    val kind: QuickClipKind,
    val text: String,
    val occurrenceIndex: Int,
    val clipId: String = "",
    val isSensitive: Boolean = false,
    val uri: Uri? = null,
    val mimeTypes: List<String> = emptyList(),
    val backingFile: String? = null,
)

data class QuickClipState(
    val texts: List<QuickClipItem>,
    val image: Uri? = null,
    val imageMimeTypes: List<String> = emptyList(),
    val validUntil: Long,
    val isSensitive: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val imageClipId: String = "",
    val imageBackingFile: String? = null,
) {
    fun withoutClip(clipId: String): QuickClipState? {
        if (clipId.isEmpty()) return null
        val remainingTexts = texts.filterNot { it.clipId == clipId }
        val clearImage = imageClipId == clipId
        val remainingImage = if (clearImage) null else image
        val remainingImageBackingFile = if (clearImage) null else imageBackingFile
        val hasImage = remainingImage != null || remainingImageBackingFile != null
        val remainingImageMimes = if (hasImage) imageMimeTypes else emptyList()
        return if (remainingTexts.isEmpty() && !hasImage) {
            null
        } else {
            copy(
                texts = remainingTexts,
                image = remainingImage,
                imageMimeTypes = remainingImageMimes,
                imageBackingFile = remainingImageBackingFile,
            )
        }
    }
}

fun QuickClipState?.filterIfDismissed(now: Long = System.currentTimeMillis()): QuickClipState? {
    if (this == null) return null
    if (this.createdAt < QuickClip.timeOfDismissal) return null
    if (this.validUntil > 0L && now > this.validUntil) return null

    val remainingTexts = texts.filterNot { it.clipId.isNotEmpty() && it.clipId in QuickClip.dismissedClipIds }
    val clearImage = imageClipId.isNotEmpty() && imageClipId in QuickClip.dismissedClipIds
    val remainingImage = if (clearImage) null else image
    val remainingImageBackingFile = if (clearImage) null else imageBackingFile
    val hasImage = remainingImage != null || remainingImageBackingFile != null
    val remainingImageMimes = if (hasImage) imageMimeTypes else emptyList()
    return if (remainingTexts.isEmpty() && !hasImage) {
        null
    } else if (remainingTexts.size == texts.size && remainingImage == image && remainingImageBackingFile == imageBackingFile) {
        this
    } else {
        copy(
            texts = remainingTexts,
            image = remainingImage,
            imageMimeTypes = remainingImageMimes,
            imageBackingFile = remainingImageBackingFile,
        )
    }
}

/**
 * What the strip shows for the recent copies: only the newest one, large, plus a count of the
 * older ones. Keeping one clip on screen is what makes its text readable.
 */
internal data class QuickClipStripContent(
    /** The newest copy's full text, null when the newest copy is only a picture. */
    val main: QuickClipItem?,
    /** Codes, emails and links found inside the newest copy. */
    val extracts: List<QuickClipItem>,
    val olderCount: Int,
)

internal fun quickClipStripContent(state: QuickClipState): QuickClipStripContent {
    val newestId = state.texts.lastOrNull()?.clipId ?: state.imageClipId
    val newest = state.texts.filter { it.clipId == newestId }
    val main = newest.maxByOrNull { it.text.length }
    val extracts = newest.filter { it !== main }
        .sortedBy { if (it.kind == QuickClipKind.NumericCode) 0 else 1 }
        .take(2)
    val older = (state.texts.map { it.clipId } +
            listOfNotNull(state.imageClipId.takeIf { it.isNotEmpty() }))
        .distinct()
        .count { it != newestId }
    return QuickClipStripContent(main, extracts, older)
}

/** The text of a pill: the whole clip for the main one, so the strip can wrap it over two lines. */
internal fun quickClipLabel(text: String, kind: QuickClipKind, sensitive: Boolean): String {
    val flat = text.trim().take(200).replace(Regex("\\s+"), " ")
    val shown = if (kind == QuickClipKind.Link) {
        flat.removePrefix("https://").removePrefix("http://")
    } else {
        flat
    }
    return if (sensitive) "•".repeat(shown.length.coerceAtMost(24)) else shown
}

/** Up to this many characters fit on one line at the bigger size. */
private const val QUICK_CLIP_ONE_LINE = 24

@Composable
private fun QuickClipPill(
    icon: Painter?,
    contentDescription: String,
    text: String?,
    uri: Uri?,
    backingFile: String? = null,
    modifier: Modifier = Modifier,
    onActivate: () -> Unit
) {
    val context = LocalContext.current
    val thumbBitmap = remember(backingFile) {
        if (text == null && backingFile != null) {
            val thumbnail = ClipboardUtil.thumbnailFor(File(context.clipboardDir, backingFile))
            if (thumbnail.exists()) {
                ClipboardThumbCache.getOrPut(thumbnail.name) {
                    BitmapFactory.decodeFile(thumbnail.absolutePath)?.asImageBitmap()
                }
            } else {
                null
            }
        } else {
            null
        }
    }
    Box(modifier.fillMaxHeight().clickable {
        onActivate()
    }.padding(horizontal = 2.dp, vertical = 1.dp).clearAndSetSemantics {
        this.role = Role.Button
        this.contentDescription = contentDescription
        this.onClick(action = { onActivate(); true })
    }) {
        Surface(
            color = LocalKeyboardScheme.current.keyboardContainer,
            shape = RoundedCornerShape(8.dp)
        ) {
            CompositionLocalProvider(LocalContentColor provides LocalKeyboardScheme.current.onKeyboardContainer) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp).fillMaxHeight()
                ) {
                    if (icon != null) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                    }

                    if (text != null) {
                        // Sized in dp so two lines always fit the strip's fixed height.
                        val oneLine = text.length <= QUICK_CLIP_ONE_LINE
                        val density = LocalDensity.current
                        val size = with(density) { (if (oneLine) 16.dp else 13.dp).toSp() }
                        val lineHeight = with(density) { (if (oneLine) 20.dp else 16.dp).toSp() }
                        Text(
                            text,
                            style = Typography.Small.copy(fontSize = size, lineHeight = lineHeight),
                            maxLines = if (oneLine) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else if (thumbBitmap != null) {
                        Image(
                            bitmap = thumbBitmap,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    } else if (uri != null || backingFile != null) {
                        Icon(painterResource(R.drawable.image), contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
fun RowScope.QuickClipView(
    state: QuickClipState,
    onShowOlder: () -> Unit = {},
    onItemUsed: (QuickClipState?) -> Unit
) {
    val manager = if(!LocalInspectionMode.current) {
        LocalManager.current
    } else {
        null
    }
    val context = LocalContext.current

    val anySensitive = state.isSensitive || state.texts.any { it.isSensitive }
    val shouldObscure = if(!LocalInspectionMode.current) remember(anySensitive) {
        if(anySensitive) {
            AccessibilityUtils.init(context)
            AccessibilityUtils.getInstance().shouldObscureInput()
        } else {
            false
        }
    } else anySensitive

    val view = LocalView.current
    val content = quickClipStripContent(state)

    fun pasteImage(clipId: String, uri: Uri?, backingFile: String?, mimeTypes: List<String>) {
        val remaining = state.withoutClip(clipId)
        if (clipId.isNotEmpty()) QuickClip.markClipDismissed(clipId) else QuickClip.markQuickClipDismissed()
        manager!!.performHapticAndAudioFeedback(Constants.CODE_TAB, view)
        val targetUri = backingFile?.let { file ->
            mimeTypes.firstOrNull()?.let { mime ->
                createClipboardImageUri(context, file, mime)
            }
        } ?: uri
        if (targetUri != null) {
            manager.typeUri(targetUri, mimeTypes)
        }
        onItemUsed(remaining)
    }

    fun pasteText(clipItem: QuickClipItem) {
        val remaining = state.withoutClip(clipItem.clipId)
        if (clipItem.clipId.isNotEmpty()) QuickClip.markClipDismissed(clipItem.clipId) else QuickClip.markQuickClipDismissed()
        manager!!.performHapticAndAudioFeedback(Constants.CODE_TAB, view)
        val toPaste = if (clipItem.text.lastOrNull()?.isWhitespace() == true) {
            clipItem.text
        } else {
            "${clipItem.text} "
        }
        manager.typeText(toPaste)
        onItemUsed(remaining)
    }

    @Composable
    fun textPill(clipItem: QuickClipItem, modifier: Modifier) {
        val itemSensitive = state.isSensitive || clipItem.isSensitive
        QuickClipPill(
            icon = painterResource(clipItem.kind.icon),
            contentDescription = if(shouldObscure && itemSensitive) {
                stringResource(clipItem.kind.accessibilityDescription,
                    stringResource(R.string.quick_clip_content_obscured))
            } else {
                stringResource(clipItem.kind.accessibilityDescription, clipItem.text)
            },
            text = quickClipLabel(clipItem.text, clipItem.kind, itemSensitive),
            uri = null,
            modifier = modifier,
        ) {
            pasteText(clipItem)
        }
    }

    Row(Modifier.weight(1.0f).fillMaxHeight()) {
        val main = content.main
        val mainIsImage = main == null ||
            ((main.uri != null || main.backingFile != null) && main.text.isEmpty())

        if (state.image != null || state.imageBackingFile != null) {
            QuickClipPill(
                icon = painterResource(R.drawable.clipboard),
                contentDescription = stringResource(R.string.quick_clip_image),
                text = null,
                uri = state.image,
                backingFile = state.imageBackingFile,
                modifier = if (main == null) Modifier.weight(1.0f) else Modifier,
            ) {
                pasteImage(state.imageClipId, state.image, state.imageBackingFile, state.imageMimeTypes)
            }
        }

        if (main != null) {
            if (mainIsImage) {
                QuickClipPill(
                    icon = painterResource(R.drawable.clipboard),
                    contentDescription = stringResource(R.string.quick_clip_image),
                    text = null,
                    uri = main.uri,
                    backingFile = main.backingFile,
                    modifier = Modifier.weight(1.0f),
                ) {
                    pasteImage(main.clipId, main.uri, main.backingFile, main.mimeTypes)
                }
            } else {
                textPill(main, Modifier.weight(1.0f))
            }
        }

        content.extracts.forEach { textPill(it, Modifier.widthIn(max = 112.dp)) }

        if (content.olderCount > 0) {
            QuickClipPill(
                icon = null,
                contentDescription = stringResource(R.string.quick_clip_older, content.olderCount),
                text = "+${content.olderCount}",
                uri = null,
            ) {
                manager?.performHapticAndAudioFeedback(Constants.CODE_TAB, view)
                onShowOlder()
            }
        }
    }
}

internal data class QuickClipCandidate(
    val id: String,
    val timestamp: Long,
    val text: String?,
    val uri: Uri? = null,
    val mimeTypes: List<String> = emptyList(),
    val isSensitive: Boolean = false,
    val backingFile: String? = null,
)

object QuickClip {
    internal var timeOfDismissal = 0L
    internal val dismissedClipIds = linkedSetOf<String>()

    // Dismisses all currently visible quick clips (e.g. via the toolbar toggle or Ctrl+V).
    fun markQuickClipDismissed() {
        timeOfDismissal = System.currentTimeMillis()
        dismissedClipIds.clear()
    }

    // Dismisses only a single used clip so remaining sequential copies stay ready to paste.
    fun markClipDismissed(clipId: String) {
        if (clipId.isEmpty()) {
            markQuickClipDismissed()
            return
        }
        dismissedClipIds.add(clipId)
        while (dismissedClipIds.size > 32) {
            dismissedClipIds.remove(dismissedClipIds.first())
        }
    }

    private fun clipIdFor(timestamp: Long, text: String?, uri: Uri?, backingFile: String? = null): String =
        "$timestamp:${text ?: uri?.toString() ?: backingFile.orEmpty()}"

    private fun classifyKind(text: String, isSensitive: Boolean): QuickClipKind {
        if (isSensitive || text.length > 32_000) return QuickClipKind.FullString
        val trimmed = text.trim()
        for ((kind, regex) in regexes) {
            if (kind == QuickClipKind.FullString) break
            if (regex.matches(trimmed)) return kind
        }
        return QuickClipKind.FullString
    }

    private fun extractSingleClipItems(candidate: QuickClipCandidate): List<QuickClipItem> {
        val text = candidate.text
        if (text == null) {
            return if (candidate.uri != null || candidate.backingFile != null) {
                listOf(
                    QuickClipItem(
                        kind = QuickClipKind.FullString,
                        text = "",
                        occurrenceIndex = 0,
                        clipId = candidate.id,
                        isSensitive = candidate.isSensitive,
                        uri = candidate.uri,
                        mimeTypes = candidate.mimeTypes,
                        backingFile = candidate.backingFile,
                    )
                )
            } else {
                emptyList()
            }
        }

        if (text.length > 32_000) {
            return listOf(
                QuickClipItem(
                    kind = QuickClipKind.FullString,
                    text = text,
                    occurrenceIndex = 0,
                    clipId = candidate.id,
                    isSensitive = candidate.isSensitive,
                )
            )
        }

        val regexesToUse = if (candidate.isSensitive) sensitiveRegexes else regexes
        val texts = mutableListOf<QuickClipItem>()
        val currTexts = mutableSetOf<String>()
        regexesToUse.forEach { entry ->
            entry.value.findAll(text).forEach {
                if (!currTexts.contains(it.value)) {
                    texts.add(
                        QuickClipItem(
                            kind = entry.key,
                            text = it.value,
                            occurrenceIndex = it.range.first,
                            clipId = candidate.id,
                            isSensitive = candidate.isSensitive,
                        )
                    )
                    currTexts.add(it.value)
                }
            }
        }
        return texts.sortedBy { it.occurrenceIndex }
    }

    internal fun buildStateFromCandidates(
        candidates: List<QuickClipCandidate>,
        now: Long,
        dismissedBefore: Long = timeOfDismissal,
        dismissedIds: Set<String> = dismissedClipIds,
    ): QuickClipState? {
        val cutoff = maxOf(now - QUICK_CLIP_WINDOW_MS, dismissedBefore)

        // Deduplicate by content (preferring entries with a local backingFile thumbnail) before window & dismissal.
        val deduped = linkedMapOf<String, QuickClipCandidate>()
        for (c in candidates.sortedBy { it.timestamp }) {
            val contentKey = c.text?.takeIf { it.isNotEmpty() }
                ?: c.uri?.toString()
                ?: c.backingFile
                ?: continue
            if ((c.text?.length ?: 0) > 500_000) continue
            val existing = deduped[contentKey]
            deduped[contentKey] = if (existing != null && existing.backingFile != null && c.backingFile == null) {
                existing.copy(timestamp = maxOf(existing.timestamp, c.timestamp))
            } else {
                c
            }
        }

        val active = deduped.values
            .filter { it.timestamp >= cutoff && it.id !in dismissedIds }
            .sortedBy { it.timestamp }
            .takeLast(MAX_QUICK_CLIPS)

        if (active.isEmpty()) return null

        val validUntil = active.maxOf { it.timestamp } + QUICK_CLIP_WINDOW_MS

        if (active.size == 1) {
            val only = active.first()
            val items = extractSingleClipItems(only)
            val hasImage = only.uri != null || only.backingFile != null
            val imageOnly = only.text == null && hasImage
            if (items.isEmpty() && !imageOnly) return null
            return QuickClipState(
                texts = if (imageOnly) emptyList() else items,
                image = if (hasImage) only.uri else null,
                imageMimeTypes = if (hasImage) only.mimeTypes else emptyList(),
                validUntil = validUntil,
                isSensitive = only.isSensitive,
                createdAt = now,
                imageClipId = if (hasImage) only.id else "",
                imageBackingFile = if (hasImage) only.backingFile else null,
            )
        }

        // Multiple recent copies: one pill per clip in chronological order (oldest -> newest, left -> right).
        val items = active.mapIndexedNotNull { idx, c ->
            val txt = c.text
            when {
                !txt.isNullOrEmpty() -> QuickClipItem(
                    kind = classifyKind(txt, c.isSensitive),
                    text = txt,
                    occurrenceIndex = idx,
                    clipId = c.id,
                    isSensitive = c.isSensitive,
                )
                c.uri != null || c.backingFile != null -> QuickClipItem(
                    kind = QuickClipKind.FullString,
                    text = "",
                    occurrenceIndex = idx,
                    clipId = c.id,
                    isSensitive = c.isSensitive,
                    uri = c.uri,
                    mimeTypes = c.mimeTypes,
                    backingFile = c.backingFile,
                )
                else -> null
            }
        }
        if (items.isEmpty()) return null

        return QuickClipState(
            texts = items,
            image = null,
            imageMimeTypes = emptyList(),
            validUntil = validUntil,
            isSensitive = items.any { it.isSensitive },
            createdAt = now,
        )
    }

    private val ClipDescription.mimeTypes: List<String>
        get() = (0 until mimeTypeCount).map { getMimeType(it) }.toList()

    fun getCurrentState(
        context: Context,
        recentHistory: List<ClipboardEntry> = emptyList()
    ): QuickClipState? {
        if(Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        if(context.getSetting(ClipboardQuickClipsEnabled) == false) return null

        val now = System.currentTimeMillis()
        val candidates = mutableListOf<QuickClipCandidate>()

        for (entry in recentHistory) {
            val txt = entry.text
            if (!txt.isNullOrEmpty()) {
                candidates.add(
                    QuickClipCandidate(
                        id = clipIdFor(entry.timestamp, txt, null),
                        timestamp = entry.timestamp,
                        text = txt,
                        mimeTypes = entry.mimeTypes,
                    )
                )
            } else if (entry.backingFile != null && entry.mimeTypes.isNotEmpty()) {
                candidates.add(
                    QuickClipCandidate(
                        id = clipIdFor(entry.timestamp, null, entry.uri, entry.backingFile),
                        timestamp = entry.timestamp,
                        text = null,
                        uri = entry.uri,
                        mimeTypes = entry.mimeTypes,
                        backingFile = entry.backingFile,
                    )
                )
            }
        }

        val clipboardManager =
            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

        val clip = try {
            clipboardManager.primaryClip
        } catch(_: Exception) {
            null
        }
        val firstItem = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
        val description = clip?.description
        if (firstItem != null && description != null) {
            val timestamp = description.timestamp
            val isSensitive = description.extras?.getBoolean(
                ClipDescription.EXTRA_IS_SENSITIVE, false
            ) == true
            val text = firstItem.text?.toString()?.takeIf { it.isNotEmpty() }
            val uri = firstItem.uri
            if (text != null || uri != null) {
                candidates.add(
                    QuickClipCandidate(
                        id = clipIdFor(timestamp, text, uri),
                        timestamp = timestamp,
                        text = text,
                        uri = uri,
                        mimeTypes = description.mimeTypes,
                        isSensitive = isSensitive,
                    )
                )
            }
        }

        return buildStateFromCandidates(candidates, now)
    }
}

@Preview
@Composable
private fun PreviewQuickClips() {
    Row(Modifier.height(ActionBarHeight)) {
        QuickClipView(QuickClipState(
            texts = listOf(QuickClipItem(
                kind = QuickClipKind.FullString,
                text = "Some text goes here!",
                occurrenceIndex = 0
            )),
            image = null,
            imageMimeTypes = emptyList(),
            validUntil = 0L,
            isSensitive = false
        )) { }
    }
}
