package org.futo.inputmethod.latin.uix.actions

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import androidx.annotation.UiThread
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.text
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.GridLayoutManager.SpanSizeLookup
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.futo.inputmethod.latin.R
import org.futo.inputmethod.latin.common.Constants
import org.futo.inputmethod.latin.uix.Action
import org.futo.inputmethod.latin.uix.ActionHeaderSearch
import org.futo.inputmethod.latin.uix.ActionWindow
import org.futo.inputmethod.latin.uix.AutoFitText
import org.futo.inputmethod.latin.uix.DataStoreHelper
import org.futo.inputmethod.latin.uix.DialogRequestItem
import org.futo.inputmethod.latin.uix.EmojiTracker.getFavoriteGlyphs
import org.futo.inputmethod.latin.uix.EmojiTracker.getRecentEmojis
import org.futo.inputmethod.latin.uix.EmojiTracker.resetRecentEmojis
import org.futo.inputmethod.latin.uix.EmojiTracker.setFavoriteGlyphs
import org.futo.inputmethod.latin.uix.EmojiTracker.toggleFavoriteGlyph
import org.futo.inputmethod.latin.uix.EmojiTracker.useEmoji
import org.futo.inputmethod.latin.uix.FavoriteGlyph
import org.futo.inputmethod.latin.uix.FavoriteGlyphLimit
import org.futo.inputmethod.latin.uix.FavoriteGlyphType
import org.futo.inputmethod.latin.uix.FavoriteToggleStatus
import org.futo.inputmethod.latin.uix.LocalKeyboardScheme
import org.futo.inputmethod.latin.uix.LocalManager
import org.futo.inputmethod.latin.uix.PersistentActionState
import org.futo.inputmethod.latin.uix.SettingsKey
import org.futo.inputmethod.latin.uix.isDeviceLocked
import org.futo.inputmethod.latin.uix.actions.emoji.EmojiItem
import org.futo.inputmethod.latin.uix.actions.emoji.EmojiPanelTab
import org.futo.inputmethod.latin.uix.actions.emoji.EmojiView
import org.futo.inputmethod.latin.uix.actions.emoji.KaomojiItems
import org.futo.inputmethod.latin.uix.actions.emoji.SymbolItems
import org.futo.inputmethod.latin.uix.actions.emoji.TextGlyphGrid
import org.futo.inputmethod.latin.uix.settings.useDataStore
import org.futo.inputmethod.latin.uix.settings.useDataStoreValue
import org.futo.inputmethod.latin.uix.theme.LocalCompatEmojiFamily
import org.futo.inputmethod.latin.uix.theme.LocalCompatEmojiTypeface
import org.futo.inputmethod.latin.uix.theme.Typography
import org.futo.inputmethod.latin.uix.theme.emojiNeedsCompat
import org.futo.inputmethod.latin.uix.theme.emojiShouldShow
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val CompatEmojiVersions = setOf("9.0", "10.0", "12.0", "12.1", "13.0", "13.1", "14.0", "15.0", "15.1", "16.0", "17.0")
val Context.compatEmojiTypeface: Typeface? get() = try {
    Typeface.createFromAsset(assets, "fonts/NotoColorEmoji_api24.ttf")
} catch(e: Exception) {
    null
}

private fun levenshteinDistance(lhs: CharSequence, rhs: CharSequence): Int {
    val lhsLen = lhs.length
    val rhsLen = rhs.length
    var cost = IntArray(lhsLen + 1) { it }
    for (i in 1 until rhsLen + 1) {
        val newCost = IntArray(lhsLen + 1)
        newCost[0] = i
        for (j in 1 until lhsLen + 1) {
            val match = if (lhs[j - 1].lowercaseChar() == rhs[i - 1].lowercaseChar()) 0 else 1
            val costReplace = cost[j - 1] + match
            val costInsert = cost[j] + 1
            val costDelete = newCost[j - 1] + 1
            newCost[j] = minOf(costInsert, costDelete, costReplace)
        }
        cost = newCost
    }
    return cost[lhsLen]
}

fun <T> List<T>.searchMultiple(searchTarget: String, maxDistance: Int = searchTarget.length * 2 / 3, limitLength: Boolean = false, keyFunction: (T) -> List<String>): List<T> {
    return this.mapNotNull { item ->
        val keys = keyFunction(item).let {
            if(limitLength) {
                it.map { it.substring(0 until searchTarget.length.coerceAtMost(it.length)) }
            } else {
                it
            }
        }
        val minDistanceKey = keys.minByOrNull { levenshteinDistance(searchTarget, it) }
        val minDistance = minDistanceKey?.let { levenshteinDistance(searchTarget, it) }
        if (minDistance != null && minDistance <= maxDistance) Pair(item, minDistance) else null
    }.sortedBy { it.second }.map { it.first }
}

fun <T> List<T>.searchMultiple2(searchTarget: String, keyFunction: (T) -> List<String>): List<T> {
    val query = searchTarget.lowercase()
    return this.mapNotNull { item ->
        val keys = keyFunction(item).map { it.lowercase() }
        val matches = keys.any { it == query }
        val starts = keys.any { it.startsWith(query) }
        val contains = keys.any { it.contains(query) }

        val score = when {
            matches -> 0
            starts -> 1
            contains -> 2
            else -> return@mapNotNull null
        }

        item to score
    }.sortedBy { it.second }.map { it.first }
}


data class PopupInfo(val emoji: EmojiItem, val x: Int, val y: Int)

sealed class EmojiViewItem
class CategoryItem(val title: String) : EmojiViewItem() {
    override fun equals(other: Any?): Boolean {
        return (other is CategoryItem) && (title == other.title)
    }

    override fun hashCode(): Int {
        return title.hashCode()
    }
}
class EmojiItemItem(val emoji: EmojiItem) : EmojiViewItem() {
    override fun equals(other: Any?): Boolean {
        return (other is EmojiItemItem) && (emoji == other.emoji)
    }

    override fun hashCode(): Int {
        return emoji.hashCode()
    }

    fun isWide() = emoji.category == "ASCII"
}

const val FavoritesCategoryTitle = "Favorites"

class FavoriteItemItem(val favorite: FavoriteGlyph, val emojiItem: EmojiItem) : EmojiViewItem() {
    override fun equals(other: Any?): Boolean {
        return (other is FavoriteItemItem) && (favorite == other.favorite) && (emojiItem == other.emojiItem)
    }

    override fun hashCode(): Int {
        return 31 * favorite.hashCode() + emojiItem.hashCode()
    }

    fun isWide() = favorite.type == FavoriteGlyphType.Kaomoji ||
        favorite.type == FavoriteGlyphType.AsciiEmoji
}

/** Harf: how much of the text colour fills a button behind a kaomoji. */
const val BUTTON_FILL = 0.12f

const val VIEW_EMOJI = 0
const val VIEW_CATEGORY = 1
const val VIEW_FAVORITE = 2

// Note: Using traditional View here, because Android Compose leaves a lot of performance to be desired
class EmojiGridAdapter(
    private val onClick: (EmojiItem) -> Unit,
    private val onSelectSkinTone: (PopupInfo) -> Unit,
    private val onToggleFavorite: (EmojiItem) -> Unit,
    private val onFavoriteClick: (FavoriteGlyph) -> Unit,
    private val onFavoriteRemove: (FavoriteGlyph) -> Unit,
    private val onToggleReorder: () -> Unit,
    private val onStartDrag: (RecyclerView.ViewHolder) -> Unit,
    private val emojiCellWidth: Int,
    private val contentColor: Color,
    private val rippleColor: Color,
    private val accentColor: Color,
    private val onAccentColor: Color,
    private val reorderTileColor: Color,
    private val emojiTypeface: Typeface?,
    var wideCellWidth: Float
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    val currentItems = mutableListOf<EmojiViewItem>()
    var isReordering: Boolean = false
        private set
    var favoriteCount: Int = 0
        private set

    fun submitItems(newItems: List<EmojiViewItem>, newFavoriteCount: Int) {
        val oldList = currentItems.toList()
        val favCountChanged = favoriteCount != newFavoriteCount
        favoriteCount = newFavoriteCount

        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize(): Int = oldList.size
            override fun getNewListSize(): Int = newItems.size
            override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean =
                oldList[oldItemPosition] == newItems[newItemPosition]
            override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean =
                oldList[oldItemPosition] == newItems[newItemPosition]
        })
        currentItems.clear()
        currentItems.addAll(newItems)
        diff.dispatchUpdatesTo(this)

        if (favCountChanged) {
            val headerIdx = currentItems.indexOfFirst { it is CategoryItem && it.title == FavoritesCategoryTitle }
            if (headerIdx != -1) {
                notifyItemChanged(headerIdx)
            }
        }
    }

    fun setReordering(reordering: Boolean) {
        if (isReordering == reordering) return
        isReordering = reordering
        val headerIdx = currentItems.indexOfFirst { it is CategoryItem && it.title == FavoritesCategoryTitle }
        if (headerIdx != -1) {
            notifyItemChanged(headerIdx)
        }
        val firstFav = currentItems.indexOfFirst { it is FavoriteItemItem }
        val lastFav = currentItems.indexOfLast { it is FavoriteItemItem }
        if (firstFav != -1 && lastFav >= firstFav) {
            notifyItemRangeChanged(firstFav, lastFav - firstFav + 1)
        }
    }

    fun moveFavoriteItem(fromPos: Int, toPos: Int): Boolean {
        if (fromPos !in currentItems.indices || toPos !in currentItems.indices || fromPos == toPos) {
            return false
        }
        if (currentItems[fromPos] !is FavoriteItemItem || currentItems[toPos] !is FavoriteItemItem) {
            return false
        }
        val moved = currentItems.removeAt(fromPos)
        currentItems.add(toPos, moved)
        notifyItemMoved(fromPos, toPos)
        return true
    }

    fun extractCurrentFavorites(): List<FavoriteGlyph> =
        currentItems.filterIsInstance<FavoriteItemItem>().map { it.favorite }

    class EmojiViewHolder(
        context: Context,
        private val rippleColor: Int,
        emojiTypeface: Typeface?,
        width: Int,
        height: Int
    ) : RecyclerView.ViewHolder(EmojiView(context, rippleColor, emojiTypeface)) {
        private val emojiView: EmojiView = (itemView as EmojiView).apply {
            layoutParams = ViewGroup.LayoutParams(width, height)
            isClickable = true
        }

        fun bindEmoji(
            emoji: EmojiItem,
            onClick: (EmojiItem) -> Unit,
            onSelectSkinTone: (PopupInfo) -> Unit,
            onToggleFavorite: (EmojiItem) -> Unit,
            color: Int,
            width: Int,
            sizeMultiplier: Float,
            fill: Int?
        ) {
            emojiView.layoutParams.width = width
            emojiView.setTouchBackground(rippleColor, fill)

            emojiView.setTextColor(color)
            emojiView.setTextSizeMultiplier(sizeMultiplier)
            emojiView.emoji = emoji
            emojiView.setOnClickListener {
                it.sendAccessibilityEvent(AccessibilityEvent.TYPE_ANNOUNCEMENT)
                onClick(emoji)
            }

            emojiView.isLongClickable = true
            emojiView.setOnLongClickListener {
                if (emoji.skinTones) {
                    onSelectSkinTone(PopupInfo(emoji, it.x.roundToInt() + it.width / 2, it.y.roundToInt() + it.height / 2))
                } else {
                    onToggleFavorite(emoji)
                }
                true
            }
        }
    }

    class FavoriteViewHolder(
        context: Context,
        private val rippleColor: Int,
        private val reorderTileColor: Int,
        emojiTypeface: Typeface?,
        width: Int,
        height: Int
    ) : RecyclerView.ViewHolder(EmojiView(context, rippleColor, emojiTypeface)) {
        private val emojiView: EmojiView = (itemView as EmojiView).apply {
            layoutParams = ViewGroup.LayoutParams(width, height)
            willDrawVariantIndicator = false
        }

        @SuppressLint("ClickableViewAccessibility")
        fun bindFavorite(
            item: FavoriteItemItem,
            reordering: Boolean,
            onFavoriteClick: (FavoriteGlyph) -> Unit,
            onFavoriteRemove: (FavoriteGlyph) -> Unit,
            onStartDrag: (RecyclerView.ViewHolder) -> Unit,
            color: Int,
            width: Int,
            sizeMultiplier: Float,
            fill: Int?
        ) {
            emojiView.layoutParams.width = width
            emojiView.setTextColor(color)
            emojiView.setTextSizeMultiplier(sizeMultiplier)
            emojiView.willDrawVariantIndicator = false
            emojiView.emoji = item.emojiItem

            if (reordering) {
                val radius = 8f * emojiView.resources.displayMetrics.density
                emojiView.background = GradientDrawable().apply {
                    cornerRadius = radius
                    setColor(reorderTileColor)
                }
                emojiView.setOnClickListener(null)
                emojiView.setOnLongClickListener(null)
                emojiView.isClickable = false
                emojiView.isLongClickable = false
                emojiView.setOnTouchListener { _, event ->
                    if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                        onStartDrag(this)
                        true
                    } else {
                        false
                    }
                }
            } else {
                emojiView.setTouchBackground(rippleColor, fill)
                emojiView.setOnTouchListener(null)
                emojiView.isClickable = true
                emojiView.setOnClickListener {
                    it.sendAccessibilityEvent(AccessibilityEvent.TYPE_ANNOUNCEMENT)
                    onFavoriteClick(item.favorite)
                }
                emojiView.isLongClickable = true
                emojiView.setOnLongClickListener {
                    onFavoriteRemove(item.favorite)
                    true
                }
            }
        }
    }

    internal inner class CategoryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        fun bind(item: CategoryItem) {
            itemView.layoutParams.width = ViewGroup.LayoutParams.MATCH_PARENT
            itemView.layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT

            val localizedName = localizedCategoryNameMap[item.title]?.let { itemView.context.getString(it) } ?: item.title
            val titleView = itemView.findViewById<TextView>(R.id.text_section)
            titleView.text = localizedName
            titleView.setTextColor(contentColor.toArgb())

            val actionBtn = itemView.findViewById<TextView>(R.id.action_button)
            if (item.title == FavoritesCategoryTitle && (favoriteCount > 1 || isReordering)) {
                val radius = 14f * itemView.resources.displayMetrics.density
                actionBtn.visibility = View.VISIBLE
                actionBtn.text = if (isReordering) "Done" else "Reorder"
                actionBtn.setTextColor(if (isReordering) onAccentColor.toArgb() else contentColor.toArgb())
                actionBtn.background = GradientDrawable().apply {
                    cornerRadius = radius
                    setColor(if (isReordering) accentColor.toArgb() else reorderTileColor.toArgb())
                }
                actionBtn.setOnClickListener { onToggleReorder() }
            } else {
                actionBtn.visibility = View.GONE
                actionBtn.setOnClickListener(null)
            }
        }
    }

    @UiThread
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return when (viewType) {
            VIEW_EMOJI -> EmojiViewHolder(parent.context, width = emojiCellWidth, height = emojiCellWidth, rippleColor = rippleColor.toArgb(), emojiTypeface = emojiTypeface)
            VIEW_FAVORITE -> FavoriteViewHolder(
                parent.context,
                rippleColor = rippleColor.toArgb(),
                reorderTileColor = reorderTileColor.toArgb(),
                emojiTypeface = emojiTypeface,
                width = emojiCellWidth,
                height = emojiCellWidth
            )
            VIEW_CATEGORY -> CategoryViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.emoji_category, parent, false))
            else -> throw RuntimeException("Unknown viewType $viewType")
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = currentItems[position]
        if (item is EmojiItemItem && holder is EmojiViewHolder) {
            holder.bindEmoji(
                item.emoji, onClick, onSelectSkinTone, onToggleFavorite, contentColor.toArgb(),
                if (item.isWide()) (emojiCellWidth * wideCellWidth).roundToInt() else emojiCellWidth,
                if (item.isWide()) 0.8f else 1.0f,
                if (item.isWide()) contentColor.copy(alpha = BUTTON_FILL).toArgb() else null
            )
        } else if (item is FavoriteItemItem && holder is FavoriteViewHolder) {
            val isWide = item.isWide()
            holder.bindFavorite(
                item = item,
                reordering = isReordering,
                onFavoriteClick = onFavoriteClick,
                onFavoriteRemove = onFavoriteRemove,
                onStartDrag = onStartDrag,
                color = contentColor.toArgb(),
                width = if (isWide) (emojiCellWidth * wideCellWidth).roundToInt() else emojiCellWidth,
                sizeMultiplier = when {
                    isWide -> 0.52f
                    item.favorite.type == FavoriteGlyphType.Symbol -> 0.72f
                    else -> 1.0f
                },
                fill = if (isWide) contentColor.copy(alpha = BUTTON_FILL).toArgb() else null
            )
        } else if (item is CategoryItem && holder is CategoryViewHolder) {
            holder.bind(item)
        }
    }

    override fun getItemCount(): Int = currentItems.size

    override fun getItemViewType(position: Int): Int {
        return when (currentItems[position]) {
            is CategoryItem -> VIEW_CATEGORY
            is EmojiItemItem -> VIEW_EMOJI
            is FavoriteItemItem -> VIEW_FAVORITE
        }
    }
}


val LastUsedSkinTone = SettingsKey(stringPreferencesKey("last_used_skin_tone"), "")

val skinTones = listOf(
    "",
    "\ud83c\udffb",
    "\ud83c\udffc",
    "\ud83c\udffd",
    "\ud83c\udffe",
    "\ud83c\udfff",
)

data class TonedEmoji(
    val emoji: String,
    val skinTone: String?
)

// #2316 - writing hand emoji is U+270D U+FE0F, to apply a dark skin tone
// correctly it needs to be stripped to produce U+270D U+1F3FF, some apps
// won't render U+270D U+FE0F U+1F3FF correctly
fun String.stripVariationSelector16() =
    replace("\uFE0F", "")

fun generateSkinToneVariantOf(emoji: String, modifier: String, emojiMap: Map<String, EmojiItem>): String {
    if(modifier.isEmpty()) return emoji

    val humanEmojis = emoji.split("\u200D")
    val variant = humanEmojis.joinToString("\u200D") { part ->
        // Harf: not every person or hand has tones, and one that hasn't shows a colour square
        val item = emojiMap[part]
        if (item?.category == "People & Body" && item.skinTones) {
            part.stripVariationSelector16() + modifier
        } else {
            part
        }
    }

    return variant
}

fun generateSkinToneVariants(emoji: String, emojiMap: Map<String, EmojiItem>): List<TonedEmoji> {
    val variants = skinTones.map {
        TonedEmoji(generateSkinToneVariantOf(emoji, it, emojiMap), it)
    }

    return variants
}


@Composable
fun Emojis(
    emojis: List<EmojiViewItem>,
    onClick: (EmojiItem) -> Unit,
    onToggleFavorite: (EmojiItem) -> Unit = {},
    isFavorite: (String) -> Boolean = { false },
    onFavoriteClick: (FavoriteGlyph) -> Unit = {},
    onFavoriteRemove: (FavoriteGlyph) -> Unit = {},
    onFavoritesReordered: (List<FavoriteGlyph>) -> Unit = {},
    isReorderingFavorites: Boolean = false,
    onToggleReorderFavorites: () -> Unit = {},
    favoritesCount: Int = 0,
    modifier: Modifier = Modifier,
    emojiMap: Map<String, EmojiItem>,
    currentCategory: MutableState<CategoryItem>,
    jumpCategory: MutableState<CategoryItem?>
) {
    val emojiWidth = with(LocalDensity.current) {
        remember {
            42.dp.toPx().roundToInt()
        }
    }

    val lastUsedSkinTone = useDataStore(LastUsedSkinTone)

    var activePopup: PopupInfo? by rememberSaveable { mutableStateOf(null) }
    var popupIsActive by rememberSaveable { mutableStateOf(false) }

    val color = LocalKeyboardScheme.current.onKeyboardContainer
    val accentColor = MaterialTheme.colorScheme.primary
    val onAccentColor = MaterialTheme.colorScheme.onPrimary
    val reorderTileColor = LocalKeyboardScheme.current.keyboardSurface

    var wideEmojiWidth by remember { mutableIntStateOf(100) }
    val emojiTypeface = LocalCompatEmojiTypeface.current
    val rippleColor = LocalKeyboardScheme.current.keyboardContainerPressed
    val touchHelperHolder = remember { arrayOfNulls<ItemTouchHelper>(1) }
    val emojiAdapter = remember {
        EmojiGridAdapter(
            onClick = onClick,
            onSelectSkinTone = {
                activePopup = it
                popupIsActive = true
            },
            onToggleFavorite = onToggleFavorite,
            onFavoriteClick = onFavoriteClick,
            onFavoriteRemove = onFavoriteRemove,
            onToggleReorder = onToggleReorderFavorites,
            onStartDrag = { vh -> touchHelperHolder[0]?.startDrag(vh) },
            emojiCellWidth = emojiWidth,
            contentColor = color,
            wideCellWidth = wideEmojiWidth / 100.0f,
            emojiTypeface = emojiTypeface,
            rippleColor = rippleColor,
            accentColor = accentColor,
            onAccentColor = onAccentColor,
            reorderTileColor = reorderTileColor,
        )
    }

    val itemTouchHelper = remember(emojiAdapter) {
        var didMoveInDrag = false
        ItemTouchHelper(object : ItemTouchHelper.Callback() {
            override fun getMovementFlags(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder
            ): Int {
                return if (emojiAdapter.isReordering && viewHolder.itemViewType == VIEW_FAVORITE) {
                    makeMovementFlags(
                        ItemTouchHelper.UP or ItemTouchHelper.DOWN or ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT,
                        0
                    )
                } else {
                    0
                }
            }

            override fun canDropOver(
                recyclerView: RecyclerView,
                current: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                return target.itemViewType == VIEW_FAVORITE
            }

            override fun isLongPressDragEnabled(): Boolean = false

            override fun isItemViewSwipeEnabled(): Boolean = false

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                if (viewHolder.itemViewType != VIEW_FAVORITE || target.itemViewType != VIEW_FAVORITE) {
                    return false
                }
                val moved = emojiAdapter.moveFavoriteItem(
                    viewHolder.adapterPosition,
                    target.adapterPosition
                )
                if (moved) didMoveInDrag = true
                return moved
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}

            override fun onSelectedChanged(viewHolder: RecyclerView.ViewHolder?, actionState: Int) {
                super.onSelectedChanged(viewHolder, actionState)
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG) {
                    didMoveInDrag = false
                    viewHolder?.itemView?.animate()?.scaleX(1.12f)?.scaleY(1.12f)?.alpha(0.9f)?.setDuration(100)?.start()
                }
            }

            override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(recyclerView, viewHolder)
                viewHolder.itemView.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(100).start()
                if (didMoveInDrag) {
                    didMoveInDrag = false
                    onFavoritesReordered(emojiAdapter.extractCurrentFavorites())
                }
            }
        }).also { touchHelperHolder[0] = it }
    }

    LaunchedEffect(emojis, favoritesCount) {
        emojiAdapter.submitItems(emojis, favoritesCount)
    }

    LaunchedEffect(isReorderingFavorites) {
        emojiAdapter.setReordering(isReorderingFavorites)
    }

    var viewWidth by remember { mutableIntStateOf(0) }
    var viewHeight by remember { mutableIntStateOf(0) }
    var popupSize by remember { mutableStateOf(IntSize(0, 0)) }

    val blockerAlpha: Float by animateFloatAsState(
        targetValue = if (popupIsActive) 1.0f else 0.0f
    )


    Box(modifier = modifier) {
        AndroidView(
            factory = { context ->
                RecyclerView(context).apply {
                    layoutManager = GridLayoutManager(context, 800).apply {
                        spanSizeLookup = object : SpanSizeLookup() {
                            override fun getSpanSize(position: Int): Int {
                                if (position !in emojiAdapter.currentItems.indices) return spanCount
                                return when (val item = emojiAdapter.currentItems[position]) {
                                    is EmojiItemItem -> if (item.isWide()) wideEmojiWidth else 100
                                    is FavoriteItemItem -> if (item.isWide()) wideEmojiWidth else 100
                                    is CategoryItem -> spanCount
                                }
                            }
                        }
                    }

                    adapter = emojiAdapter
                    itemTouchHelper.attachToRecyclerView(this)

                    addOnScrollListener(object : RecyclerView.OnScrollListener() {
                        override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                            super.onScrolled(recyclerView, dx, dy)
                            val list = emojiAdapter.currentItems
                            if (list.isEmpty()) return
                            val layoutManager = recyclerView.layoutManager as GridLayoutManager
                            val firstVisiblePosition = layoutManager.findFirstVisibleItemPosition()
                            if (firstVisiblePosition < 0) return
                            val lastVisiblePosition = layoutManager.findLastCompletelyVisibleItemPosition()

                            val finalCategoryIndex = list.indexOfLast { it is CategoryItem }
                            if (finalCategoryIndex == -1) return

                            if (finalCategoryIndex < lastVisiblePosition) {
                                currentCategory.value = list[finalCategoryIndex] as CategoryItem
                            } else {
                                val upper = (firstVisiblePosition + 1).coerceAtMost(list.size)
                                val itm = list.subList(0, upper)
                                    .lastOrNull { it is CategoryItem }

                                if (itm != null) {
                                    currentCategory.value = itm as CategoryItem
                                }
                            }
                        }
                    })
                }
            },
            update = {
                if (viewWidth > 0) {
                    val spanCount = (viewWidth / emojiWidth)
                    val wideSpanCount = (spanCount / 2 + 1).coerceAtLeast(2)
                    val newWideCellWidth = ((spanCount.toFloat() / wideSpanCount.toFloat()) * 100.0f).toInt()
                    (it.layoutManager as GridLayoutManager).spanCount = (viewWidth / emojiWidth) * 100
                    if(wideEmojiWidth != newWideCellWidth) {
                        wideEmojiWidth = newWideCellWidth
                        emojiAdapter.wideCellWidth = newWideCellWidth / 100.0f
                        emojiAdapter.notifyDataSetChanged()
                    }
                }

                jumpCategory.value?.let { item ->
                    val idx = emojiAdapter.currentItems.indexOf(item)
                    if (idx != -1) {
                        it.post {
                            (it.layoutManager as GridLayoutManager).scrollToPositionWithOffset(
                                idx,
                                0
                            )
                        }
                    }
                    jumpCategory.value = null
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .onSizeChanged {
                    viewWidth = it.width
                    viewHeight = it.height
                }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.type == PointerEventType.Press && popupIsActive) {
                                popupIsActive = false
                                event.changes
                                    .firstOrNull()
                                    ?.consume()
                            } else if (event.type == PointerEventType.Move && popupIsActive) {
                                event.changes
                                    .firstOrNull()
                                    ?.consume()
                            }
                        }
                    }
                }
                .padding(8.dp, 0.dp)
        )

        Box(Modifier.matchParentSize().background(
            MaterialTheme.colorScheme.background.copy(alpha = blockerAlpha * 0.5f)
        ))

        val posX = (activePopup?.x ?: 0) - popupSize.width / 2
        val posY = (activePopup?.y ?: 0) - popupSize.height

        // Calculate the maximum possible x and y values
        val maxX = viewWidth - popupSize.width
        val maxY = viewHeight - popupSize.height

        // Calculate the x and y values, clamping them to the maximum values if necessary
        val x = min(maxX, max(0, posX))
        val y = min(maxY, max(0, posY))

        AnimatedVisibility(visible = popupIsActive, modifier = Modifier
            .onSizeChanged {
                popupSize = it
            }
            .absoluteOffset {
                IntOffset(x, y)
            },
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            activePopup?.let { popupInfo ->
                val compatFamily = LocalCompatEmojiFamily.current
                val familyToUse = remember(compatFamily, popupInfo.emoji.emoji) {
                    if(emojiNeedsCompat(popupInfo.emoji.emoji, emojiTypeface)) {
                        compatFamily
                    } else {
                        null
                    }
                }
                Box {
                    Surface(
                        color = LocalKeyboardScheme.current.keyboardPress,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            generateSkinToneVariants(popupInfo.emoji.untoned, emojiMap).map { toned ->
                                val emoji = toned.emoji
                                val tone = toned.skinTone

                                if(emoji != popupInfo.emoji.emoji) {
                                    Box(
                                        Modifier
                                            .width(40.dp)
                                            .height(40.dp)
                                            .clickable {
                                                onClick(
                                                    EmojiItem(
                                                        emoji = emoji,
                                                        description = popupInfo.emoji.description,
                                                        category = popupInfo.emoji.category,
                                                        skinTones = false
                                                    )
                                                )
                                                popupIsActive = false

                                                if(tone != null) {
                                                    lastUsedSkinTone.setValue(tone)
                                                }
                                            }
                                    ) {
                                        Text(
                                            emoji, modifier = Modifier.align(Alignment.Center),
                                            fontFamily = familyToUse,
                                            fontSize = with(LocalDensity.current) {
                                                32.dp.toSp()
                                            })
                                    }
                                }
                            }
                            val starred = isFavorite(popupInfo.emoji.emoji)
                            Box(
                                Modifier
                                    .width(40.dp)
                                    .height(40.dp)
                                    .clickable {
                                        onToggleFavorite(popupInfo.emoji)
                                        popupIsActive = false
                                    }
                            ) {
                                Text(
                                    text = if (starred) "★" else "☆",
                                    color = if (starred) MaterialTheme.colorScheme.primary
                                    else LocalKeyboardScheme.current.onKeyboardContainer,
                                    fontSize = 22.sp,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmojiNavigation(
    showKeys: Boolean,
    onExit: () -> Unit,
    onBackspace: (Boolean) -> Unit,
    categories: List<CategoryItem>,
    activeCategoryItem: CategoryItem,
    goToCategory: (CategoryItem) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        Row(modifier = Modifier.padding(2.dp, 0.dp)) {
            if(showKeys) {
                LettersKey(onExit)
            }

            EmojiCategoriesContainer(Modifier.weight(1.0f), categories, goToCategory, activeCategoryItem)

            if(showKeys) {
                BackspaceKey(onBackspace)
            }
        }
    }
}

val iconMap = mapOf(
    FavoritesCategoryTitle to R.drawable.ic_emoji_favorites,
    "Recent" to R.drawable.ic_emoji_recents_activated_lxx_dark,
    "Smileys & Emotion" to R.drawable.smileys_and_emotion,
    "People & Body" to R.drawable.people_and_body,
    "Animals & Nature" to R.drawable.animals_and_nature,
    "Food & Drink" to R.drawable.food_and_drink,
    "Travel & Places" to R.drawable.travel_and_places,
    "Activities" to R.drawable.activities,
    "Objects" to R.drawable.objects,
    "Symbols" to R.drawable.symbols,
    "Flags" to R.drawable.flags,
    "ASCII" to R.drawable.ic_emoji_emoticons_activated_lxx_dark,
)

val localizedCategoryNameMap = mapOf(
    FavoritesCategoryTitle to R.string.action_emoji_category_favorites,
    "Recent" to R.string.action_emoji_category_most_recently_used,
    "Smileys & Emotion" to R.string.action_emoji_category_smileys_emotion,
    "People & Body" to R.string.action_emoji_category_people_body,
    "Animals & Nature" to R.string.action_emoji_category_animals_nature,
    "Food & Drink" to R.string.action_emoji_category_food_drink,
    "Travel & Places" to R.string.action_emoji_category_travel_places,
    "Activities" to R.string.action_emoji_category_activities,
    "Objects" to R.string.action_emoji_category_objects,
    "Symbols" to R.string.action_emoji_category_symbols,
    "Flags" to R.string.action_emoji_category_flags,
    "ASCII" to R.string.action_emoji_category_ascii,
    "No results found" to R.string.action_emoji_search_no_results_found
)

@Composable
private fun EmojiCategoriesContainer(
    modifier: Modifier,
    categories: List<CategoryItem>,
    goToCategory: (CategoryItem) -> Unit,
    activeCategoryItem: CategoryItem
) {
    val listState = rememberLazyListState()
    LaunchedEffect(activeCategoryItem) {
        val idx = categories.indexOf(activeCategoryItem)
        if(idx != -1) {
            val visibleSize = listState.layoutInfo.viewportEndOffset
            val itemWidth = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: return@LaunchedEffect
            listState.animateScrollToItem(idx, itemWidth / 2 - visibleSize / 2)
        }
    }

    val resources = LocalResources.current

    LazyRow(state = listState, modifier = modifier.padding(8.dp, 0.dp)) {
        items(categories) {
            val localizedTitle = localizedCategoryNameMap[it.title]?.let { resources.getString(it) } ?: it.title
            IconButton(
                onClick = { goToCategory(it) }, modifier = if (it == activeCategoryItem) {
                    Modifier.background(
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(100)
                    )
                } else {
                    Modifier
                }.clearAndSetSemantics {
                    contentDescription = resources.getString(R.string.action_emoji_jump_to_category, localizedTitle)
                    toggleableState = ToggleableState(it == activeCategoryItem)
                }
            ) {
                val color = MaterialTheme.colorScheme.onBackground.copy(
                    alpha = if (it == activeCategoryItem) {
                        1.0f
                    } else {
                        0.6f
                    }
                )

                val icon = iconMap[it.title]
                if(icon != null) {
                    Icon(
                        painterResource(id = icon),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    AutoFitText(
                        localizedTitle,
                        style = Typography.SmallMl.copy(color = color)
                    )
                }
            }
        }
    }
}

@Composable
private fun BackspaceKey(onBackspace: (Boolean) -> Unit) {
    val resources = LocalResources.current
    Box(modifier = Modifier
        .minimumInteractiveComponentSize()
        .repeatablyClickableAction(onTrigger = onBackspace)
        .size(48.dp)
        .clearAndSetSemantics {
            this.role = Role.Button
            this.text = AnnotatedString(resources.getString(R.string.spoken_description_delete))
        },
        contentAlignment = Alignment.Center
    ) {
        val icon = painterResource(id = R.drawable.delete)
        val iconColor = MaterialTheme.colorScheme.onBackground

        Canvas(modifier = Modifier.fillMaxSize()) {
            translate(
                left = this.size.width / 2.0f - icon.intrinsicSize.width / 2.0f,
                top = this.size.height / 2.0f - icon.intrinsicSize.height / 2.0f
            ) {
                with(icon) {
                    draw(
                        icon.intrinsicSize,
                        colorFilter = ColorFilter.tint(
                            iconColor
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun LettersKey(onExit: () -> Unit) {
    IconButton(onClick = { onExit() }, modifier = Modifier
        .clearAndSetSemantics {
            this.role = Role.Button
            this.text = AnnotatedString("Letters")
        }
        .size(48.dp)) {
        Text("ABC", fontSize = 14.sp, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
fun EmojiGrid(
    onClick: (EmojiItem) -> Unit,
    onExit: () -> Unit,
    onBackspace: (Boolean) -> Unit,
    onSpace: () -> Unit,
    emojis: List<EmojiItem>,
    keyboardShown: Boolean,
    emojiMap: Map<String, EmojiItem>,
    isSearching: Boolean,
    searchFilter: String,
    onToggleFavorite: (EmojiItem) -> Unit = {},
    isFavorite: (String) -> Boolean = { false },
    favorites: List<FavoriteGlyph> = emptyList(),
    onFavoriteClick: (FavoriteGlyph) -> Unit = {},
    onFavoriteRemove: (FavoriteGlyph) -> Unit = {},
    onFavoritesReordered: (List<FavoriteGlyph>) -> Unit = {},
    isReorderingFavorites: Boolean = false,
    onToggleReorderFavorites: () -> Unit = {},
) {
    val context = LocalContext.current

    val emojiCategoryMap = remember {
        emojis.associate { it.emoji to it.category }
    }

    val recentEmojis = remember {
        runBlocking { context.getRecentEmojis() }.map {
            EmojiItem(it, description = "", category = emojiCategoryMap[it] ?: "", skinTones = false)
        }
    }

    val skinTone = useDataStoreValue(LastUsedSkinTone)
    val emojiTypeface = LocalCompatEmojiTypeface.current
    val categorizedEmojis = remember(skinTone) {
        var prevCategory = ""

        buildList {
            for(emoji in emojis) {
                if (emoji.category != prevCategory) {
                    prevCategory = emoji.category
                    add(CategoryItem(emoji.category))
                }

                add(EmojiItemItem(transformEmojiForLastUsedSkinTone(skinTone, emoji, emojiMap, emojiTypeface)))
            }
        }
    }

    val currentCategory = remember {
        mutableStateOf(
            if (favorites.isNotEmpty()) CategoryItem(FavoritesCategoryTitle)
            else CategoryItem("Recent")
        )
    }
    val jumpCategory: MutableState<CategoryItem?> = remember { mutableStateOf(null) }


    var emojiList = buildList<EmojiViewItem> {
        if (!isSearching && favorites.isNotEmpty()) {
            add(CategoryItem(FavoritesCategoryTitle))
            favorites.forEach { fav ->
                val baseEmoji = emojiMap[fav.value]
                val item = baseEmoji ?: EmojiItem(
                    emoji = fav.value,
                    description = "",
                    category = when (fav.type) {
                        FavoriteGlyphType.AsciiEmoji -> "ASCII"
                        else -> FavoritesCategoryTitle
                    },
                    skinTones = false,
                )
                add(FavoriteItemItem(fav, item.copy(skinTones = false)))
            }
        }
        if(recentEmojis.isNotEmpty()) {
            add(CategoryItem("Recent"))
            addAll(recentEmojis.map { EmojiItemItem(it) })
        }
        addAll(categorizedEmojis)
    }

    if(isSearching) {
        val context = LocalContext.current
        val locales = LocalManager.current.let { remember { it.getActiveLocales() } }
        LaunchedEffect(locales) {
            locales.forEach { PersistentEmojiState.loadTranslationsForLanguage(context, it) }
        }

        val translations = PersistentEmojiState.getTranslationForLocales(locales)

        emojiList =
            emojiList.filterIsInstance<EmojiItemItem>().searchMultiple2(searchFilter) { item ->
                translations?.let {
                    it.emojiToNames[item.emoji.emoji]?.names
                        ?: it.emojiToNames[item.emoji.emoji.replace("\uFE0F", "")]?.names
                        ?: it.emojiToNames[item.emoji.emoji + "\uFE0F"]?.names
                } ?: listOf(item.emoji.description)
            }.take(30).distinctBy { it.emoji.emoji }

        if(emojiList.isEmpty()) {
            // Note: this gets matched and auto translated by localizedCategoryNameMap, don't
            // update this string without also updating it there
            emojiList = emojiList + listOf(CategoryItem("No results found"))
        }
    }

    val navCategories = buildList {
        if (favorites.isNotEmpty()) add(CategoryItem(FavoritesCategoryTitle))
        add(CategoryItem("Recent"))
        addAll(categorizedEmojis.filterIsInstance<CategoryItem>())
    }

    Column {
        Emojis(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .fillMaxWidth()
                .weight(1.0f)
                .background(
                    LocalKeyboardScheme.current.keyboardContainer,
                    RoundedCornerShape(9.dp)
                ),
            emojis = emojiList,
            onClick = onClick,
            onToggleFavorite = onToggleFavorite,
            isFavorite = isFavorite,
            onFavoriteClick = onFavoriteClick,
            onFavoriteRemove = onFavoriteRemove,
            onFavoritesReordered = onFavoritesReordered,
            isReorderingFavorites = isReorderingFavorites,
            onToggleReorderFavorites = onToggleReorderFavorites,
            favoritesCount = favorites.size,
            emojiMap = emojiMap,
            currentCategory = currentCategory,
            jumpCategory = jumpCategory
        )

        if(!isSearching) {
            EmojiNavigation(
                showKeys = !keyboardShown,
                onExit = onExit,
                onBackspace = onBackspace,
                categories = navCategories,
                activeCategoryItem = currentCategory.value,
                goToCategory = {
                    jumpCategory.value = it
                }
            )
        }
    }
}

fun transformEmojiForLastUsedSkinTone(
    skinTone: String,
    item: EmojiItem,
    emojiMap: Map<String, EmojiItem>,
    emojiTypeface: Typeface?
): EmojiItem {
    // default skin tone
    if(skinTone.isEmpty()) return item

    // not toneable
    if(!item.skinTones) return item

    val toned = generateSkinToneVariantOf(item.emoji, skinTone, emojiMap)

    // no need if it's identical
    if(toned == item.emoji) return item

    // if it's not renderable, skip
    if(!emojiShouldShow(toned, emojiTypeface)) return item

    return EmojiItem(
        toned,
        item.description,
        item.category,
        true,
        untoned = item.emoji
    )
}

data class EmojiNames(val names: List<String>) {
    operator fun plus(other: EmojiNames): EmojiNames {
        return EmojiNames((names + other.names).distinct())
    }
}
data class EmojiTranslations(val emojiToNames: Map<String, EmojiNames>) {
    private fun getOrBlank(key: String) = emojiToNames[key] ?: EmojiNames(emptyList())
    operator fun plus(other: EmojiTranslations): EmojiTranslations {
        return EmojiTranslations(
            buildMap {
                (emojiToNames.keys + other.emojiToNames.keys).forEach {
                    put(it, getOrBlank(it) + other.getOrBlank(it))
                }
            }
        )
    }
}

data class LooseShortcut(val emoji: String, val shortcut: String, val score: Int)


class PersistentEmojiState : PersistentActionState {
    companion object {
        var emojis: MutableState<List<EmojiItem>?> = mutableStateOf(null)
        var emojiMap: HashMap<String, EmojiItem> = HashMap()
        val favoriteGlyphs: MutableState<List<FavoriteGlyph>> = mutableStateOf(emptyList())
        var favoritesLoaded: Boolean = false

        // Language name to translations
        private val loadedTranslations: HashMap<String, EmojiTranslations> = hashMapOf()
        private val loadedTranslatedShortcuts: HashMap<String, Map<String, String>> = hashMapOf()

        @JvmStatic
        fun getTranslationForLocale(locale: Locale): EmojiTranslations? {
            if(locale.language == "en") {
                if("en_merged" in loadedTranslations) return loadedTranslations["en_merged"]

                val fromUnicode = loadedTranslations["en"] ?: return null
                val fromGemoji = loadedTranslations["en_gemoji"] ?: return null
                val merged = fromUnicode + fromGemoji

                loadedTranslations["en_merged"] = merged
                return merged
            }
            return loadedTranslations[locale.language]
        }

        @JvmStatic
        fun getTranslationForLocales(locales: List<Locale>): EmojiTranslations? {
            if(locales.size == 1) return getTranslationForLocale(locales[0])

            val key = locales.joinToString { it.language }
            if(key in loadedTranslations) return loadedTranslations[key]

            val merged = locales.fold(EmojiTranslations(emptyMap())) { t, l ->
                t + (getTranslationForLocale(l) ?: return null)
            }

            loadedTranslations[key] = merged
            return merged
        }


        @JvmStatic
        fun getShortcut(locale: Locale, text: String): String? {
            return loadedTranslatedShortcuts[locale.language]?.get(text)
        }

        @JvmStatic
        fun loadTranslationsForLanguage(context: Context, locale: Locale) {
            val language = locale.language
            if (loadedTranslations.contains(language)) return
            loadedTranslations.put(language, EmojiTranslations(hashMapOf()))

            if(language == "en") {
                // Shortcuts are sourced from gemoji
                GlobalScope.launch(Dispatchers.IO) { loadEmojis(context) }
            }

            GlobalScope.launch(Dispatchers.IO) {
                val inputStream = GZIPInputStream(context.resources.openRawResource(R.raw.emoji_i18n))

                var data: JsonObject? = null
                BufferedReader(InputStreamReader(inputStream, StandardCharsets.UTF_8)).use { reader ->
                    while (true) {
                        val line = reader.readLine()
                        if (line == null) break
                        if (line.startsWith("#")) {
                            val lineLanguage = line.substring(1).trim()
                            if (lineLanguage == language) {
                                val jsonLine = reader.readLine()
                                data = Json.parseToJsonElement(jsonLine).jsonObject
                                break
                            }
                        }
                    }
                }

                if (data != null) {
                    val translations = data.map { entry ->
                        val names = entry.value.jsonArray.map { it.jsonPrimitive.content }
                        entry.key to EmojiNames(names)
                    }.toMap()
                    loadedTranslations.put(language, EmojiTranslations(translations))

                    // Shortcuts are unique words
                    val wordCounts = hashMapOf<String, Int>()
                    val words = translations.values.flatMap { it.names.flatMap { it.split(" ") }.toSet() }
                    words.forEach {
                        wordCounts[it] = (wordCounts[it] ?: 0) + 1
                    }

                    val aliases = translations.flatMap { entry ->
                        val ttsName = entry.value.names.last()

                        val names = entry.value.names.flatMap { it.split(" ") }
                        names.filter { wordCounts[it] == 1 && it.length > 1 }.map { it.lowercase() to entry.key } +
                                if(!ttsName.contains(' ')) {
                                    listOf(ttsName.lowercase() to entry.key)
                                } else {
                                    emptyList()
                                }
                    }.reversed().toMap()

                    if(language != "en") loadedTranslatedShortcuts.put(language, aliases)
                }
            }

        }

        @JvmStatic
        suspend fun loadEmojis(context: Context) = withContext(Dispatchers.IO) {
            val stream = context.resources.openRawResource(R.raw.gemoji)
            val text = stream.bufferedReader().readText()

            val supplementalEmoteText = context.resources.openRawResource(R.raw.supplemental_emotes)
                .bufferedReader().readText()

            val compatTypeface = context.compatEmojiTypeface

            withContext(Dispatchers.Default) {
                val emojiData = Json.parseToJsonElement(text).jsonArray.toList()
                val supplementalEmoteData = Json.parseToJsonElement(supplementalEmoteText).jsonArray
                    .toList()

                val englishShortcuts = mutableListOf<LooseShortcut>()
                val englishTranslations = hashMapOf<String, EmojiNames>()

                emojis.value = (emojiData + supplementalEmoteData).mapNotNull {
                    val emoji = it.jsonObject["emoji"]!!.jsonPrimitive.content
                    val version = it.jsonObject["unicode_version"]!!.jsonPrimitive.content
                    val description = it.jsonObject["description"]!!.jsonPrimitive.content
                    val category = it.jsonObject["category"]!!.jsonPrimitive.content

                    val tags = it.jsonObject["tags"]?.jsonArray?.map { it.jsonPrimitive.content }
                        ?.toList() ?: listOf()
                    val aliases = it.jsonObject["aliases"]?.jsonArray?.map { it.jsonPrimitive.content }
                        ?.toList() ?: listOf()

                    val supported = when {
                        category == "ASCII" -> true
                        else -> emojiShouldShow(emoji, compatTypeface)
                    }

                    if(!supported) {
                        null
                    } else {
                        englishTranslations.put(emoji, EmojiNames(listOf(description) + aliases + tags))

                        if(!description.contains(' ')) {
                            englishShortcuts.add(LooseShortcut(emoji = emoji, shortcut = description, score = 10))
                        }

                        aliases.forEach { x ->
                            englishShortcuts.add(LooseShortcut(emoji = emoji, shortcut = x, score = 5))
                        }

                        if(category != "ASCII") {
                            tags.forEach { x ->
                                englishShortcuts.add(
                                    LooseShortcut(
                                        emoji = emoji,
                                        shortcut = x,
                                        score = 4
                                    )
                                )
                            }

                            val lowQualityShortcuts = setOf("flag", "united", "japanese", "mrs",
                                "lady", "empty", "small", "last", "flat", "high", "old", "low",
                                "long", "american", "cape", "costa", "cook", "diego", "central",
                                "south", "heard", "north", "san", "el", "us")

                            (tags + aliases).filter {
                                it.contains('_')
                            }.forEach { x ->
                                val shortcut = x.split('_')[0]
                                if(shortcut !in lowQualityShortcuts) {
                                    englishShortcuts.add(
                                        LooseShortcut(
                                            emoji = emoji,
                                            shortcut = shortcut,
                                            score = 0
                                        )
                                    )
                                }
                            }
                        }

                        EmojiItem(
                            emoji = emoji,
                            description = description,
                            category = category,
                            skinTones = it.jsonObject["skin_tones"]?.jsonPrimitive?.booleanOrNull == true,
                            //tags = it.jsonObject["tags"]?.jsonArray?.map { it.jsonPrimitive.content }
                            //    ?.toList() ?: listOf(),
                            //aliases =
                        )
                    }
                }

                emojiMap = HashMap<String, EmojiItem>().apply {
                    emojis.value!!.forEach {
                        put(it.emoji, it)
                    }
                }

                loadedTranslatedShortcuts["en"] = englishShortcuts
                    .sortedByDescending { it.score }
                    .distinctBy { it.shortcut }
                    .associate { it.shortcut to it.emoji }

                loadedTranslations["en_gemoji"] = EmojiTranslations(englishTranslations)
            }
        }

        @JvmStatic
        fun transformEmojiToLastSkinTone(emoji: String): String {
            val skintone = DataStoreHelper.getSetting(LastUsedSkinTone)
            return generateSkinToneVariantOf(emoji, skintone, emojiMap)
        }
    }

    override suspend fun cleanUp() { }
    override fun close() { }
}


val EmojiAction = Action(
    icon = R.drawable.smile,
    name = R.string.action_emoji_title,
    canShowKeyboard = true,
    simplePressImpl = null,
    persistentState = { manager ->
        val state = PersistentEmojiState()
        manager.getLifecycleScope().launch {
            PersistentEmojiState.favoriteGlyphs.value = manager.getContext().getFavoriteGlyphs()
            PersistentEmojiState.favoritesLoaded = true
            PersistentEmojiState.loadEmojis(manager.getContext())
        }

        state
    },
    windowImpl = { manager, persistentState ->
        object : ActionWindow() {
            private val searchText = mutableStateOf("")
            private val searching = mutableStateOf(false)
            private val activeTab = mutableStateOf(EmojiPanelTab.Emoji)
            private val reorderingFavorites = mutableStateOf(false)
            private val favoriteToast = mutableStateOf<Pair<Int, String>?>(null)
            private var toastSeq = 0

            @Composable
            override fun windowName(): String {
                return stringResource(R.string.action_emoji_title)
            }

            @Composable
            override fun WindowContents(keyboardShown: Boolean) {
                val view = LocalView.current
                val context = LocalContext.current

                LaunchedEffect(Unit) {
                    if (!PersistentEmojiState.favoritesLoaded) {
                        val loaded = context.getFavoriteGlyphs()
                        PersistentEmojiState.favoriteGlyphs.value = loaded
                        PersistentEmojiState.favoritesLoaded = true
                    }
                }

                LaunchedEffect(favoriteToast.value?.first) {
                    if (favoriteToast.value != null) {
                        delay(1200L)
                        favoriteToast.value = null
                    }
                }

                val onExit = {
                    manager.closeActionWindow()
                    manager.performHapticAndAudioFeedback(Constants.CODE_SWITCH_ALPHA_SYMBOL, view)
                }
                val onBackspace: (Boolean) -> Unit = { isRepeated ->
                    manager.backspace(1)
                    if (!isRepeated) {
                        manager.performHapticAndAudioFeedback(Constants.CODE_DELETE, view)
                    }
                }
                val toggleFav: (FavoriteGlyph) -> Unit = { fav ->
                    val ctx = manager.getContext()
                    if (!ctx.isDeviceLocked) {
                        manager.performHapticAndAudioFeedback(Constants.CODE_EMOJI, view)
                        manager.getLifecycleScope().launch {
                            val result = ctx.toggleFavoriteGlyph(fav) ?: return@launch
                            PersistentEmojiState.favoriteGlyphs.value = result.items
                            PersistentEmojiState.favoritesLoaded = true
                            val msg = when (result.status) {
                                FavoriteToggleStatus.Added -> "Pinned to ★ Favorites"
                                FavoriteToggleStatus.Removed -> "Removed from ★ Favorites"
                                FavoriteToggleStatus.Full -> "★ Favorites full (max $FavoriteGlyphLimit)"
                            }
                            favoriteToast.value = (++toastSeq) to msg
                        }
                    }
                }

                val favoritesList = PersistentEmojiState.favoriteGlyphs.value
                LaunchedEffect(favoritesList.size) {
                    if (favoritesList.size <= 1) {
                        reorderingFavorites.value = false
                    }
                }
                val favSet = remember(favoritesList) { favoritesList.map { it.value }.toSet() }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (activeTab.value) {
                        EmojiPanelTab.Emoji -> {
                            PersistentEmojiState.emojis.value?.let { emojis ->
                                EmojiGrid(
                                    onClick = {
                                        if(it.category == "ASCII") {
                                            manager.typeTextSurroundedByWhitespace(it.emoji)
                                        } else {
                                            manager.typeText(it.emoji)
                                        }
                                        if (!IncognitoMode.isEnabled()) {
                                            manager.getLifecycleScope().launch {
                                                manager.getContext().useEmoji(it.emoji)
                                            }
                                        }
                                        manager.performHapticAndAudioFeedback(Constants.CODE_EMOJI, view)
                                    },
                                    onExit = onExit,
                                    onSpace = {
                                        manager.sendCodePointEvent(Constants.CODE_SPACE)
                                        manager.performHapticAndAudioFeedback(Constants.CODE_SPACE, view)
                                    },
                                    onBackspace = onBackspace,
                                    emojis = emojis,
                                    keyboardShown = keyboardShown,
                                    emojiMap = PersistentEmojiState.emojiMap,
                                    isSearching = searching.value,
                                    searchFilter = searchText.value,
                                    onToggleFavorite = { item ->
                                        val type = if (item.category == "ASCII") {
                                            FavoriteGlyphType.AsciiEmoji
                                        } else {
                                            FavoriteGlyphType.Emoji
                                        }
                                        toggleFav(FavoriteGlyph(type, item.emoji))
                                    },
                                    isFavorite = { emoji -> emoji in favSet },
                                    favorites = favoritesList,
                                    onFavoriteClick = { fav ->
                                        when (fav.type) {
                                            FavoriteGlyphType.AsciiEmoji -> {
                                                manager.typeTextSurroundedByWhitespace(fav.value)
                                                if (!IncognitoMode.isEnabled()) {
                                                    manager.getLifecycleScope().launch {
                                                        manager.getContext().useEmoji(fav.value)
                                                    }
                                                }
                                            }
                                            FavoriteGlyphType.Emoji -> {
                                                manager.typeText(fav.value)
                                                if (!IncognitoMode.isEnabled()) {
                                                    manager.getLifecycleScope().launch {
                                                        manager.getContext().useEmoji(fav.value)
                                                    }
                                                }
                                            }
                                            FavoriteGlyphType.Kaomoji,
                                            FavoriteGlyphType.Symbol -> {
                                                manager.typeText(fav.value)
                                            }
                                        }
                                        manager.performHapticAndAudioFeedback(Constants.CODE_EMOJI, view)
                                    },
                                    onFavoriteRemove = toggleFav,
                                    onFavoritesReordered = { newOrder ->
                                        PersistentEmojiState.favoriteGlyphs.value = newOrder
                                        val ctx = manager.getContext()
                                        if (!ctx.isDeviceLocked) {
                                            manager.getLifecycleScope().launch {
                                                ctx.setFavoriteGlyphs(newOrder)
                                            }
                                        }
                                    },
                                    isReorderingFavorites = reorderingFavorites.value,
                                    onToggleReorderFavorites = {
                                        reorderingFavorites.value = !reorderingFavorites.value
                                    },
                                )
                            }
                        }
                        EmojiPanelTab.Kaomoji -> {
                            TextGlyphGrid(
                                items = KaomojiItems,
                                columns = 3,
                                onSelect = {
                                    manager.typeText(it.value)
                                    manager.performHapticAndAudioFeedback(Constants.CODE_EMOJI, view)
                                },
                                leadingNav = if (!keyboardShown) ({ LettersKey(onExit) }) else null,
                                trailingNav = if (!keyboardShown) ({ BackspaceKey(onBackspace) }) else null,
                                isSearching = searching.value,
                                searchFilter = searchText.value,
                                showBottomBar = !searching.value,
                                favoritedValues = favSet,
                                onLongPress = { item ->
                                    toggleFav(FavoriteGlyph(FavoriteGlyphType.Kaomoji, item.value))
                                },
                            )
                        }
                        EmojiPanelTab.Symbols -> {
                            TextGlyphGrid(
                                items = SymbolItems,
                                columns = 6,
                                onSelect = {
                                    manager.typeText(it.value)
                                    manager.performHapticAndAudioFeedback(Constants.CODE_EMOJI, view)
                                },
                                leadingNav = if (!keyboardShown) ({ LettersKey(onExit) }) else null,
                                trailingNav = if (!keyboardShown) ({ BackspaceKey(onBackspace) }) else null,
                                isSearching = searching.value,
                                searchFilter = searchText.value,
                                showBottomBar = !searching.value,
                                favoritedValues = favSet,
                                onLongPress = { item ->
                                    toggleFav(FavoriteGlyph(FavoriteGlyphType.Symbol, item.value))
                                },
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = favoriteToast.value != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 52.dp)
                    ) {
                        favoriteToast.value?.let { (_, msg) ->
                            Surface(
                                color = LocalKeyboardScheme.current.keyboardPress,
                                contentColor = LocalKeyboardScheme.current.onKeyboardContainer,
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text(
                                    text = msg,
                                    style = Typography.SmallMl,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }


            @Composable
            override fun WindowTitleBar(rowScope: RowScope) {
                val resources = LocalResources.current
                if(searching.value) {
                    with(rowScope) {
                        ActionHeaderSearch(searchText, Modifier.weight(1.0f))
                    }
                } else {
                    with(rowScope) {
                        Row(
                            modifier = Modifier
                                .weight(1.0f)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EmojiPanelTab.entries.forEach { tab ->
                                val selected = activeTab.value == tab
                                Surface(
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else LocalKeyboardScheme.current.keyboardContainer,
                                    contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
                                    else LocalKeyboardScheme.current.onKeyboardContainer,
                                    shape = RoundedCornerShape(16.dp),
                                    onClick = {
                                        reorderingFavorites.value = false
                                        activeTab.value = tab
                                    }
                                ) {
                                    Text(
                                        text = tab.label,
                                        style = Typography.SmallMl,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    IconButton(onClick = {
                        reorderingFavorites.value = false
                        searching.value = true
                    }) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = stringResource(R.string.action_emoji_search_for_emojis)
                        )
                    }

                    if (activeTab.value == EmojiPanelTab.Emoji) {
                        IconButton(onClick = {
                            manager.requestDialog(
                                resources.getString(R.string.action_emoji_clear_recent_emojis_question),
                                listOf(
                                    DialogRequestItem(resources.getString(R.string.action_emoji_clear_recent_emojis_cancel)) {},
                                    DialogRequestItem(resources.getString(R.string.action_emoji_clear_recent_emojis_clear)) {
                                        runBlocking {
                                            manager.getContext().resetRecentEmojis()
                                        }
                                        manager.closeActionWindow()
                                    },
                                ),
                                {}
                            )
                        }) {
                            Icon(painterResource(id = R.drawable.close), contentDescription = stringResource(
                                R.string.action_emoji_clear_recent_emojis_content_description
                            ))
                        }
                    }

                }
            }
        }
    }
)



@Preview(showBackground = true)
@Composable
fun EmojiGridPreview() {
    val context = LocalContext.current
    EmojiGrid(
        onBackspace = {},
        onClick = {},
        onExit = {},
        onSpace = {},
        emojis = listOf("😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣", "😊", "😇").map {
            EmojiItem(emoji = it, description = "", category = "Smileys & Emotion",
                skinTones = false)
        },
        keyboardShown = false,
        emojiMap = hashMapOf(),
        isSearching = false,
        searchFilter = ""
    )
}
