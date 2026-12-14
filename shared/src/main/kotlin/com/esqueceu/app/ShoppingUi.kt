@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.esqueceu.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.UUID

private val CardShape = RoundedCornerShape(22.dp)

@Composable
fun EsqueceuTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) darkEsqueceuColors() else lightEsqueceuColors()
    MaterialTheme(colorScheme = colors, content = content)
}

private fun lightEsqueceuColors(): ColorScheme {
    val paper = Color(0xFFF8F7F2)
    val ink = Color(0xFF232C27)
    val green = Color(0xFF245B49)
    val muted = Color(0xFF69736A)
    val line = Color(0xFFE4E6DD)
    val yellow = Color(0xFFF2D66D)
    val softGreen = Color(0xFFEAF0E7)
    return lightColorScheme(
        primary = green, onPrimary = Color.White,
        primaryContainer = softGreen, onPrimaryContainer = green,
        secondary = green, onSecondary = Color.White,
        secondaryContainer = softGreen, onSecondaryContainer = green,
        tertiary = yellow, onTertiary = ink,
        background = paper, onBackground = ink,
        surface = paper, onSurface = ink,
        surfaceVariant = softGreen, onSurfaceVariant = muted,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color.White,
        surfaceContainer = Color.White,
        surfaceContainerHigh = Color.White,
        surfaceContainerHighest = Color.White,
        outline = line, outlineVariant = line,
    )
}

private fun darkEsqueceuColors(): ColorScheme {
    val background = Color(0xFF141A17)
    val ink = Color(0xFFE7EDE6)
    val green = Color(0xFF8CCFAE)
    val muted = Color(0xFFA9B6AC)
    val line = Color(0xFF3A463F)
    val yellow = Color(0xFF40391F)
    val softGreen = Color(0xFF24302A)
    val card = Color(0xFF1D2621)
    return darkColorScheme(
        primary = green, onPrimary = Color(0xFF0E2A21),
        primaryContainer = softGreen, onPrimaryContainer = green,
        secondary = green, onSecondary = Color(0xFF0E2A21),
        secondaryContainer = softGreen, onSecondaryContainer = green,
        tertiary = yellow, onTertiary = Color(0xFFF0D98A),
        background = background, onBackground = ink,
        surface = background, onSurface = ink,
        surfaceVariant = softGreen, onSurfaceVariant = muted,
        surfaceContainerLowest = card,
        surfaceContainerLow = card,
        surfaceContainer = card,
        surfaceContainerHigh = Color(0xFF232E28),
        surfaceContainerHighest = Color(0xFF28342D),
        outline = line, outlineVariant = line,
    )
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
fun SyncedShoppingApp(data: ShoppingData, onChange: (ShoppingData, ShoppingData) -> Boolean,
    syncControls: @Composable () -> Unit = {}, settingsControls: @Composable () -> Unit = {}) {
    var selectedTag by rememberSaveable { mutableStateOf<String?>(null) }
    var purchased by rememberSaveable { mutableStateOf(false) }
    var search by rememberSaveable { mutableStateOf("") }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var showNewTag by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun update(next: ShoppingData): Boolean {
        val saved = onChange(data, next)
        if (!saved) scope.launch { snackbar.showSnackbar("Não foi possível salvar. Tente novamente.") }
        return saved
    }
    fun createTag(name: String): ShoppingList? {
        val tag = ShoppingList(UUID.randomUUID().toString(), name)
        return tag.takeIf { update(data.copy(lists = data.lists + tag)) }
    }
    fun removeTag(id: String): Boolean = update(data.copy(
        lists = data.lists.filterNot { it.id == id },
        items = data.items.map { item ->
            if (id in item.tagIds) item.copy(tagIds = item.tagIds - id) else item
        },
    ))
    LaunchedEffect(data.lists) {
        if (selectedTag != null && data.lists.none { it.id == selectedTag }) selectedTag = null
    }
    LaunchedEffect(data.items) {
        val id = editingId
        if (showEditor && id != null && data.items.none { it.id == id }) {
            showEditor = false
            scope.launch { snackbar.showSnackbar("Este item não existe mais.") }
        }
    }
    val tagFilter = selectedTag
    val filteredItems = data.items.filter { tagFilter == null || tagFilter in it.tagIds }
    val visible = filteredItems.filter { it.purchased == purchased &&
        (it.name.contains(search, ignoreCase = true) || it.note.contains(search, ignoreCase = true)) }
    val pending = filteredItems.filterNot { it.purchased }
    val tagsById = data.lists.associateBy { it.id }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background, shadowElevation = 4.dp) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().imePadding(), contentAlignment = Alignment.Center) {
                    Row(Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Já comprado", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(money(filteredItems.filter { it.purchased }.sumOf { it.totalCents ?: 0L }),
                                fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Button(onClick = {
                            editingId = null
                            showEditor = true
                        },
                            shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(horizontal = 20.dp),
                            modifier = Modifier.height(54.dp)) {
                            Glyph("plus", color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Adicionar item", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            LazyColumn(Modifier.widthIn(max = 680.dp).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 18.dp, bottom = 22.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                            Glyph("bag", color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(APP_NAME, fontSize = 20.sp, lineHeight = 24.sp,
                            fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp,
                            color = MaterialTheme.colorScheme.onSurface, maxLines = 2, modifier = Modifier.weight(1f))
                        IconButton(onClick = { showNewTag = true }) {
                            Glyph("lists", modifier = Modifier.semantics { contentDescription = "Criar tag" })
                        }
                        IconButton(onClick = { showSettings = true },
                            modifier = Modifier.semantics { contentDescription = "Configurações" }) {
                            Glyph("settings")
                        }
                    }
                    Column(Modifier.padding(horizontal = 22.dp)) {
                        syncControls()
                        BudgetCard(pending)
                        Spacer(Modifier.height(20.dp))
                        OutlinedTextField(value = search, onValueChange = { search = it },
                            modifier = Modifier.fillMaxWidth(), singleLine = true,
                            placeholder = { Text("O que você está procurando?", fontSize = 14.sp) },
                            leadingIcon = { Glyph("search", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                            trailingIcon = { if (search.isNotEmpty()) IconButton(onClick = { search = "" }) {
                                Glyph("close", modifier = Modifier.semantics { contentDescription = "Limpar busca" })
                            } }, shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest))
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TagChip("Tudo", selectedTag == null) { selectedTag = null }
                        TagPickerChips(data.lists, isSelected = { it == selectedTag },
                            onSelect = { selectedTag = it }, onDelete = ::removeTag)
                        Surface(onClick = { showNewTag = true }, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
                            Box(Modifier.size(42.dp).semantics { contentDescription = "Nova tag" }, contentAlignment = Alignment.Center) { Glyph("plus") }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(tagsById[tagFilter]?.name ?: "Suas compras",
                            fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                        Text("${filteredItems.count { it.purchased }}/${filteredItems.size} feitos", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    }
                    Row(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 16.dp, top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !purchased, onClick = { purchased = false }, label = { Text("A comprar · ${pending.size}") },
                            shape = RoundedCornerShape(12.dp), colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.surfaceVariant, selectedLabelColor = MaterialTheme.colorScheme.primary))
                        FilterChip(selected = purchased, onClick = { purchased = true }, label = { Text("Comprados · ${filteredItems.count { it.purchased }}") },
                            shape = RoundedCornerShape(12.dp), colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.surfaceVariant, selectedLabelColor = MaterialTheme.colorScheme.primary))
                    }
                }
                if (visible.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Glyph(if (purchased) "check" else "bag", modifier = Modifier.size(40.dp), color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(16.dp))
                        Text(if (search.isNotBlank()) "Nenhum item encontrado" else if (purchased) "As conquistas vêm para cá" else "Espaço para o próximo desejo",
                            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(6.dp))
                        Text(if (search.isNotBlank()) "Tente outro nome ou limpe a busca." else if (purchased) "Marque um item quando comprar." else "De uma maçã a um computador. Adicione o primeiro.",
                            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(visible, key = { it.id }) { item ->
                    val tagNames = item.tagIds.mapNotNull { tagsById[it]?.name }.sorted().joinToString(" · ")
                    ItemCard(item, tagNames,
                        onToggle = { update(data.copy(items = data.items.map { if (it.id == item.id) it.copy(purchased = !it.purchased) else it })) },
                        onEdit = { editingId = item.id; showEditor = true })
                }
                if (visible.isNotEmpty()) item {
                    Text("Só o nome já basta. Os detalhes ficam por sua conta.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp))
                }
            }
        }
    }
    if (showEditor) {
        val editing = data.items.firstOrNull { it.id == editingId }
        ItemEditor(editing, data.lists, tagFilter, onDismiss = { showEditor = false },
            onCreateTag = ::createTag, onDeleteTag = ::removeTag,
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
    if (showNewTag) NewTagDialog(data.lists, onDismiss = { showNewTag = false }, onSave = { name ->
        createTag(name)?.let { tag ->
            selectedTag = tag.id
            showNewTag = false
        }
    })
    if (showSettings) AlertDialog(
        onDismissRequest = { showSettings = false },
        title = { Text("Configurações", fontFamily = FontFamily.Serif) },
        text = settingsControls,
        confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Fechar") } },
    )
}

@Composable
private fun BudgetCard(items: List<ShoppingItem>) {
    val scheme = MaterialTheme.colorScheme
    Surface(color = scheme.tertiary, contentColor = scheme.onTertiary, shape = CardShape, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Ainda na sua lista", fontSize = 13.sp, color = scheme.onTertiary)
                Text(money(items.sumOf { it.totalCents ?: 0L }), fontSize = 30.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = (-1).sp, color = scheme.onTertiary)
                Spacer(Modifier.height(7.dp))
                val unknown = items.count { it.priceCents == null }
                Text(if (unknown == 0) "${items.size} itens · total estimado" else "${items.size} itens · $unknown sem preço",
                    fontSize = 12.sp, color = scheme.onTertiary.copy(alpha = 0.75f))
            }
            BagIllustration(Modifier.size(84.dp), body = scheme.primary, accent = scheme.tertiary)
        }
    }
}

@Composable
private fun TagPickerChips(tags: List<ShoppingList>, isSelected: (String) -> Boolean,
    onSelect: (String) -> Unit, onDelete: (String) -> Boolean) {
    var tagToDelete by remember { mutableStateOf<String?>(null) }
    tags.forEach { tag ->
        key(tag.id) {
            val deleting = tagToDelete == tag.id
            TagChip(tag.name, isSelected(tag.id), deleting,
                onLongClick = { tagToDelete = if (deleting) null else tag.id },
                onClick = {
                    if (deleting) {
                        if (onDelete(tag.id)) tagToDelete = null
                    } else {
                        tagToDelete = null
                        onSelect(tag.id)
                    }
                },
            )
        }
    }
}

@Composable
private fun TagChip(label: String, isSelected: Boolean, deleting: Boolean = false,
    onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val background = when {
        deleting -> scheme.error
        isSelected -> scheme.onSurface
        else -> scheme.surfaceContainerLowest
    }
    val foreground = when {
        deleting -> scheme.onError
        isSelected -> scheme.background
        else -> scheme.onSurfaceVariant
    }
    Surface(shape = shape, color = background, contentColor = foreground,
        modifier = Modifier.clip(shape)
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick,
                onLongClickLabel = if (deleting) "Cancelar exclusão" else "Mostrar opção de excluir tag")
            .semantics {
                if (deleting) contentDescription = "Excluir $label" else selected = isSelected
            },
        border = if (deleting || isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, scheme.outline)) {
        Text(if (deleting) "Excluir" else label, modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ItemCard(item: ShoppingItem, tagNames: String, onToggle: () -> Unit, onEdit: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(onClick = onEdit, color = scheme.surfaceContainerLowest, shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outline),
        modifier = Modifier.padding(horizontal = 22.dp, vertical = 5.dp).fillMaxWidth()) {
        Row(Modifier.padding(end = 14.dp, top = 12.dp, bottom = 12.dp, start = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = item.purchased, onCheckedChange = { onToggle() },
                modifier = Modifier.semantics { contentDescription = if (item.purchased) "Desmarcar ${item.name}" else "Marcar ${item.name} como comprado" },
                colors = CheckboxDefaults.colors(checkedColor = scheme.primary, uncheckedColor = scheme.onSurfaceVariant))
            Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                Text(item.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = if (item.purchased) scheme.onSurfaceVariant else scheme.onSurface,
                    textDecoration = if (item.purchased) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(quantityLabel(item), color = scheme.onSurfaceVariant, fontSize = 12.sp)
                    if (tagNames.isNotEmpty()) {
                        Text("  ·  ", color = scheme.onSurfaceVariant, fontSize = 12.sp)
                        Text(tagNames, color = scheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
                if (item.note.isNotBlank()) Text(item.note, color = scheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 5.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(item.totalCents?.let(::money) ?: "Sem preço", fontWeight = FontWeight.Medium,
                    fontSize = if (item.priceCents == null) 12.sp else 14.sp, color = if (item.priceCents == null) scheme.onSurfaceVariant else scheme.onSurface)
                Spacer(Modifier.height(6.dp))
                Glyph("arrow", color = scheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
private fun ItemEditor(item: ShoppingItem?, tags: List<ShoppingList>, selected: String?, onDismiss: () -> Unit,
    onCreateTag: (String) -> ShoppingList?, onDeleteTag: (String) -> Boolean,
    onSave: (ShoppingItem) -> Unit, onDelete: () -> Unit) {
    var name by rememberSaveable(item?.id) { mutableStateOf(item?.name ?: "") }
    var tagIds by rememberSaveable(item?.id) { mutableStateOf(ArrayList(item?.tagIds ?: listOfNotNull(selected))) }
    var quantity by rememberSaveable(item?.id) { mutableStateOf(item?.quantity?.toPlainString()?.replace('.', ',') ?: "1") }
    var unit by rememberSaveable(item?.id) { mutableStateOf(item?.unit ?: "un") }
    var price by rememberSaveable(item?.id) { mutableStateOf(item?.priceCents?.let { BigDecimal.valueOf(it, 2).toPlainString().replace('.', ',') } ?: "") }
    var note by rememberSaveable(item?.id) { mutableStateOf(item?.note ?: "") }
    var link by rememberSaveable(item?.id) { mutableStateOf(item?.link ?: "") }
    var attempted by rememberSaveable { mutableStateOf(false) }
    var showNewTag by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val validQuantity = parseQuantity(quantity)
    val validPrice = if (price.isBlank()) null else parsePrice(price)
    val nameError = attempted && name.isBlank()
    val quantityError = attempted && validQuantity == null
    val priceError = attempted && price.isNotBlank() && validPrice == null
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = scheme.background,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetGesturesEnabled = false,
        dragHandle = null,
    ) {
        Box(Modifier.fillMaxWidth().padding(end = 12.dp), contentAlignment = Alignment.CenterEnd) {
            IconButton(onClick = onDismiss, modifier = Modifier.semantics { contentDescription = "Fechar formulário" }) {
                Glyph("close")
            }
        }
        // The sheet already handles the keyboard insets around the scrollable form.
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (item == null) "O que você quer comprar?" else "Os detalhes fazem diferença.",
                fontFamily = FontFamily.Serif, fontSize = 27.sp, color = scheme.onSurface)
            Text("Só o nome é obrigatório.", color = scheme.onSurfaceVariant, fontSize = 13.sp)
            OutlinedTextField(value = name, onValueChange = { if (it.length <= 120) name = it }, label = { Text("Nome do item") },
                modifier = Modifier.fillMaxWidth(), singleLine = true, isError = nameError,
                supportingText = if (nameError) ({ Text("Dê um nome ao item.") }) else null, shape = RoundedCornerShape(14.dp))
            Text("tags?", color = scheme.onSurfaceVariant, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                if (tags.isNotEmpty()) {
                    Row(Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TagPickerChips(tags, isSelected = { it in tagIds }, onSelect = { id ->
                            tagIds = ArrayList(tagIds).apply {
                                if (id in this) remove(id) else add(id)
                            }
                        }, onDelete = { id ->
                            onDeleteTag(id).also { deleted ->
                                if (deleted) tagIds = ArrayList(tagIds - id)
                            }
                        })
                    }
                }
                OutlinedIconButton(
                    onClick = { showNewTag = true },
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Glyph("plus", modifier = Modifier.semantics { contentDescription = "Adicionar tag" })
                }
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
                    val liveTagIds = tags.mapTo(mutableSetOf()) { it.id }
                    onSave(ShoppingItem(id = item?.id ?: UUID.randomUUID().toString(), tagIds = tagIds intersect liveTagIds, name = name.trim(),
                        quantity = validQuantity, unit = unit.trim(), priceCents = validPrice, note = note.trim(),
                        link = link.trim(), purchased = item?.purchased ?: false))
                }
            }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) {
                Text(if (item == null) "Salvar item" else "Salvar alterações", fontWeight = FontWeight.SemiBold)
            }
            if (item != null) TextButton(onClick = { confirmDelete = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Excluir item", color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (showNewTag) NewTagDialog(tags, onDismiss = { showNewTag = false }, onSave = { tagName ->
        onCreateTag(tagName)?.let { tag ->
            tagIds = ArrayList(tagIds + tag.id)
            showNewTag = false
        }
    })
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false },
        title = { Text("Excluir ${item?.name}?") }, text = { Text("O item será removido das suas compras.") },
        confirmButton = { TextButton(onClick = onDelete) { Text("Excluir") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } })
}

@Composable
private fun NewTagDialog(tags: List<ShoppingList>, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val duplicate = tags.any { it.name.equals(name.trim(), ignoreCase = true) }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text("Nova tag", fontFamily = FontFamily.Serif) },
        text = { OutlinedTextField(value = name, onValueChange = { if (it.length <= 40) name = it },
            label = { Text("Nome da tag") }, placeholder = { Text("Viagem, presentes, oficina…") },
            singleLine = true, isError = duplicate,
            supportingText = if (duplicate) ({ Text("Já existe uma tag com esse nome.") }) else null) },
        confirmButton = { TextButton(enabled = name.isNotBlank() && !duplicate, onClick = { onSave(name.trim()) }) { Text("Criar tag") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } })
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
                "settings" -> {
                    drawCircle(ink, radius = 7f, center = Offset(12f, 12f), style = stroke)
                    drawCircle(ink, radius = 2.7f, center = Offset(12f, 12f), style = stroke)
                    repeat(8) { index ->
                        rotate(index * 45f, pivot = Offset(12f, 12f)) {
                            drawLine(ink, Offset(12f, 2.4f), Offset(12f, 5f), strokeWidth = 3.2f)
                        }
                    }
                }
                "lists" -> { drawRoundRect(ink, Offset(4f, 3f), Size(16f, 18f), CornerRadius(3f), style = stroke); line(8f, 8f, 16f, 8f); line(8f, 12f, 16f, 12f); line(8f, 16f, 13f, 16f) }
                "bag" -> {
                    drawRoundRect(ink, Offset(4f, 7f), Size(16f, 14f), CornerRadius(2f), style = stroke)
                    drawPath(Path().apply { moveTo(8f, 9f); lineTo(8f, 6f); cubicTo(8f, 0f, 16f, 0f, 16f, 6f); lineTo(16f, 9f) }, ink, style = stroke)
                }
            }
        }
    }
}

@Composable
private fun BagIllustration(modifier: Modifier, body: Color, accent: Color) {
    val shadow = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    Canvas(modifier) {
        val scale = size.minDimension / 84f
        withTransform({ scale(scale, scale, pivot = Offset.Zero); rotate(9f, Offset(42f, 42f)) }) {
            drawCircle(shadow, 35f, Offset(44f, 46f))
            drawPath(Path().apply { moveTo(19f, 28f); lineTo(65f, 28f); lineTo(70f, 74f); lineTo(14f, 74f); close() }, body)
            drawPath(Path().apply { moveTo(30f, 31f); lineTo(30f, 21f); cubicTo(30f, 4f, 54f, 4f, 54f, 21f); lineTo(54f, 31f) }, body, style = Stroke(4f, cap = StrokeCap.Round))
            drawPath(Path().apply { moveTo(29f, 49f); lineTo(39f, 59f); lineTo(56f, 40f) }, accent, style = Stroke(4f, cap = StrokeCap.Round))
        }
    }
}
