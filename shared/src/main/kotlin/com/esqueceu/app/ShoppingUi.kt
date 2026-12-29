@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

package com.esqueceu.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.UUID

private val ScreenMargin = 16.dp
private val BrandPurple = Color(0xFF420080)
private val LightBackground = Color(0xFFFAF8FF)
private val MercadoLavender = Color(0xFFCFBFFF)
private val CasaPeach = Color(0xFFFFD8C8)

private val sortOptions = listOf(
    "original" to "Ordem original",
    "name" to "Nome (A–Z)",
    "priceAsc" to "Menor preço",
    "priceDesc" to "Maior preço",
)

@Composable
fun EsqueceuTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    val colors = if (darkTheme) darkEsqueceuColors() else lightEsqueceuColors()
    MaterialTheme(colorScheme = colors, content = content)
}

private fun lightEsqueceuColors(): ColorScheme {
    return lightColorScheme(
        primary = BrandPurple,
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE8DBFF),
        onPrimaryContainer = BrandPurple,
        secondary = Color(0xFF6B3FA0),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE8DDFF),
        onSecondaryContainer = BrandPurple,
        tertiary = Color(0xFF8A4F45),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFFDAD0),
        onTertiaryContainer = Color(0xFF3A0B05),
        background = LightBackground,
        onBackground = BrandPurple,
        surface = LightBackground,
        onSurface = BrandPurple,
        surfaceVariant = Color(0xFFECE4FA),
        onSurfaceVariant = Color(0xFF6B5584),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = LightBackground,
        surfaceContainer = Color(0xFFF0EAFB),
        surfaceContainerHigh = Color(0xFFE9E0F8),
        surfaceContainerHighest = Color(0xFFE4D9F5),
        outline = Color(0xFF7A5C97),
        outlineVariant = Color(0xFFE4DAF2),
        error = Color(0xFFB3261E),
    )
}

private fun darkEsqueceuColors(): ColorScheme {
    return darkColorScheme(
        primary = Color(0xFFDDA6FA),
        onPrimary = Color(0xFF48155E),
        primaryContainer = Color(0xFF5D2A74),
        onPrimaryContainer = Color(0xFFF5D9FF),
        secondary = Color(0xFFD7BDE2),
        onSecondary = Color(0xFF3B2947),
        secondaryContainer = Color(0xFF523E5E),
        onSecondaryContainer = Color(0xFFF3DAFF),
        tertiary = Color(0xFFF4B8AC),
        onTertiary = Color(0xFF4A2820),
        tertiaryContainer = Color(0xFF663E35),
        onTertiaryContainer = Color(0xFFFFDAD0),
        background = Color(0xFF151218),
        onBackground = Color(0xFFE8E0E8),
        surface = Color(0xFF151218),
        onSurface = Color(0xFFE8E0E8),
        surfaceVariant = Color(0xFF4A4352),
        onSurfaceVariant = Color(0xFFCAC4CF),
        surfaceContainerLowest = Color(0xFF100D13),
        surfaceContainerLow = Color(0xFF1C1820),
        surfaceContainer = Color(0xFF231E28),
        surfaceContainerHigh = Color(0xFF2D2733),
        surfaceContainerHighest = Color(0xFF38313E),
        outline = Color(0xFF978E9E),
        outlineVariant = Color(0xFF4A4352),
    )
}

private data class CollectionPalette(
    val background: Color,
    val content: Color,
    val accent: Color,
    val priceBackground: Color,
)

private fun collectionPalette(title: String, index: Int, dark: Boolean): CollectionPalette {
    val normalized = IconCatalog.normalize(title)
    return when (normalized) {
        "mercado" -> if (dark) {
            CollectionPalette(Color(0xFF4D3977), Color(0xFFF5ECFF), Color(0xFFDDA6FA), Color(0x26FFFFFF))
        } else {
            CollectionPalette(MercadoLavender, Color(0xFF35105A), BrandPurple, Color(0x8CFFFFFF))
        }
        "casa" -> if (dark) {
            CollectionPalette(Color(0xFF5A392F), Color(0xFFFFE9DF), Color(0xFFF4B9A8), Color(0x26FFFFFF))
        } else {
            CollectionPalette(CasaPeach, Color(0xFF4A2419), Color(0xFF8A4F45), Color(0xA6FFFFFF))
        }
        "tudo" -> if (dark) {
            CollectionPalette(Color(0xFF3B2B4D), Color(0xFFF1E4FA), Color(0xFFDDA6FA), Color(0x26FFFFFF))
        } else {
            CollectionPalette(Color(0xFFE2D8FF), Color(0xFF36105A), BrandPurple, Color(0xA6FFFFFF))
        }
        else -> {
            val choices = if (dark) listOf(
                CollectionPalette(Color(0xFF253F37), Color(0xFFDDF6EA), Color(0xFF9BDCC0), Color(0x26FFFFFF)),
                CollectionPalette(Color(0xFF273B53), Color(0xFFDDEBFF), Color(0xFFA8C8F5), Color(0x26FFFFFF)),
                CollectionPalette(Color(0xFF4A4127), Color(0xFFFFF0C2), Color(0xFFF1CF7A), Color(0x26FFFFFF)),
            ) else listOf(
                CollectionPalette(Color(0xFFD7F3E4), Color(0xFF1D352B), Color(0xFF2F6B54), Color(0xA6FFFFFF)),
                CollectionPalette(Color(0xFFDCEAFF), Color(0xFF1E304A), Color(0xFF3F6DA6), Color(0xA6FFFFFF)),
                CollectionPalette(Color(0xFFFFEFC7), Color(0xFF493713), Color(0xFF8A6828), Color(0xA6FFFFFF)),
            )
            choices[Math.floorMod(index - 1, choices.size)]
        }
    }
}

/** Mercado primeiro e Casa logo depois quando existem; senão preserva a ordem das listas. */
private fun collectionOrder(lists: List<ShoppingList>): List<ShoppingList> {
    val mercado = lists.firstOrNull { it.name.trim().equals("Mercado", ignoreCase = true) } ?: return lists
    val casa = lists.firstOrNull { it.name.trim().equals("Casa", ignoreCase = true) }
    val rest = lists.filterNot { it.id == mercado.id || it.id == casa?.id }
    return buildList {
        add(mercado)
        if (casa != null) add(casa)
        addAll(rest)
    }
}

private fun searchPlaceholder(contextName: String?): String = when {
    contextName == null -> "Buscar item"
    contextName.trim().equals("Mercado", ignoreCase = true) -> "Buscar no mercado"
    contextName.trim().equals("Casa", ignoreCase = true) -> "Buscar na casa"
    else -> "Buscar em $contextName"
}

private fun addButtonLabel(contextName: String?): String = when {
    contextName == null -> "Adicionar item"
    contextName.trim().equals("Mercado", ignoreCase = true) -> "Adicionar ao mercado"
    contextName.trim().equals("Casa", ignoreCase = true) -> "Adicionar à casa"
    else -> "Adicionar a $contextName"
}

@Composable
fun ShoppingApp(initial: ShoppingData, persist: (ShoppingData) -> Boolean) {
    var data by remember { mutableStateOf(initial) }
    SyncedShoppingApp(data = data, onChange = { _, next ->
        val saved = persist(next)
        if (saved) data = next
        saved
    })
}

@Composable
fun SyncedShoppingApp(
    data: ShoppingData,
    onChange: (ShoppingData, ShoppingData) -> Boolean,
    syncControls: @Composable () -> Unit = {},
    themeControls: @Composable () -> Unit = {},
    onThemeToggle: (() -> Unit)? = null,
) {
    var selectedTab by rememberSaveable { mutableStateOf("lists") }
    var selectedList by rememberSaveable { mutableStateOf<String?>(null) }
    var selectionInitialized by rememberSaveable { mutableStateOf(false) }
    var purchased by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var sortMode by rememberSaveable { mutableStateOf("original") }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var showNewList by rememberSaveable { mutableStateOf(false) }
    var editingListIconId by rememberSaveable { mutableStateOf<String?>(null) }
    var showPreferences by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val orderedLists = remember(data.lists) { collectionOrder(data.lists) }
    val darkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f

    fun update(next: ShoppingData): Boolean {
        val saved = onChange(data, next)
        if (!saved) scope.launch { snackbar.showSnackbar("Não foi possível salvar. Tente novamente.") }
        return saved
    }

    LaunchedEffect(orderedLists) {
        if (!selectionInitialized && orderedLists.isNotEmpty()) {
            selectedList = orderedLists.first().id
            selectionInitialized = true
        }
    }
    LaunchedEffect(data.lists) {
        if (selectedList != null && data.lists.none { it.id == selectedList }) selectedList = null
        if (editingListIconId != null && data.lists.none { it.id == editingListIconId }) editingListIconId = null
    }
    LaunchedEffect(data.items) {
        val id = editingId
        if (showEditor && id != null && data.items.none { it.id == id }) {
            showEditor = false
            scope.launch { snackbar.showSnackbar("Este item não existe mais.") }
        }
    }

    val selectedListName = selectedList?.let { id -> data.lists.firstOrNull { it.id == id }?.name }
    val listItems = data.items.filter { selectedList == null || it.listId == selectedList }
    val pending = listItems.filterNot { it.purchased }
    val purchasedCount = listItems.count { it.purchased }
    val visible = listItems
        .filter {
            it.purchased == purchased &&
                (it.name.contains(search, ignoreCase = true) || it.note.contains(search, ignoreCase = true))
        }
        .let { list ->
            when (sortMode) {
                "name" -> list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                "priceAsc" -> list.sortedWith(
                    compareBy<ShoppingItem> { it.totalCents == null }
                        .thenBy { it.totalCents ?: Long.MAX_VALUE }
                )
                "priceDesc" -> list.sortedWith(
                    compareBy<ShoppingItem> { it.totalCents == null }
                        .thenByDescending { it.totalCents ?: Long.MIN_VALUE }
                )
                else -> list
            }
        }
    val addLabel = addButtonLabel(selectedListName)

    fun addItem() {
        editingId = null
        if (data.lists.isEmpty()) showNewList = true else {
            selectedTab = "lists"
            showEditor = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
                Column(
                    Modifier.fillMaxWidth().navigationBarsPadding().imePadding(),
                ) {
                    if (selectedTab == "lists") {
                        Box(
                            Modifier.fillMaxWidth().padding(horizontal = ScreenMargin, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Button(
                                onClick = { addItem() },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                contentPadding = PaddingValues(horizontal = 24.dp),
                                modifier = Modifier.widthIn(max = 648.dp).fillMaxWidth().height(54.dp)
                                    .testTag("add-item-button"),
                            ) {
                                Glyph("plus", color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    addLabel,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Row(
                            Modifier.widthIn(max = 680.dp).fillMaxWidth()
                                .padding(horizontal = ScreenMargin, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BottomNavItem("Listas", "layers", selectedTab == "lists", Modifier.weight(1f), "nav-lists") {
                                selectedTab = "lists"
                            }
                            BottomNavItem("Resumo", "chart", selectedTab == "summary", Modifier.weight(1f), "nav-summary") {
                                selectedTab = "summary"
                            }
                            BottomNavItem("Ajustes", "gear", selectedTab == "settings", Modifier.weight(1f), "nav-settings") {
                                selectedTab = "settings"
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            when (selectedTab) {
                "summary" -> SummaryPage(
                    data = data,
                    syncControls = syncControls,
                    onProfile = { showPreferences = true },
                )
                "settings" -> SettingsPage(
                    darkTheme = darkTheme,
                    sortMode = sortMode,
                    onSortModeChange = { sortMode = it },
                    themeControls = if (showPreferences) ({}) else themeControls,
                    onThemeToggle = onThemeToggle,
                    syncControls = syncControls,
                    onProfile = { showPreferences = true },
                )
                else -> ListsPage(
                    data = data,
                    orderedLists = orderedLists,
                    selectedList = selectedList,
                    selectedListName = selectedListName,
                    purchased = purchased,
                    onPurchasedChange = { purchased = it },
                    search = search,
                    onSearchChange = { search = it },
                    sortMode = sortMode,
                    pendingCount = pending.size,
                    purchasedCount = purchasedCount,
                    visible = visible,
                    onSelectList = { id ->
                        selectionInitialized = true
                        selectedList = id
                    },
                    onCreateList = { showNewList = true },
                    onChangeListIcon = { list -> editingListIconId = list.id },
                    onToggleItem = { item ->
                        update(data.copy(items = data.items.map {
                            if (it.id == item.id) it.copy(purchased = !it.purchased) else it
                        }))
                    },
                    onEditItem = { item -> editingId = item.id; showEditor = true },
                    syncControls = syncControls,
                    onProfile = { showPreferences = true },
                )
            }
        }
    }

    if (showEditor) {
        val editing = data.items.firstOrNull { it.id == editingId }
        ItemEditor(editing, data.lists, selectedList, onDismiss = { showEditor = false },
            onSave = { item ->
                val editingExisting = editingId != null
                val stillThere = data.items.any { it.id == item.id }
                when {
                    editingExisting && !stillThere -> {
                        showEditor = false
                        scope.launch { snackbar.showSnackbar("Este item não existe mais.") }
                    }
                    editingExisting -> if (update(data.copy(items = data.items.map { if (it.id == item.id) item else it }))) showEditor = false
                    else -> if (update(data.copy(items = data.items + item))) showEditor = false
                }
            }, onDelete = {
                if (update(data.copy(items = data.items.filterNot { it.id == editingId }))) showEditor = false
            })
    }
    if (showNewList) {
        NewListDialog(data.lists, onDismiss = { showNewList = false }, onSave = { name, iconId ->
            val list = ShoppingList(UUID.randomUUID().toString(), name, iconId)
            if (update(data.copy(lists = data.lists + list))) {
                selectionInitialized = true
                selectedList = list.id
                selectedTab = "lists"
                showNewList = false
            }
        })
    }
    val iconList = editingListIconId?.let { id -> data.lists.firstOrNull { it.id == id } }
    if (iconList != null) {
        IconPickerDialog(
            selectedId = iconList.iconId,
            automaticPreviewName = iconList.name,
            onDismiss = { editingListIconId = null },
            onSelect = { newIcon ->
                if (update(data.copy(lists = data.lists.map {
                        if (it.id == iconList.id) it.copy(iconId = newIcon) else it
                    }))) {
                    editingListIconId = null
                }
            },
        )
    }
    if (showPreferences) {
        PreferencesDialog(
            darkTheme = darkTheme,
            sortMode = sortMode,
            onSortModeChange = { sortMode = it },
            themeControls = themeControls,
            onThemeToggle = onThemeToggle,
            onDismiss = { showPreferences = false },
        )
    }
}

@Composable
private fun AppHeader(
    title: String,
    syncControls: @Composable () -> Unit,
    onProfile: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(start = ScreenMargin, end = 6.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.6).sp,
            color = scheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        syncControls()
        IconButton(
            onClick = onProfile,
            modifier = Modifier.semantics { contentDescription = "Perfil" }.testTag("profile-button"),
        ) {
            Glyph("profile", modifier = Modifier.size(25.dp), color = scheme.primary)
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    iconKind: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    tag: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .height(72.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) scheme.primaryContainer else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Glyph(iconKind, modifier = Modifier.size(23.dp), color = if (selected) scheme.primary else scheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(
                label,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) scheme.primary else scheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ListsPage(
    data: ShoppingData,
    orderedLists: List<ShoppingList>,
    selectedList: String?,
    selectedListName: String?,
    purchased: Boolean,
    onPurchasedChange: (Boolean) -> Unit,
    search: String,
    onSearchChange: (String) -> Unit,
    sortMode: String,
    pendingCount: Int,
    purchasedCount: Int,
    visible: List<ShoppingItem>,
    onSelectList: (String?) -> Unit,
    onCreateList: () -> Unit,
    onChangeListIcon: (ShoppingList) -> Unit,
    onToggleItem: (ShoppingItem) -> Unit,
    onEditItem: (ShoppingItem) -> Unit,
    syncControls: @Composable () -> Unit,
    onProfile: () -> Unit,
) {
    LazyColumn(
        Modifier.widthIn(max = 680.dp).fillMaxSize(),
        contentPadding = PaddingValues(bottom = 18.dp),
    ) {
        item(key = "header") {
            Column {
                AppHeader("Minhas listas", syncControls, onProfile)
                ListsCarousel(
                    data = data,
                    orderedLists = orderedLists,
                    selectedList = selectedList,
                    onSelect = onSelectList,
                    onCreateList = onCreateList,
                    onChangeIcon = onChangeListIcon,
                )
                Spacer(Modifier.height(12.dp))
                Column(Modifier.padding(horizontal = ScreenMargin)) {
                    SearchPill(
                        search = search,
                        onSearchChange = onSearchChange,
                        contextName = selectedListName,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ShoppingTab(
                            label = "Pendentes",
                            count = pendingCount,
                            selected = !purchased,
                            modifier = Modifier.defaultMinSize(minWidth = 140.dp),
                            tag = "tab-pending",
                        ) { onPurchasedChange(false) }
                        ShoppingTab(
                            label = "Comprados",
                            count = purchasedCount,
                            selected = purchased,
                            modifier = Modifier.defaultMinSize(minWidth = 140.dp),
                            tag = "tab-purchased",
                        ) { onPurchasedChange(true) }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
        if (visible.isEmpty()) {
            item(key = "empty") {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = ScreenMargin).padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Glyph(if (purchased) "check" else "bag", modifier = Modifier.size(42.dp), color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(16.dp))
                    Text(
                        if (search.isNotBlank()) "Nenhum item encontrado"
                        else if (purchased) "As conquistas vêm para cá"
                        else "Espaço para o próximo desejo",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (search.isNotBlank()) "Tente outro nome ou limpe a busca."
                        else if (purchased) "Marque um item quando comprar."
                        else "De uma maçã a um computador. Adicione o primeiro.",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            itemsIndexed(visible, key = { _, item -> item.id }) { index, item ->
                ItemRow(
                    item = item,
                    listName = if (selectedList == null) data.lists.firstOrNull { it.id == item.listId }?.name.orEmpty() else "",
                    showDivider = index < visible.lastIndex,
                    onToggle = { onToggleItem(item) },
                    onEdit = { onEditItem(item) },
                )
            }
        }
    }
}

@Composable
private fun ListsCarousel(
    data: ShoppingData,
    orderedLists: List<ShoppingList>,
    selectedList: String?,
    onSelect: (String?) -> Unit,
    onCreateList: () -> Unit,
    onChangeIcon: (ShoppingList) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cardWidth = maxWidth * 0.61f
        val listState = rememberLazyListState(
            initialFirstVisibleItemIndex = if (orderedLists.isNotEmpty()) 1 else 0,
        )
        val selectedIndex = if (selectedList == null) 0 else orderedLists.indexOfFirst { it.id == selectedList } + 1
        LaunchedEffect(selectedList, orderedLists) {
            if (selectedIndex in 0..orderedLists.size + 1) {
                listState.scrollToItem(selectedIndex)
            }
        }
        val allPending = data.items.filterNot { it.purchased }
        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth().testTag("lists-carousel"),
            contentPadding = PaddingValues(horizontal = ScreenMargin),
            horizontalArrangement = Arrangement.spacedBy(ScreenMargin),
        ) {
            item(key = "all") {
                CollectionCard(
                    title = "Tudo",
                    pendingCount = allPending.size,
                    subtotalCents = allPending.sumOf { it.totalCents ?: 0L },
                    iconId = "sacolas",
                    paletteIndex = 0,
                    selected = selectedList == null,
                    width = cardWidth,
                    onClick = { onSelect(null) },
                    list = null,
                    onChangeIcon = null,
                )
            }
            itemsIndexed(orderedLists, key = { _, list -> "list-${list.id}" }) { index, list ->
                val pending = data.items.filter { it.listId == list.id && !it.purchased }
                CollectionCard(
                    title = list.name,
                    pendingCount = pending.size,
                    subtotalCents = pending.sumOf { it.totalCents ?: 0L },
                    iconId = IconCatalog.resolveId(list.iconId, list.name),
                    paletteIndex = index + 1,
                    selected = selectedList == list.id,
                    width = cardWidth,
                    onClick = { onSelect(list.id) },
                    list = list,
                    onChangeIcon = { onChangeIcon(list) },
                )
            }
            item(key = "new-list") {
                NewListCard(width = cardWidth, onClick = onCreateList)
            }
        }
    }
}

@Composable
private fun CollectionCard(
    title: String,
    pendingCount: Int,
    subtotalCents: Long,
    iconId: String,
    paletteIndex: Int,
    selected: Boolean,
    width: Dp,
    onClick: () -> Unit,
    list: ShoppingList?,
    onChangeIcon: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val palette = collectionPalette(title, paletteIndex, dark)
    val pendingText = if (pendingCount == 1) "1 pendente" else "$pendingCount pendentes"
    val shape = RoundedCornerShape(26.dp)
    val borderColor = if (selected) (if (dark) scheme.primary else BrandPurple) else palette.content.copy(alpha = 0.10f)
    val normalizedTitle = IconCatalog.normalize(title)
    val hasManualIcon = list?.iconId != null
    val isAutoCasa = normalizedTitle == "casa" && !hasManualIcon
    val isAutoBag = (normalizedTitle == "mercado" || normalizedTitle == "tudo") && !hasManualIcon
    Box(
        Modifier.width(width).height(238.dp)
            .clip(shape)
            .background(palette.background)
            .border(if (selected) 2.dp else 1.dp, borderColor, shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onChangeIcon,
                role = Role.Button,
            )
            .semantics { this.selected = selected }
            .testTag(if (list == null) "collection-all" else "collection-${list.id}"),
    ) {
        Column(
            Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 14.dp, end = 16.dp),
        ) {
            Text(
                title,
                fontSize = 26.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                color = palette.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!isAutoCasa) {
                Spacer(Modifier.height(7.dp))
                Surface(
                    color = Color.White.copy(alpha = 0.93f),
                    contentColor = if (dark) Color(0xFF35105A) else BrandPurple,
                    shape = CircleShape,
                ) {
                    Text(
                        pendingText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
        val illustrationModifier = when {
            hasManualIcon -> Modifier.align(Alignment.BottomEnd).padding(end = 10.dp, bottom = 10.dp)
                .fillMaxWidth(0.60f).fillMaxHeight(0.60f)
            isAutoCasa -> Modifier.align(Alignment.BottomStart).padding(start = 6.dp, bottom = 6.dp)
                .fillMaxWidth(0.74f).fillMaxHeight(0.76f)
            isAutoBag -> Modifier.align(Alignment.BottomEnd).padding(end = 1.dp, bottom = 2.dp)
                .fillMaxWidth(0.94f).fillMaxHeight(0.75f)
            else -> Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 6.dp)
                .fillMaxWidth(0.75f).fillMaxHeight(0.70f)
        }
        CollectionIllustration(
            title = title,
            iconId = iconId,
            isManualIcon = hasManualIcon,
            modifier = illustrationModifier,
        )
        Surface(
            color = palette.priceBackground,
            contentColor = palette.content,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 14.dp),
        ) {
            Text(
                money(subtotalCents),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            )
        }
        if (list != null && onChangeIcon != null) {
            Box(
                Modifier.align(Alignment.TopEnd).size(34.dp)
                    .clickable(onClick = onChangeIcon)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Trocar ícone de ${list.name}"
                    },
            )
        }
    }
}

@Composable
private fun CollectionIllustration(
    title: String,
    iconId: String,
    isManualIcon: Boolean,
    modifier: Modifier = Modifier,
) {
    if (isManualIcon) {
        IconImage(iconId, modifier = modifier, contentDescription = "Ilustração de $title")
        return
    }
    when (IconCatalog.normalize(title)) {
        "casa" -> Canvas(modifier.semantics { contentDescription = "Ilustração de luminária" }) {
            drawLampIllustration()
        }
        "mercado", "tudo" -> Canvas(modifier.semantics { contentDescription = "Ilustração de sacola de compras" }) {
            drawMarketBagIllustration()
        }
        else -> IconImage(iconId, modifier = modifier.padding(8.dp), contentDescription = "Ilustração de $title")
    }
}

private fun DrawScope.drawMarketBagIllustration() {
    val sx = size.width / 160f
    val sy = size.height / 140f
    withTransform({ scale(sx, sy, pivot = Offset.Zero) }) {
        drawOval(Color(0x263A0A5A), Offset(32f, 126f), Size(102f, 10f))

        rotate(-50f, pivot = Offset(132f, 35f)) {
            drawRoundRect(Color(0xFFE8A64B), Offset(100f, 25f), Size(62f, 20f), CornerRadius(10f, 10f))
            drawRoundRect(
                Color(0xFFB87528), Offset(100f, 25f), Size(62f, 20f), CornerRadius(10f, 10f),
                style = Stroke(2f),
            )
            listOf(112f, 123f, 134f, 145f).forEach { x ->
                drawLine(Color(0xFFC88633), Offset(x, 27f), Offset(x + 5f, 43f), 2f, StrokeCap.Round)
            }
        }

        drawRoundRect(Color(0xFFF8FBFF), Offset(94f, 25f), Size(27f, 49f), CornerRadius(4f, 4f))
        drawRoundRect(Color(0xFFBBD9FF), Offset(94f, 25f), Size(27f, 16f), CornerRadius(4f, 4f))
        drawRoundRect(Color(0xFF6DA6EC), Offset(94f, 45f), Size(27f, 8f))
        drawRoundRect(Color(0xFF6A4A9A), Offset(94f, 25f), Size(27f, 49f), CornerRadius(4f, 4f), style = Stroke(2f))
        drawRoundRect(Color(0xFF4F86D9), Offset(103f, 18f), Size(10f, 8f), CornerRadius(2f))

        drawLine(Color(0xFF2F7D3E), Offset(65f, 66f), Offset(34f, 21f), 3.5f, StrokeCap.Round)
        drawLine(Color(0xFF2F7D3E), Offset(66f, 66f), Offset(50f, 18f), 3.5f, StrokeCap.Round)
        drawLine(Color(0xFF2F7D3E), Offset(67f, 66f), Offset(66f, 25f), 3.5f, StrokeCap.Round)
        fun leaf(tipX: Float, tipY: Float, baseX: Float, baseY: Float, width: Float, fill: Color) {
            val dx = tipX - baseX
            val dy = tipY - baseY
            val length = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
            val nx = -dy / length * width
            val ny = dx / length * width
            val mx = (baseX + tipX) / 2f
            val my = (baseY + tipY) / 2f
            val path = Path().apply {
                moveTo(baseX, baseY)
                quadraticTo(mx + nx, my + ny, tipX, tipY)
                quadraticTo(mx - nx, my - ny, baseX, baseY)
                close()
            }
            drawPath(path, fill)
            drawPath(path, Color(0xFF286C36), style = Stroke(2f))
        }
        leaf(33f, 17f, 64f, 62f, 11f, Color(0xFF4CA35A))
        leaf(51f, 13f, 66f, 62f, 11f, Color(0xFF62BA67))
        leaf(69f, 20f, 67f, 62f, 10f, Color(0xFF3E9150))

        val banana = Path().apply {
            moveTo(38f, 34f)
            cubicTo(28f, 46f, 40f, 64f, 73f, 60f)
            cubicTo(63f, 56f, 48f, 50f, 44f, 37f)
            close()
        }
        drawPath(banana, Color(0xFFFFD43B))
        drawPath(banana, Color(0xFFD4A000), style = Stroke(2f))
        drawLine(Color(0xFF7A541A), Offset(39f, 34f), Offset(41f, 29f), 4f, StrokeCap.Round)

        drawCircle(Color(0xFFE83E36), 15f, Offset(81f, 62f))
        drawCircle(Color(0xFFB92825), 15f, Offset(81f, 62f), style = Stroke(2f))
        val tomatoTop = Path().apply {
            moveTo(81f, 49f)
            lineTo(84f, 55f)
            lineTo(90f, 53f)
            lineTo(86f, 58f)
            lineTo(89f, 63f)
            lineTo(83f, 61f)
            lineTo(79f, 66f)
            lineTo(78f, 60f)
            lineTo(72f, 58f)
            lineTo(78f, 56f)
            close()
        }
        drawPath(tomatoTop, Color(0xFF3C914B))
        drawCircle(Color(0x66FFFFFF), 4f, Offset(76f, 57f))

        val bag = Path().apply {
            moveTo(31f, 62f)
            lineTo(129f, 62f)
            lineTo(116f, 130f)
            quadraticTo(115f, 134f, 110f, 134f)
            lineTo(50f, 134f)
            quadraticTo(45f, 134f, 44f, 130f)
            close()
        }
        drawPath(bag, Color(0xFFF6802B))
        val bagSide = Path().apply {
            moveTo(102f, 62f)
            lineTo(129f, 62f)
            lineTo(116f, 130f)
            quadraticTo(115f, 134f, 110f, 134f)
            lineTo(101f, 134f)
            close()
        }
        drawPath(bagSide, Color(0xFFE16619))
        val bagFront = Path().apply {
            moveTo(42f, 70f)
            lineTo(99f, 70f)
            lineTo(91f, 126f)
            lineTo(51f, 126f)
            close()
        }
        drawPath(bagFront, Color(0xFFFF9847))
        drawLine(Color(0xFFC95615), Offset(71f, 76f), Offset(69f, 120f), 2f, StrokeCap.Round)
        drawRoundRect(Color(0xFFFFB469), Offset(30f, 60f), Size(100f, 10f), CornerRadius(5f, 5f))
        drawRoundRect(Color(0xFFD86217), Offset(30f, 60f), Size(100f, 10f), CornerRadius(5f, 5f), style = Stroke(1.5f))

        drawLine(Color(0xFFFFC45C), Offset(132f, 19f), Offset(139f, 12f), 2.5f, StrokeCap.Round)
        drawLine(Color(0xFFFFC45C), Offset(139f, 24f), Offset(144f, 22f), 2.5f, StrokeCap.Round)
    }
}

private fun DrawScope.drawLampIllustration() {
    val sx = size.width / 160f
    val sy = size.height / 140f
    withTransform({ scale(sx, sy, pivot = Offset.Zero) }) {
        drawOval(Color(0x263A0A5A), Offset(68f, 126f), Size(80f, 10f))
        drawRoundRect(Color(0xFF6C3FC4), Offset(86f, 116f), Size(58f, 13f), CornerRadius(6.5f, 6.5f))
        drawRoundRect(
            Color(0xFF4A238F), Offset(86f, 116f), Size(58f, 13f), CornerRadius(6.5f, 6.5f),
            style = Stroke(2.5f),
        )
        drawRoundRect(Color(0xFFA77CEB), Offset(92f, 118f), Size(36f, 4f), CornerRadius(2f, 2f))

        val stem = Path().apply {
            moveTo(116f, 118f)
            cubicTo(118f, 98f, 121f, 82f, 108f, 68f)
            cubicTo(103f, 62f, 97f, 58f, 90f, 57f)
        }
        drawPath(stem, Color(0xFF4A238F), style = Stroke(7f, cap = StrokeCap.Round))
        drawPath(stem, Color(0xFF8156D5), style = Stroke(3f, cap = StrokeCap.Round))
        drawCircle(Color(0xFF4A238F), 6f, Offset(90f, 57f))
        drawCircle(Color(0xFF9B73E2), 2.5f, Offset(90f, 57f))

        drawOval(Color(0x33FFD66B), Offset(39f, 64f), Size(78f, 30f))
        rotate(-13f, pivot = Offset(76f, 42f)) {
            val shade = Path().apply {
                moveTo(43f, 57f)
                cubicTo(46f, 30f, 58f, 15f, 76f, 15f)
                cubicTo(94f, 15f, 106f, 30f, 109f, 57f)
                close()
            }
            drawPath(shade, Color(0xFF7A4BD3))
            val highlight = Path().apply {
                moveTo(51f, 53f)
                cubicTo(54f, 33f, 63f, 23f, 73f, 20f)
                cubicTo(64f, 30f, 60f, 42f, 60f, 53f)
                close()
            }
            drawPath(highlight, Color(0xFFB08BEF))
            drawPath(shade, Color(0xFF4A238F), style = Stroke(2.5f))
            drawRoundRect(Color(0xFF5C2FA8), Offset(40f, 52f), Size(72f, 8f), CornerRadius(4f, 4f))
            drawOval(Color(0xFFFFE07A), Offset(64f, 59f), Size(24f, 11f))
        }

        drawLine(Color(0xFFFFD45C), Offset(43f, 75f), Offset(28f, 91f), 3f, StrokeCap.Round)
        drawLine(Color(0xFFFFD45C), Offset(59f, 80f), Offset(48f, 99f), 3f, StrokeCap.Round)
        drawLine(Color(0xFFFFD45C), Offset(77f, 81f), Offset(76f, 101f), 3f, StrokeCap.Round)
        drawLine(Color(0xFFFFE8A8), Offset(51f, 73f), Offset(43f, 83f), 2.5f, StrokeCap.Round)
        drawLine(Color(0xFFFFD45C), Offset(33f, 48f), Offset(25f, 42f), 2.5f, StrokeCap.Round)
        drawLine(Color(0xFFFFD45C), Offset(34f, 62f), Offset(24f, 62f), 2.5f, StrokeCap.Round)
    }
}

@Composable
private fun NewListCard(width: Dp, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.width(width).height(238.dp)
            .clip(shape)
            .background(scheme.surfaceContainer)
            .border(1.dp, scheme.outlineVariant, shape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Nova lista" }
            .testTag("new-list-card"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(58.dp).clip(CircleShape).background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Glyph("plus", Modifier.size(27.dp), color = scheme.primary)
        }
        Spacer(Modifier.height(12.dp))
        Text("Nova lista", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
        Spacer(Modifier.height(3.dp))
        Text("Adicionar lista", fontSize = 12.sp, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun SearchPill(
    search: String,
    onSearchChange: (String) -> Unit,
    contextName: String?,
) {
    val scheme = MaterialTheme.colorScheme
    OutlinedTextField(
        value = search,
        onValueChange = onSearchChange,
        modifier = Modifier.fillMaxWidth().testTag("search-field"),
        singleLine = true,
        placeholder = {
            Text(searchPlaceholder(contextName), fontSize = 14.sp, color = scheme.onSurfaceVariant)
        },
        leadingIcon = {
            Glyph("search", color = scheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
        },
        trailingIcon = {
            if (search.isNotEmpty()) {
                IconButton(onClick = { onSearchChange("") }) {
                    Glyph(
                        "close",
                        modifier = Modifier.size(18.dp).semantics { contentDescription = "Limpar busca" },
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        },
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
            disabledBorderColor = Color.Transparent,
            focusedContainerColor = scheme.surfaceContainer,
            unfocusedContainerColor = scheme.surfaceContainer,
            disabledContainerColor = scheme.surfaceContainer,
            focusedTextColor = scheme.onSurface,
            unfocusedTextColor = scheme.onSurface,
            cursorColor = scheme.primary,
        ),
    )
}

@Composable
private fun ListChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) scheme.primary else scheme.surfaceContainer,
        contentColor = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
    ) {
        Row(
            Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) {
                Glyph("check", modifier = Modifier.size(14.dp), color = scheme.onPrimary)
                Spacer(Modifier.width(5.dp))
            }
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ShoppingTab(
    label: String,
    count: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    tag: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .height(42.dp)
            .clip(CircleShape)
            .background(if (selected) scheme.primary else scheme.secondaryContainer)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "$label $count",
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) scheme.onPrimary else scheme.onSecondaryContainer,
            maxLines = 1,
        )
    }
}

@Composable
private fun ItemRow(
    item: ShoppingItem,
    listName: String,
    showDivider: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val iconId = IconCatalog.resolveId(item.iconId, item.name)
    Column(
        Modifier.padding(horizontal = ScreenMargin).fillMaxWidth().testTag("shopping-item"),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = item.purchased,
                onCheckedChange = { onToggle() },
                modifier = Modifier.semantics {
                    contentDescription = if (item.purchased) "Desmarcar ${item.name}"
                    else "Marcar ${item.name} como comprado"
                },
                colors = CheckboxDefaults.colors(
                    checkedColor = scheme.primary,
                    uncheckedColor = scheme.outline,
                    checkmarkColor = scheme.onPrimary,
                ),
            )
            Spacer(Modifier.width(2.dp))
            Box(
                Modifier.size(56.dp).testTag("item-icon"),
                contentAlignment = Alignment.Center,
            ) {
                IconImage(iconId, modifier = Modifier.size(52.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column(
                Modifier.weight(1f)
                    .clickable(onClick = onEdit)
                    .padding(vertical = 4.dp),
            ) {
                Text(
                    item.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = if (item.purchased) scheme.onSurfaceVariant else scheme.onSurface,
                    textDecoration = if (item.purchased) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(quantityLabel(item), color = scheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1)
                    if (listName.isNotBlank()) {
                        Text("  ·  ", color = scheme.onSurfaceVariant, fontSize = 12.sp)
                        Text(listName, color = scheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
                if (item.note.isNotBlank()) {
                    Text(
                        item.note,
                        color = scheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            Text(
                item.totalCents?.let(::money) ?: "Sem preço",
                fontWeight = FontWeight.Bold,
                fontSize = if (item.priceCents == null) 11.sp else 14.sp,
                color = if (item.priceCents == null) scheme.onSurfaceVariant else scheme.onSurface,
                maxLines = 1,
            )
            Spacer(Modifier.width(2.dp))
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = 0.8.dp,
                color = scheme.outlineVariant.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun SummaryPage(
    data: ShoppingData,
    syncControls: @Composable () -> Unit,
    onProfile: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val pendingItems = data.items.filterNot { it.purchased }
    val boughtItems = data.items.filter { it.purchased }
    val pendingTotal = pendingItems.sumOf { it.totalCents ?: 0L }
    val boughtTotal = boughtItems.sumOf { it.totalCents ?: 0L }
    Column(
        Modifier.widthIn(max = 680.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
    ) {
        AppHeader("Resumo", syncControls, onProfile)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Totais de todas as listas",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurfaceVariant,
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SummaryMetricCard(
                    title = "Pendentes",
                    value = money(pendingTotal),
                    subtitle = if (pendingItems.size == 1) "1 item" else "${pendingItems.size} itens",
                    modifier = Modifier.weight(1f),
                )
                SummaryMetricCard(
                    title = "Comprados",
                    value = money(boughtTotal),
                    subtitle = if (boughtItems.size == 1) "1 item" else "${boughtItems.size} itens",
                    modifier = Modifier.weight(1f),
                )
            }
            SummaryMetricCard(
                title = "Total",
                value = money(pendingTotal + boughtTotal),
                subtitle = if (data.items.size == 1) "1 item nas listas" else "${data.items.size} itens nas listas",
                modifier = Modifier.fillMaxWidth(),
                highlighted = true,
            )
            Text(
                "Por lista",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (data.lists.isEmpty()) {
                Text(
                    "Nenhuma lista criada ainda.",
                    fontSize = 14.sp,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                data.lists.forEach { list ->
                    val items = data.items.filter { it.listId == list.id }
                    val pending = items.filterNot { it.purchased }
                    val pendingValue = pending.sumOf { it.totalCents ?: 0L }
                    Surface(
                        color = scheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().testTag("summary-list-${list.id}"),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(scheme.surfaceContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                IconImage(IconCatalog.resolveId(list.iconId, list.name), Modifier.size(32.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    list.name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${pending.size} pendentes · ${items.size} itens",
                                    fontSize = 12.sp,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                money(pendingValue),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onSurface,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        color = if (highlighted) scheme.primaryContainer else scheme.surfaceContainerLowest,
        contentColor = scheme.onSurface,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = scheme.onSurfaceVariant)
            Spacer(Modifier.height(5.dp))
            Text(
                value,
                fontSize = if (highlighted) 23.sp else 19.sp,
                fontWeight = FontWeight.Bold,
                color = if (highlighted) scheme.onPrimaryContainer else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.sp, color = scheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun SettingsPage(
    darkTheme: Boolean,
    sortMode: String,
    onSortModeChange: (String) -> Unit,
    themeControls: @Composable () -> Unit,
    onThemeToggle: (() -> Unit)?,
    syncControls: @Composable () -> Unit,
    onProfile: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier.widthIn(max = 680.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
    ) {
        AppHeader("Ajustes", syncControls, onProfile)
        Column(
            Modifier.fillMaxWidth().padding(horizontal = ScreenMargin),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                color = scheme.surfaceContainerLowest,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    ThemePreferenceRow(
                        darkTheme = darkTheme,
                        themeControls = themeControls,
                        onThemeToggle = onThemeToggle,
                    )
                }
            }
            Text(
                "Ordenação dos itens",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                modifier = Modifier.padding(top = 4.dp),
            )
            Surface(
                color = scheme.surfaceContainerLowest,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                    OrderingPreference(sortMode, onSortModeChange)
                }
            }
            Text(
                "A sincronização com o PC é sempre manual e só começa quando você toca no ícone de sincronizar no topo. Nenhuma conta é criada e os dados ficam neste aparelho.",
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun ThemePreferenceRow(
    darkTheme: Boolean,
    themeControls: @Composable () -> Unit,
    onThemeToggle: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val rowModifier = if (onThemeToggle != null) {
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .toggleable(value = darkTheme, role = Role.Switch, onValueChange = { onThemeToggle() })
            .semantics { contentDescription = if (darkTheme) "Usar tema claro" else "Usar tema escuro" }
            .testTag("theme-toggle-row")
    } else {
        Modifier.fillMaxWidth().testTag("theme-toggle-row")
    }
    Row(
        rowModifier.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Tema escuro",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
            )
            Text(
                if (darkTheme) "Ativado" else "Desativado — tema claro por padrão",
                fontSize = 12.sp,
                color = scheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(10.dp))
        if (onThemeToggle != null) {
            Switch(
                checked = darkTheme,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = scheme.onPrimary,
                    checkedTrackColor = scheme.primary,
                    uncheckedThumbColor = scheme.outline,
                    uncheckedTrackColor = scheme.surfaceContainerHigh,
                    uncheckedBorderColor = scheme.outlineVariant,
                ),
            )
        } else {
            themeControls()
        }
    }
}

@Composable
private fun OrderingPreference(sortMode: String, onSortModeChange: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        sortOptions.forEach { (value, label) ->
            val selected = sortMode == value
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSortModeChange(value) },
                    )
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = selected,
                    onClick = null,
                    colors = RadioButtonDefaults.colors(
                        selectedColor = scheme.primary,
                        unselectedColor = scheme.outline,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    label,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = scheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun PreferencesDialog(
    darkTheme: Boolean,
    sortMode: String,
    onSortModeChange: (String) -> Unit,
    themeControls: @Composable () -> Unit,
    onThemeToggle: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Preferências locais", fontWeight = FontWeight.ExtraBold, color = scheme.onSurface)
        },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Tema e ordenação ficam salvos neste aparelho. Nenhuma conta é necessária.",
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = scheme.onSurfaceVariant,
                )
                Surface(
                    color = scheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                        ThemePreferenceRow(
                            darkTheme = darkTheme,
                            themeControls = themeControls,
                            onThemeToggle = onThemeToggle,
                        )
                    }
                }
                Text(
                    "Ordenação",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(top = 4.dp),
                )
                OrderingPreference(sortMode, onSortModeChange)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        },
    )
}

@Composable
private fun IconImage(iconId: String, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val id = iconId.takeIf { IconCatalog.isValidId(it) } ?: IconCatalog.FALLBACK_ID
    val bitmap = rememberIconBitmap(id)
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Fit,
        )
    } else {
        Box(modifier, contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(18.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            )
        }
    }
}

@Composable
private fun IconSelectorRow(
    selectedId: String?,
    automaticPreviewName: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val display = IconCatalog.resolve(selectedId, automaticPreviewName)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = scheme.surfaceContainer,
        contentColor = scheme.onSurface,
        modifier = Modifier.fillMaxWidth()
            .semantics { contentDescription = "Escolher ícone" }
            .testTag("choose-icon"),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                IconImage(display.id, Modifier.size(32.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Ícone", fontSize = 12.sp, color = scheme.onSurfaceVariant)
                Text(
                    if (selectedId == null) "Automático · ${display.name}" else display.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text("Escolher", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = scheme.primary)
        }
    }
}

@Composable
private fun IconPickerDialog(
    selectedId: String?,
    automaticPreviewName: String,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(query) { IconCatalog.search(query) }
    val scheme = MaterialTheme.colorScheme
    val autoEntry = IconCatalog.resolve(null, automaticPreviewName)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Escolher ícone", fontFamily = FontFamily.Serif) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { if (it.length <= 60) query = it },
                    modifier = Modifier.fillMaxWidth().testTag("icon-search"),
                    singleLine = true,
                    placeholder = { Text("Buscar ícone", fontSize = 14.sp) },
                    leadingIcon = { Glyph("search", color = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Glyph(
                                    "close",
                                    modifier = Modifier.size(18.dp).semantics { contentDescription = "Limpar busca de ícone" },
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = scheme.surfaceContainer,
                        unfocusedContainerColor = scheme.surfaceContainer,
                        cursorColor = scheme.primary,
                    ),
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    onClick = { onSelect(null) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selectedId == null) scheme.primaryContainer else scheme.surfaceContainer,
                    contentColor = if (selectedId == null) scheme.onPrimaryContainer else scheme.onSurface,
                    modifier = Modifier.fillMaxWidth().testTag("icon-auto"),
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconImage(autoEntry.id, Modifier.size(32.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Automático", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Sugerido: ${autoEntry.name}",
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selectedId == null) {
                            Glyph("check", Modifier.size(18.dp), color = scheme.primary)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (results.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                        Text("Nenhum ícone encontrado", color = scheme.onSurfaceVariant, fontSize = 13.sp)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier.fillMaxWidth().height(260.dp).testTag("icon-grid"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(results, key = { it.id }) { entry ->
                            val selected = selectedId == entry.id
                            Column(
                                Modifier.clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) scheme.primaryContainer else Color.Transparent)
                                    .clickable { onSelect(entry.id) }
                                    .padding(4.dp)
                                    .testTag("icon-option-${entry.id}")
                                    .semantics { contentDescription = entry.name },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                    IconImage(entry.id, Modifier.size(36.dp))
                                }
                                Text(
                                    entry.name,
                                    fontSize = 9.sp,
                                    lineHeight = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Ícones: Twemoji (github.com/jdecked/twemoji), © Twitter, Inc. e colaboradores, licença CC-BY 4.0.",
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    color = scheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
private fun ItemEditor(item: ShoppingItem?, lists: List<ShoppingList>, selected: String?, onDismiss: () -> Unit,
    onSave: (ShoppingItem) -> Unit, onDelete: () -> Unit) {
    var name by rememberSaveable(item?.id) { mutableStateOf(item?.name ?: "") }
    var listId by rememberSaveable(item?.id) { mutableStateOf(item?.listId ?: selected ?: lists.firstOrNull()?.id.orEmpty()) }
    var quantity by rememberSaveable(item?.id) { mutableStateOf(item?.quantity?.toPlainString()?.replace('.', ',') ?: "1") }
    var unit by rememberSaveable(item?.id) { mutableStateOf(item?.unit ?: "un") }
    var price by rememberSaveable(item?.id) { mutableStateOf(item?.priceCents?.let { BigDecimal.valueOf(it, 2).toPlainString().replace('.', ',') } ?: "") }
    var note by rememberSaveable(item?.id) { mutableStateOf(item?.note ?: "") }
    var link by rememberSaveable(item?.id) { mutableStateOf(item?.link ?: "") }
    var iconId by rememberSaveable(item?.id) { mutableStateOf(item?.iconId) }
    var showIconPicker by rememberSaveable { mutableStateOf(false) }
    var attempted by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val validQuantity = parseQuantity(quantity)
    val validPrice = if (price.isBlank()) null else parsePrice(price)
    val nameError = attempted && name.isBlank()
    val quantityError = attempted && validQuantity == null
    val priceError = attempted && price.isNotBlank() && validPrice == null
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = scheme.background,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (item == null) "O que você quer comprar?" else "Os detalhes fazem diferença.",
                fontFamily = FontFamily.Serif, fontSize = 27.sp, color = scheme.onSurface)
            Text("Só o nome é obrigatório.", color = scheme.onSurfaceVariant, fontSize = 13.sp)
            OutlinedTextField(value = name, onValueChange = { if (it.length <= 120) name = it }, label = { Text("Nome do item") },
                modifier = Modifier.fillMaxWidth(), singleLine = true, isError = nameError,
                supportingText = if (nameError) ({ Text("Dê um nome ao item.") }) else null, shape = RoundedCornerShape(14.dp))
            IconSelectorRow(
                selectedId = iconId,
                automaticPreviewName = name,
                onClick = { showIconPicker = true },
            )
            Text("Em qual lista?", color = scheme.onSurfaceVariant, fontSize = 13.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                lists.forEach { list -> ListChip(list.name, list.id == listId) { listId = list.id } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = quantity, onValueChange = { if (it.length <= 10) quantity = it }, label = { Text("Quantidade") },
                    modifier = Modifier.weight(1f), singleLine = true, isError = quantityError,
                    supportingText = if (quantityError) ({ Text("De 0,001 a 10.000.") }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), shape = RoundedCornerShape(14.dp))
                OutlinedTextField(value = unit, onValueChange = { if (it.length <= 20) unit = it }, label = { Text("Unidade") },
                    modifier = Modifier.weight(1f), singleLine = true, placeholder = { Text("un, kg, L…") }, shape = RoundedCornerShape(14.dp))
            }
            OutlinedTextField(value = price, onValueChange = { if (it.length <= 12) price = it }, label = { Text("Preço por unidade (opcional)") },
                prefix = { Text("R$ ") }, modifier = Modifier.fillMaxWidth(), singleLine = true, isError = priceError,
                supportingText = { Text(if (priceError) "Use um valor de 0 a 1.000.000, com até 2 casas decimais." else "O total considera a quantidade informada.") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), shape = RoundedCornerShape(14.dp))
            OutlinedTextField(value = note, onValueChange = { if (it.length <= 500) note = it }, label = { Text("Uma observação? (opcional)") },
                modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4, shape = RoundedCornerShape(14.dp))
            OutlinedTextField(value = link, onValueChange = { if (it.length <= 2000) link = it }, label = { Text("Link do produto (opcional)") },
                modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), shape = RoundedCornerShape(14.dp))
            Button(onClick = {
                attempted = true
                if (name.isNotBlank() && validQuantity != null && (price.isBlank() || validPrice != null)) {
                    onSave(ShoppingItem(id = item?.id ?: UUID.randomUUID().toString(), listId = listId, name = name.trim(),
                        quantity = validQuantity, unit = unit.trim(), priceCents = validPrice, note = note.trim(),
                        link = link.trim(), purchased = item?.purchased ?: false, iconId = iconId))
                }
            }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) {
                Text(if (item == null) "Colocar na lista" else "Salvar alterações", fontWeight = FontWeight.SemiBold)
            }
            if (item != null) TextButton(onClick = { confirmDelete = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Excluir item", color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (showIconPicker) {
        IconPickerDialog(
            selectedId = iconId,
            automaticPreviewName = name,
            onDismiss = { showIconPicker = false },
            onSelect = { chosen ->
                iconId = chosen
                showIconPicker = false
            },
        )
    }
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false },
        title = { Text("Excluir ${item?.name}?") }, text = { Text("O item será removido desta lista.") },
        confirmButton = { TextButton(onClick = onDelete) { Text("Excluir") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } })
}

@Composable
private fun NewListDialog(lists: List<ShoppingList>, onDismiss: () -> Unit, onSave: (String, String?) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var iconId by rememberSaveable { mutableStateOf<String?>(null) }
    var showIconPicker by rememberSaveable { mutableStateOf(false) }
    val duplicate = lists.any { it.name.equals(name.trim(), ignoreCase = true) }
    if (showIconPicker) {
        IconPickerDialog(
            selectedId = iconId,
            automaticPreviewName = name,
            onDismiss = { showIconPicker = false },
            onSelect = { chosen ->
                iconId = chosen
                showIconPicker = false
            },
        )
    } else {
        AlertDialog(onDismissRequest = onDismiss,
            title = { Text("Uma lista para quê?", fontFamily = FontFamily.Serif) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(value = name, onValueChange = { if (it.length <= 40) name = it },
                        label = { Text("Nome da lista") }, placeholder = { Text("Viagem, presentes, oficina…") },
                        singleLine = true, isError = duplicate,
                        supportingText = if (duplicate) ({ Text("Já existe uma lista com esse nome.") }) else null)
                    IconSelectorRow(
                        selectedId = iconId,
                        automaticPreviewName = name,
                        onClick = { showIconPicker = true },
                    )
                }
            },
            confirmButton = { TextButton(enabled = name.isNotBlank() && !duplicate, onClick = { onSave(name.trim(), iconId) }) { Text("Criar lista") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } })
    }
}

@Composable
private fun Glyph(kind: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    val tint = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurface else color
    Canvas(modifier.size(22.dp)) {
        val ink = tint
        val scale = size.minDimension / 24f
        withTransform({ scale(scale, scale, pivot = Offset.Zero) }) {
            val stroke = Stroke(width = 1.8f, cap = StrokeCap.Round)
            fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(ink, Offset(x1, y1), Offset(x2, y2), 1.8f, StrokeCap.Round)
            when (kind) {
                "plus" -> { line(12f, 5f, 12f, 19f); line(5f, 12f, 19f, 12f) }
                "close" -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
                "search" -> { drawCircle(ink, 6.5f, Offset(10f, 10f), style = stroke); line(15f, 15f, 21f, 21f) }
                "check" -> { line(5f, 12f, 10f, 17f); line(10f, 17f, 20f, 6f) }
                "arrow" -> { line(9f, 5f, 16f, 12f); line(16f, 12f, 9f, 19f) }
                "edit" -> {
                    line(4f, 20f, 8f, 19f); line(8f, 19f, 20f, 7f); line(20f, 7f, 17f, 4f)
                    line(17f, 4f, 5f, 16f); line(5f, 16f, 4f, 20f)
                }
                "lists" -> { drawRoundRect(ink, Offset(4f, 3f), Size(16f, 18f), CornerRadius(3f), style = stroke); line(8f, 8f, 16f, 8f); line(8f, 12f, 16f, 12f); line(8f, 16f, 13f, 16f) }
                "sync" -> {
                    drawArc(ink, startAngle = 205f, sweepAngle = 125f, useCenter = false,
                        topLeft = Offset(5f, 5f), size = Size(14f, 14f), style = stroke)
                    drawArc(ink, startAngle = 25f, sweepAngle = 125f, useCenter = false,
                        topLeft = Offset(5f, 5f), size = Size(14f, 14f), style = stroke)
                    drawPath(Path().apply { moveTo(15.5f, 4.2f); lineTo(18.8f, 8.4f); lineTo(13.6f, 8.7f) }, ink, style = stroke)
                    drawPath(Path().apply { moveTo(8.5f, 19.8f); lineTo(5.2f, 15.6f); lineTo(10.4f, 15.3f) }, ink, style = stroke)
                }
                "tune" -> {
                    line(4f, 7f, 20f, 7f); line(4f, 12f, 20f, 12f); line(4f, 17f, 20f, 17f)
                    drawCircle(ink, 2.3f, Offset(9f, 7f), style = Stroke(2f))
                    drawCircle(ink, 2.3f, Offset(15f, 12f), style = Stroke(2f))
                    drawCircle(ink, 2.3f, Offset(10f, 17f), style = Stroke(2f))
                }
                "profile" -> {
                    drawCircle(ink, 3.8f, Offset(12f, 8f), style = stroke)
                    val shoulders = Path().apply {
                        moveTo(4.5f, 20f)
                        cubicTo(4.5f, 15.8f, 7.6f, 14f, 12f, 14f)
                        cubicTo(16.4f, 14f, 19.5f, 15.8f, 19.5f, 20f)
                    }
                    drawPath(shoulders, ink, style = stroke)
                }
                "layers" -> {
                    val top = Path().apply {
                        moveTo(12f, 4f); lineTo(20f, 8.5f); lineTo(12f, 13f); lineTo(4f, 8.5f); close()
                    }
                    drawPath(top, ink, style = stroke)
                    drawPath(Path().apply { moveTo(4f, 12.5f); lineTo(12f, 17f); lineTo(20f, 12.5f) }, ink, style = stroke)
                    drawPath(Path().apply { moveTo(4f, 16.5f); lineTo(12f, 21f); lineTo(20f, 16.5f) }, ink, style = stroke)
                }
                "chart" -> {
                    line(4f, 20f, 20f, 20f)
                    drawLine(ink, Offset(7.5f, 17f), Offset(7.5f, 12.5f), 2.4f, StrokeCap.Round)
                    drawLine(ink, Offset(12f, 17f), Offset(12f, 8f), 2.4f, StrokeCap.Round)
                    drawLine(ink, Offset(16.5f, 17f), Offset(16.5f, 4.5f), 2.4f, StrokeCap.Round)
                }
                "gear" -> {
                    drawCircle(ink, 2.1f, Offset(12f, 12f), style = Stroke(1.9f))
                    drawCircle(ink, 6.1f, Offset(12f, 12f), style = Stroke(2.5f))
                    for (index in 0 until 8) {
                        val angle = Math.toRadians(index * 45.0)
                        val cos = kotlin.math.cos(angle).toFloat()
                        val sin = kotlin.math.sin(angle).toFloat()
                        drawLine(
                            ink,
                            Offset(12f + 6.8f * cos, 12f + 6.8f * sin),
                            Offset(12f + 9.3f * cos, 12f + 9.3f * sin),
                            3.1f,
                            StrokeCap.Round,
                        )
                    }
                }
                "bag" -> {
                    drawRoundRect(ink, Offset(4f, 7f), Size(16f, 14f), CornerRadius(2f), style = stroke)
                    drawPath(Path().apply { moveTo(8f, 9f); lineTo(8f, 6f); cubicTo(8f, 0f, 16f, 0f, 16f, 6f); lineTo(16f, 9f) }, ink, style = stroke)
                }
            }
        }
    }
}
