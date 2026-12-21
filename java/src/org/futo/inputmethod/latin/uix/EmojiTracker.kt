package org.futo.inputmethod.latin.uix

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import org.futo.inputmethod.latin.uix.actions.skinTones
import org.futo.inputmethod.latin.uix.actions.stripVariationSelector16


val lastUsedEmoji = stringPreferencesKey("last_used_emoji")
val favoriteGlyphsKey = stringPreferencesKey("favorite_emoji_panel_items")
const val EmojiLimit = 32
const val FavoriteGlyphLimit = 120

private const val FAVORITE_FIELD_SEP = "\u001F"
private const val FAVORITE_RECORD_SEP = "\u001E"

enum class FavoriteGlyphType(val code: String) {
    Emoji("e"),
    AsciiEmoji("a"),
    Kaomoji("k"),
    Symbol("s");

    companion object {
        fun fromCode(code: String): FavoriteGlyphType? = entries.firstOrNull { it.code == code }
    }
}

data class FavoriteGlyph(
    val type: FavoriteGlyphType,
    val value: String,
)

enum class FavoriteToggleStatus {
    Added,
    Removed,
    Full,
}

data class FavoriteToggleResult(
    val items: List<FavoriteGlyph>,
    val status: FavoriteToggleStatus,
)

internal fun parseFavoriteGlyphs(raw: String): List<FavoriteGlyph> {
    if (raw.isEmpty()) return emptyList()
    return raw.split(FAVORITE_RECORD_SEP)
        .mapNotNull { record ->
            val sep = record.indexOf(FAVORITE_FIELD_SEP)
            if (sep <= 0 || sep >= record.length - 1) return@mapNotNull null
            val type = FavoriteGlyphType.fromCode(record.substring(0, sep)) ?: return@mapNotNull null
            val value = record.substring(sep + 1)
            if (value.isBlank()) return@mapNotNull null
            FavoriteGlyph(type, value)
        }
        .distinctBy { it.value }
        .take(FavoriteGlyphLimit)
}

internal fun serializeFavoriteGlyphs(items: List<FavoriteGlyph>): String =
    items.distinctBy { it.value }
        .take(FavoriteGlyphLimit)
        .joinToString(FAVORITE_RECORD_SEP) { "${it.type.code}$FAVORITE_FIELD_SEP${it.value}" }

internal fun toggleFavoriteGlyphInList(
    items: List<FavoriteGlyph>,
    item: FavoriteGlyph,
): FavoriteToggleResult {
    val exists = items.any { it.value == item.value }
    if (exists) {
        return FavoriteToggleResult(
            items = items.filterNot { it.value == item.value },
            status = FavoriteToggleStatus.Removed,
        )
    }
    val deduped = items.distinctBy { it.value }
    if (deduped.size >= FavoriteGlyphLimit) {
        return FavoriteToggleResult(
            items = deduped.take(FavoriteGlyphLimit),
            status = FavoriteToggleStatus.Full,
        )
    }
    return FavoriteToggleResult(
        items = deduped + item,
        status = FavoriteToggleStatus.Added,
    )
}

internal fun moveFavoriteGlyphInList(
    items: List<FavoriteGlyph>,
    fromIndex: Int,
    toIndex: Int,
): List<FavoriteGlyph> {
    if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
        return items
    }
    val mutable = items.toMutableList()
    val item = mutable.removeAt(fromIndex)
    mutable.add(toIndex, item)
    return mutable
}

object EmojiTracker {
    // Temporary for #2316 to fix recently used emojis
    private val patchEmoji = { em: String ->
        if (skinTones.filter { it.isNotEmpty() }.any { it in em })
            em.stripVariationSelector16()
        else em
    }

    suspend fun Context.useEmoji(emoji: String) {
        if(isDeviceLocked) return

        dataStore.edit { ds ->
            val combined = emoji + "<|>" + (ds[lastUsedEmoji] ?: "")
            ds[lastUsedEmoji] = combined.split("<|>").map(patchEmoji)
                .distinct().take(EmojiLimit).joinToString("<|>")
        }
    }

    suspend fun Context.getRecentEmojis(): List<String> {
        if(isDeviceLocked) return listOf()

        return getSetting(lastUsedEmoji, "")
            .split("<|>")
            .filter { it.isNotBlank() }
            .distinct()
    }

    suspend fun Context.resetRecentEmojis() {
        if(isDeviceLocked) return

        setSetting(lastUsedEmoji, "")
    }

    suspend fun Context.getFavoriteGlyphs(): List<FavoriteGlyph> {
        if (isDeviceLocked) return emptyList()
        return parseFavoriteGlyphs(getSetting(favoriteGlyphsKey, ""))
    }

    suspend fun Context.toggleFavoriteGlyph(item: FavoriteGlyph): FavoriteToggleResult? {
        if (isDeviceLocked) return null
        var result: FavoriteToggleResult? = null
        dataStore.edit { ds ->
            val current = parseFavoriteGlyphs(ds[favoriteGlyphsKey] ?: "")
            val toggled = toggleFavoriteGlyphInList(current, item)
            ds[favoriteGlyphsKey] = serializeFavoriteGlyphs(toggled.items)
            result = toggled
        }
        return result
    }

    suspend fun Context.setFavoriteGlyphs(items: List<FavoriteGlyph>): List<FavoriteGlyph> {
        if (isDeviceLocked) return items
        val normalized = items.distinctBy { it.value }.take(FavoriteGlyphLimit)
        dataStore.edit { ds ->
            ds[favoriteGlyphsKey] = serializeFavoriteGlyphs(normalized)
        }
        return normalized
    }
}