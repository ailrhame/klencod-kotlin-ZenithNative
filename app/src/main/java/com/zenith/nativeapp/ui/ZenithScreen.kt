package com.zenith.nativeapp.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import coil.compose.rememberAsyncImagePainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.nativeapp.data.MessageEntity
import com.zenith.nativeapp.ui.theme.AccentColors
import com.zenith.nativeapp.ui.theme.ZenithPalettes
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenithApp(
    viewModel: ZenithViewModel,
    onImportFile: () -> Unit,
    onExportBackup: () -> Unit,
    onPickBackground: () -> Unit,
    onVoiceInput: () -> Unit,
    onSpeak: (String) -> Unit,
    onReminder: () -> Unit,
    onAutoDelete: () -> Unit,
    onExportUnanswered: () -> Unit,
    onExportStats: () -> Unit,
    onExportCard: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val palette = ZenithPalettes[state.theme] ?: ZenithPalettes.getValue("night")
    val accent = AccentColors[state.accent] ?: palette.primary
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    var calculatorExpression by remember { mutableStateOf("") }
    var calculatorResult by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var searchVisible by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var fontMenu by remember { mutableStateOf(false) }
    var showClearChatConfirm by remember { mutableStateOf(false) }

    if (state.onboarding) {
        OnboardingScreen(palette, accent, viewModel::finishOnboarding)
        return
    }
    if (state.stealthMode) {
        CalculatorScreen(palette, calculatorExpression, calculatorResult,
            onExpression = { calculatorExpression = it },
            onEquals = {
                calculatorResult = runCatching { SimpleExpression.evaluate(calculatorExpression).toString() }
                    .getOrElse { "خطأ" }
            }, onExit = viewModel::toggleStealth)
        return
    }

    CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl) {
        Box(Modifier.fillMaxSize().background(palette.bg)) {
            Column(Modifier.fillMaxSize()) {
                TopBar(palette, accent, searchVisible, onSearch = { searchVisible = !searchVisible }, onMenu = { viewModel.openSheet("settings") })
                Row(
                    Modifier.fillMaxWidth().height(44.dp).background(palette.panel).horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatChip("★ ${state.xp} XP", palette, palette.accent)
                    StatChip("◈ ${if (state.unlimitedCoins) "∞" else state.coins}", palette, palette.warning)
                    StatChip("♛ LEVEL ${state.level}", palette, palette.secondary)
                    StatChip("❔ ${state.stats.totalQuestions}", palette, palette.textDim)
                }
                if (searchVisible) {
                    OutlinedTextField(
                        value = search, onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        placeholder = { Text("ابحث في المحادثة...", color = palette.textDim) },
                        singleLine = true, trailingIcon = { IconButton(onClick = { search = ""; searchVisible = false }) { Icon(Icons.Default.Close, null) } }
                    )
                }
                if (state.pinned.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.pinned.forEach { message ->
                            AssistChip(onClick = { search = message.text.take(30); searchVisible = true }, label = { Text("📌 ${message.text.take(24)}") })
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    CharacterAvatar(index = state.characterIndex, palette = palette, modifier = Modifier.size(56.dp).clickable { viewModel.openSheet("character") })
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${state.characterName} ✦", color = palette.text, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        Text(if (state.typing) "يكتب الآن..." else "متصل الآن", color = palette.textDim, fontSize = 11.sp)
                    }
                    if (state.nrsEnabled) {
                        NrsShape(state.nrsIndex, palette, Modifier.size(42.dp).clickable { viewModel.nextNrs() })
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth().background(palette.bg)) {
                    state.backgroundUri?.let { uri ->
                        Image(painter = rememberAsyncImagePainter(uri), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop, alpha = .24f)
                    }
                    LazyColumn(
                    modifier = Modifier.fillMaxSize().background(Color.Transparent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val visibleMessages = state.messages.filter { search.isBlank() || it.text.contains(search, true) }
                    items(visibleMessages, key = { it.id }) { message ->
                        AnimatedVisibility(
                            visible = true,
                            enter = when (state.animation) {
                                "slideIn" -> androidx.compose.animation.slideInVertically(initialOffsetY = { it / 3 }) + androidx.compose.animation.fadeIn()
                                "popIn" -> androidx.compose.animation.scaleIn(initialScale = .82f) + androidx.compose.animation.fadeIn()
                                "bounceIn" -> androidx.compose.animation.scaleIn(initialScale = .65f, animationSpec = androidx.compose.animation.core.spring(dampingRatio = .55f)) + androidx.compose.animation.fadeIn()
                                else -> androidx.compose.animation.fadeIn()
                            }
                        ) {
                        MessageBubble(
                            message = message, palette = palette, accent = accent,
                            reverse = state.reverseAlignment, radius = when (state.bubble) { "round" -> 30; "soft" -> 12; "square" -> 6; else -> 20 },
                            fontSize = when (state.fontSize) { "xs" -> 12; "small" -> 13; "large" -> 17; "xl" -> 19; else -> 15 },
                            fontWeight = state.fontWeight.toIntOrNull()?.coerceIn(400, 900) ?: 700,
                            lineHeight = state.lineHeight.toFloatOrNull() ?: 1.55f, fontId = state.font,
                            selected = message.id in selectedIds,
                            onLongClick = { selectedIds = if (message.id in selectedIds) selectedIds - message.id else selectedIds + message.id },
                            onPin = { viewModel.pin(message) },
                            onLike = { viewModel.feedback(message, true) },
                            onDislike = { viewModel.feedback(message, false) },
                            onTranslate = {
                                scope.launch {
                                    viewModel.toast("جاري الترجمة...")
                                    runCatching { viewModel.translate(message.text) }
                                        .onSuccess { viewModel.postBotMessage("🌐 EN: $it") }
                                        .onFailure { viewModel.toast("فشلت الترجمة: ${it.message}") }
                                }
                            }, onSpeak = { onSpeak(message.text) }
                        )
                        }
                    }
                    if (state.typing) item { TypingBubble(palette) }
                    }
                }
                if (selectedIds.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().background(palette.surface).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${selectedIds.size} محددة", color = palette.text, modifier = Modifier.weight(1f))
                        TextButton(onClick = { selectedIds.forEach(viewModel::deleteMessage); selectedIds = emptySet() }) { Text("حذف", color = palette.danger) }
                        TextButton(onClick = { selectedIds = emptySet() }) { Text("إلغاء") }
                    }
                }
                Composer(
                    draft = draft, palette = palette, accent = accent,
                    onDraft = { draft = it }, onSend = { viewModel.sendMessage(draft); draft = "" },
                    onEmoji = { viewModel.openSheet("emoji") }, onMic = onVoiceInput
                )
            }
            FloatingQuickMenu(palette, onClear = { showClearChatConfirm = true }, onRandomTheme = {
                viewModel.applyTheme(listOf("night", "day", "midnight", "forest", "sunset", "ocean", "mono", "sakura", "cyberpunk", "coffee").filter { it != state.theme }.random())
            }, onStats = { viewModel.openSheet("stats") }, onSave = viewModel::saveConversationAsKnowledge)
            if (state.weather != "off") WeatherOverlay(state.weather, palette)
            state.toast?.let { ToastPill(it, palette) }
        }
        if (showClearChatConfirm) {
            AlertDialog(
                onDismissRequest = { showClearChatConfirm = false },
                title = { Text("مسح المحادثة؟") },
                text = { Text("سيتم حذف جميع الرسائل. قاعدة المعرفة والإعدادات ستبقى محفوظة.") },
                confirmButton = { TextButton(onClick = { showClearChatConfirm = false; viewModel.clearChat() }) { Text("مسح", color = palette.danger) } },
                dismissButton = { TextButton(onClick = { showClearChatConfirm = false }) { Text("إلغاء") } }
            )
        }

        if (state.sheet != null) {
            ModalBottomSheet(
                onDismissRequest = { viewModel.openSheet(null) },
                containerColor = palette.surface,
                contentColor = palette.text,
                dragHandle = { BottomSheetDefaults.DragHandle(color = palette.textMuted) }
            ) {
                SettingsSheet(
                    page = state.sheet ?: "settings", state = state, palette = palette, accent = accent,
                    viewModel = viewModel, onImport = onImportFile, onExport = onExportBackup,
                    onBackground = onPickBackground, onReminder = onReminder, onAutoDelete = onAutoDelete,
                    onExportUnanswered = onExportUnanswered, onExportStats = onExportStats, onExportCard = onExportCard,
                    onClose = { viewModel.openSheet(null) }
                )
            }
        }
    }
}

@Composable
private fun TopBar(p: com.zenith.nativeapp.ui.theme.ZenithPalette, accent: Color, search: Boolean, onSearch: () -> Unit, onMenu: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(56.dp).background(p.panel).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(p.secondary, accent))), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Star, null, tint = Color.White)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text("ZENITH", color = p.text, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(p.success))
                Spacer(Modifier.width(5.dp)); Text("متصل الآن", color = p.textDim, fontSize = 11.sp)
            }
        }
        IconButton(onClick = onSearch) { Icon(Icons.Default.Search, "بحث", tint = p.text) }
        IconButton(onClick = onMenu) { Icon(Icons.Default.MoreVert, "القائمة", tint = p.text) }
    }
}

@Composable
private fun StatChip(text: String, p: com.zenith.nativeapp.ui.theme.ZenithPalette, tint: Color) {
    Surface(color = p.surface.copy(alpha = .85f), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, p.textMuted.copy(alpha = .2f))) {
        Text(text, Modifier.padding(horizontal = 11.dp, vertical = 5.dp), color = tint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Composer(draft: String, palette: com.zenith.nativeapp.ui.theme.ZenithPalette, accent: Color, onDraft: (String) -> Unit, onSend: () -> Unit, onEmoji: () -> Unit, onMic: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(palette.panel).padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(palette.inputBgCompat()).padding(start = 12.dp, end = 4.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.Bottom) {
            BasicTextField(
                value = draft, onValueChange = onDraft, modifier = Modifier.weight(1f).heightIn(min = 38.dp, max = 120.dp).padding(vertical = 9.dp),
                textStyle = androidx.compose.ui.text.TextStyle(color = palette.text, fontSize = 15.sp, lineHeight = 22.sp),
                cursorBrush = Brush.verticalGradient(listOf(accent, accent)),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (draft.isNotBlank()) onSend() }),
                decorationBox = { inner -> Box { if (draft.isEmpty()) Text("اكتب رسالتك...", color = palette.textDim, fontSize = 14.sp); inner() } }
            )
            IconButton(onClick = onEmoji) { Icon(Icons.Default.EmojiEmotions, "إيموجي", tint = palette.textDim) }
            IconButton(onClick = onMic) { Icon(Icons.Default.Mic, "إملاء صوتي", tint = palette.textDim) }
        }
        Box(Modifier.size(46.dp).clip(CircleShape).background(Brush.linearGradient(listOf(palette.secondary, accent))).clickable { if (draft.isNotBlank()) onSend() }, contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Send, "إرسال", tint = Color.White)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: MessageEntity, palette: com.zenith.nativeapp.ui.theme.ZenithPalette, accent: Color,
    reverse: Boolean, radius: Int, fontSize: Int, fontWeight: Int, lineHeight: Float, fontId: String,
    selected: Boolean, onLongClick: () -> Unit, onPin: () -> Unit, onLike: () -> Unit,
    onDislike: () -> Unit, onTranslate: () -> Unit, onSpeak: () -> Unit
) {
    val user = message.sender == "user"
    val userOnRight = !reverse
    val align = if (user == userOnRight) Alignment.CenterEnd else Alignment.CenterStart
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (align == Alignment.CenterEnd) Alignment.End else Alignment.Start) {
        Column(
            Modifier.fillMaxWidth(.85f).shadow(if (selected) 5.dp else 2.dp, RoundedCornerShape(radius.dp))
                .clip(RoundedCornerShape(topStart = radius.dp, topEnd = radius.dp, bottomStart = if (user) 6.dp else radius.dp, bottomEnd = if (user) radius.dp else 6.dp))
                .background(if (user) Brush.linearGradient(listOf(palette.secondary, accent)) else Brush.linearGradient(listOf(palette.botBubble, palette.botBubble)))
                .combinedClickable(onClick = {}, onLongClick = onLongClick)
                .then(if (selected) Modifier.background(palette.warning.copy(alpha = .12f)) else Modifier)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(message.text, color = if (user) palette.userText else palette.text, fontSize = fontSize.sp,
                fontWeight = FontWeight(fontWeight), lineHeight = (fontSize * lineHeight).sp,
                fontFamily = when (fontId) { "amiri" -> FontFamily.Serif; "jetbrains" -> FontFamily.Monospace; else -> FontFamily.SansSerif })
            Spacer(Modifier.height(5.dp))
            Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp)), color = if (user) Color.White.copy(alpha = .72f) else palette.textMuted, fontSize = 10.sp)
        }
        if (!user) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onLike, modifier = Modifier.size(30.dp)) { Icon(Icons.Default.ThumbUp, null, tint = palette.textDim, modifier = Modifier.size(15.dp)) }
                IconButton(onClick = onDislike, modifier = Modifier.size(30.dp)) { Icon(Icons.Default.ThumbDown, null, tint = palette.textDim, modifier = Modifier.size(15.dp)) }
                IconButton(onClick = onPin, modifier = Modifier.size(30.dp)) { Icon(if (message.pinned) Icons.Default.PushPin else Icons.Default.PushPin, null, tint = if (message.pinned) palette.warning else palette.textDim, modifier = Modifier.size(15.dp)) }
                IconButton(onClick = onTranslate, modifier = Modifier.size(30.dp)) { Icon(Icons.Default.Translate, null, tint = palette.textDim, modifier = Modifier.size(15.dp)) }
                IconButton(onClick = onSpeak, modifier = Modifier.size(30.dp)) { Icon(Icons.Default.VolumeUp, null, tint = palette.textDim, modifier = Modifier.size(15.dp)) }
            }
        }
    }
}

@Composable
private fun TypingBubble(p: com.zenith.nativeapp.ui.theme.ZenithPalette) {
    Surface(color = p.botBubble, shape = RoundedCornerShape(18.dp)) { Text("●  ●  ●", Modifier.padding(horizontal = 18.dp, vertical = 12.dp), color = p.textDim, fontSize = 12.sp) }
}

@Composable
private fun CharacterAvatar(index: Int, palette: com.zenith.nativeapp.ui.theme.ZenithPalette, modifier: Modifier = Modifier) {
    val hairColors = listOf(0xFF8B3A5F, 0xFF333333, 0xFF6B4423, 0xFFE6B800, 0xFFFF4D4D, 0xFF4D79FF, 0xFFD96B8C, 0xFFCC99FF, 0xFF99CCFF, 0xFFFFB3B3, 0xFF1A1A1A, 0xFFB76E92)
    val skinColors = listOf(0xFFFFE4EC, 0xFFFCD5CE, 0xFFF3C4B3, 0xFFE6B999, 0xFFD4A373, 0xFFFFD1DC, 0xFFFFB3B3)
    val hair = Color(hairColors[(index * 7 + 3) % hairColors.size])
    val skin = Color(skinColors[(index * 5 + 1) % skinColors.size])
    Box(modifier.clip(CircleShape).background(Brush.linearGradient(listOf(palette.secondary, palette.primary))).padding(4.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(skin), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth(.78f).height(16.dp).clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(hair))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFF252238)))
                    Box(Modifier.size(5.dp).clip(CircleShape).background(Color(0xFF252238)))
                }
                Spacer(Modifier.height(4.dp)); Box(Modifier.width(10.dp).height(3.dp).clip(CircleShape).background(Color(0xFFB95E78)))
            }
        }
    }
}

@Composable
private fun NrsShape(index: Int, p: com.zenith.nativeapp.ui.theme.ZenithPalette, modifier: Modifier = Modifier) {
    val glyph = listOf("✦", "◇", "◈", "✧", "⬡", "❖", "✺", "⌘")[index % 8]
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(p.surface), contentAlignment = Alignment.Center) {
        Text(glyph, color = p.warning, fontSize = 28.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun FloatingQuickMenu(p: com.zenith.nativeapp.ui.theme.ZenithPalette, onClear: () -> Unit, onRandomTheme: () -> Unit, onStats: () -> Unit, onSave: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(start = 16.dp, bottom = 82.dp), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.Bottom) {
        AnimatedVisibility(expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                QuickAction("مسح المحادثة", p, onClear)
                QuickAction("ثيم عشوائي", p, onRandomTheme)
                QuickAction("حفظ المحادثة", p, onSave)
                QuickAction("الإحصائيات", p, onStats)
            }
        }
        FloatingActionButton(onClick = { expanded = !expanded }, containerColor = p.primary, contentColor = Color.White, modifier = Modifier.size(48.dp)) {
            Icon(if (expanded) Icons.Default.Close else Icons.Default.Add, null)
        }
    }
}

@Composable
private fun QuickAction(label: String, p: com.zenith.nativeapp.ui.theme.ZenithPalette, onClick: () -> Unit) {
    Surface(onClick = onClick, color = p.surface, shape = RoundedCornerShape(20.dp), shadowElevation = 5.dp) {
        Text(label, Modifier.padding(horizontal = 14.dp, vertical = 9.dp), color = p.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ToastPill(message: String, p: com.zenith.nativeapp.ui.theme.ZenithPalette) {
    Box(Modifier.fillMaxSize().padding(bottom = 105.dp), contentAlignment = Alignment.BottomCenter) {
        Surface(color = p.surface, shape = RoundedCornerShape(30.dp), border = BorderStroke(1.dp, p.textMuted.copy(alpha = .25f)), shadowElevation = 8.dp) {
            Text(message, Modifier.padding(horizontal = 20.dp, vertical = 11.dp), color = p.text, fontSize = 13.sp)
        }
    }
}

@Composable
private fun WeatherOverlay(type: String, p: com.zenith.nativeapp.ui.theme.ZenithPalette) {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "weather")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(if (type == "rain") 650 else 4200, easing = androidx.compose.animation.core.LinearEasing)
        ), label = "weather-phase"
    )
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        when (type) {
            "rain" -> repeat(55) { i ->
                val x = (i * 73f) % size.width
                val y = ((i * 137f + phase * size.height * 1.7f) % size.height)
                drawLine(Color(0x668FCBFF), Offset(x, y), Offset(x - 5f, y + 20f), 1.2f)
            }
            "snow" -> repeat(34) { i ->
                val x = (i * 97f) % size.width
                val y = ((i * 151f + phase * size.height) % size.height)
                drawCircle(Color.White.copy(alpha = .55f), radius = if (i % 3 == 0) 2.4f else 1.5f, center = Offset(x, y))
            }
            "stars" -> repeat(45) { i ->
                val x = (i * 83f) % size.width
                val y = (i * 127f) % size.height
                val alpha = .18f + ((i % 5) / 6f) * (.4f + phase * .25f)
                drawCircle(Color.White.copy(alpha = alpha.coerceIn(.1f, .75f)), radius = if (i % 7 == 0) 2.2f else 1.1f, center = Offset(x, y))
            }
            "leaves" -> repeat(20) { i ->
                val x = (i * 119f + phase * 34f) % size.width
                val y = ((i * 173f + phase * size.height) % size.height)
                drawCircle(if (i % 2 == 0) Color(0x88D98A3A) else Color(0x8895B85B), radius = 3.5f, center = Offset(x, y))
            }
        }
    }
}

@Composable
private fun OnboardingScreen(p: com.zenith.nativeapp.ui.theme.ZenithPalette, accent: Color, onStart: () -> Unit) {
    Column(Modifier.fillMaxSize().background(p.bg).padding(horizontal = 24.dp, vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(24.dp))
        Box(Modifier.size(88.dp).clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(p.secondary, accent))), contentAlignment = Alignment.Center) { Icon(Icons.Default.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(42.dp)) }
        Spacer(Modifier.height(18.dp))
        Text("ZENITH v4", color = p.text, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        Text("رفيقك الذكي في المحادثة", color = p.textDim, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(30.dp))
        listOf("ذاكرة محلية تتعلم من ملفاتك", "شخصيات وثيمات قابلة للتخصيص", "محادثة صوتية وتصدير نسخ احتياطية").forEachIndexed { i, label ->
            Surface(color = p.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, p.textMuted.copy(alpha = .15f)), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(listOf(Icons.Default.Psychology, Icons.Default.Palette, Icons.Default.CloudDownload)[i], null, tint = accent)
                    Spacer(Modifier.width(12.dp)); Text(label, color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = accent)) { Text("ابدأ الآن", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) }
    }
}

@Composable
private fun SettingsSheet(
    page: String, state: ZenithUiState, palette: com.zenith.nativeapp.ui.theme.ZenithPalette, accent: Color,
    viewModel: ZenithViewModel, onImport: () -> Unit, onExport: () -> Unit, onBackground: () -> Unit,
    onReminder: () -> Unit, onAutoDelete: () -> Unit,
    onExportUnanswered: () -> Unit, onExportStats: () -> Unit, onExportCard: () -> Unit, onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var charName by remember(state.characterName) { mutableStateOf(state.characterName) }
    var charAge by remember(state.characterAge) { mutableStateOf(state.characterAge.toString()) }
    var destructiveAction by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().heightIn(max = 680.dp).padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(when (page) {
                "settings" -> "الإعدادات"; "appearance" -> "الثيمات والمظهر"; "fonts" -> "الخطوط والأحجام"; "accent" -> "اللون المميز";
                "character" -> "اختر شخصيتك"; "nrs" -> "أشكال NRS"; "stats" -> "الإحصائيات"; "general" -> "إعدادات عامة";
                "memory" -> "الذاكرة والملفات"; "tools" -> "أدوات متقدمة"; "emoji" -> "الإيموجي"; else -> "الإعدادات"
            }, Modifier.weight(1f), color = palette.text, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, null, tint = palette.textDim) }
        }
        androidx.compose.foundation.lazy.LazyColumn(contentPadding = PaddingValues(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (page) {
                "settings" -> {
                    val entries = listOf("المظهر والثيمات" to "appearance", "الخطوط والأحجام" to "fonts", "اللون المميز" to "accent", "اختيار الشخصية (50)" to "character", "أشكال NRS" to "nrs", "الإحصائيات" to "stats", "إعدادات عامة" to "general", "الذاكرة والملفات" to "memory", "أدوات متقدمة" to "tools")
                    items(entries) { (label, target) -> SettingRow(label, palette) { viewModel.openSheet(target) } }
                }
                "appearance" -> {
                    item { Text("الثيمات العشرة", color = palette.textDim, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    item {
                        val themes = listOf("night" to "ليلي", "day" to "نهاري", "midnight" to "منتصف الليل", "forest" to "غابة", "sunset" to "غروب", "ocean" to "محيط", "mono" to "أحادي", "sakura" to "ساكورا", "cyberpunk" to "سايبربانك", "coffee" to "قهوة")
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            themes.chunked(2).forEach { pair -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { (id, label) ->
                                    val color = ZenithPalettes.getValue(id).primary
                                    Surface(onClick = { viewModel.applyTheme(id) }, modifier = Modifier.weight(1f), color = ZenithPalettes.getValue(id).surface, shape = RoundedCornerShape(14.dp), border = BorderStroke(if (state.theme == id) 2.dp else 1.dp, if (state.theme == id) accent else palette.textMuted.copy(alpha = .2f))) {
                                        Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(14.dp).clip(CircleShape).background(color)); Spacer(Modifier.width(8.dp)); Text(label, color = ZenithPalettes.getValue(id).text, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            } }
                        }
                    }
                    item { Text("شكل الفقاعة", color = palette.textDim, fontSize = 12.sp) }
                    item { ChoiceRow(listOf("round" to "دائري", "normal" to "عادي", "soft" to "ناعم", "square" to "مربع"), state.bubble, palette, viewModel::setBubble) }
                    item { SettingRow("عكس جهة الرسائل", palette, "↔") { viewModel.toggleAlignment() } }
                    item { SettingRow("خلفية مخصصة للمحادثة", palette, "▧", onBackground) }
                    item { SettingRow("إزالة الخلفية المخصصة", palette, "⌫") { viewModel.clearBackground() } }
                }
                "fonts" -> {
                    item { Text("الخطوط", color = palette.textDim, fontSize = 12.sp) }
                    item { ChoiceGrid(listOf("cairo" to "Cairo", "tajawal" to "Tajawal", "almarai" to "Almarai", "amiri" to "Amiri", "reemkufi" to "Reem Kufi", "plexar" to "IBM Plex", "notokufi" to "Noto Kufi", "jetbrains" to "JetBrains"), state.font, palette, viewModel::applyFont, 2) }
                    item { Text("حجم الخط", color = palette.textDim, fontSize = 12.sp) }
                    item { ChoiceRow(listOf("xs" to "XS", "small" to "صغير", "medium" to "متوسط", "large" to "كبير", "xl" to "XL"), state.fontSize, palette, viewModel::setFontSize) }
                    item { Text("وزن الخط", color = palette.textDim, fontSize = 12.sp) }
                    item { ChoiceRow(listOf("400" to "400", "600" to "600", "700" to "700", "800" to "800"), state.fontWeight, palette, viewModel::setFontWeight) }
                    item { Text("تباعد الأسطر", color = palette.textDim, fontSize = 12.sp) }
                    item { ChoiceRow(listOf("1.3" to "1.3", "1.45" to "1.45", "1.55" to "1.55", "1.7" to "1.7", "1.9" to "1.9"), state.lineHeight, palette, viewModel::setLineHeight) }
                    item { ChoiceRow(listOf("fadeInMsg" to "تلاشي", "slideIn" to "انزلاق", "popIn" to "نبضة", "bounceIn" to "ارتداد"), state.animation, palette, viewModel::setAnimation) }
                }
                "accent" -> item { ChoiceGrid(listOf("default" to "افتراضي", "purple" to "بنفسجي", "pink" to "وردي", "blue" to "أزرق", "cyan" to "سماوي", "green" to "أخضر", "lime" to "ليموني", "yellow" to "أصفر", "orange" to "برتقالي", "red" to "أحمر", "magenta" to "ماجنتا", "white" to "أبيض"), state.accent, palette, viewModel::applyAccent, 3) }
                "character" -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        (0 until 50).chunked(4).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { index ->
                                Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(palette.surface).clickable { viewModel.setCharacter(index) }.then(if (state.characterIndex == index) Modifier.background(accent.copy(alpha = .15f)) else Modifier), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) { CharacterAvatar(index, palette, Modifier.size(48.dp)); Text("${index + 1}", color = palette.textDim, fontSize = 10.sp) }
                                }
                            }
                        } }
                    }
                }
                "nrs" -> {
                    item { SettingRow(if (state.nrsEnabled) "إيقاف NRS" else "تفعيل NRS", palette) { viewModel.toggleNrs() } }
                    item { SettingRow("الشكل التالي", palette) { viewModel.nextNrs() } }
                    item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { (0 until 8).chunked(4).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { i -> NrsShape(i, palette, Modifier.weight(1f).height(66.dp).clickable { viewModel.selectNrs(i) }.then(if (state.nrsIndex == i) Modifier.background(palette.warning.copy(alpha = .12f)) else Modifier)) } } } } }
                    item { Text(if (state.nrsEnabled) "NRS: مفعّل" else "NRS: غير مفعّل", color = palette.textDim, fontSize = 12.sp) }
                }
                "stats" -> {
                    item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatCard("${state.stats.totalLikes}", "👍 إعجاب", palette, Modifier.weight(1f))
                        StatCard("${state.stats.totalDislikes}", "👎 عدم إعجاب", palette, Modifier.weight(1f))
                    } }
                    item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatCard("${state.stats.totalQuestions}", "أسئلة", palette, Modifier.weight(1f))
                        StatCard("${state.knowledge.size}", "في الذاكرة", palette, Modifier.weight(1f))
                    } }
                    item { StatCard("${state.unanswered.size}", "أسئلة بلا جواب", palette, Modifier.fillMaxWidth()) }
                    item { SettingRow("تصدير الإحصائيات", palette, onClick = onExportStats) }
                }
                "general" -> {
                    item { Text("اسم الشخصية", color = palette.textDim, fontSize = 12.sp) }
                    item { OutlinedTextField(charName, { charName = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("الاسم") }) }
                    item { Button(onClick = { viewModel.setCharacterName(charName) }, modifier = Modifier.fillMaxWidth()) { Text("حفظ الاسم") } }
                    item { Text("العمر", color = palette.textDim, fontSize = 12.sp) }
                    item { OutlinedTextField(charAge, { charAge = it.filter(Char::isDigit).take(3) }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("العمر") }) }
                    item { Button(onClick = { viewModel.setCharacterAge(charAge.toIntOrNull() ?: 18) }, modifier = Modifier.fillMaxWidth()) { Text("حفظ العمر") } }
                    item { Text("الأجواء", color = palette.textDim, fontSize = 12.sp) }
                    item { ChoiceGrid(listOf("off" to "إيقاف", "rain" to "مطر", "snow" to "ثلج", "stars" to "نجوم", "leaves" to "خريف"), state.weather, palette, viewModel::setWeather, 3) }
                    item { SettingRow("وضع التخفي (آلة حاسبة)", palette) { viewModel.toggleStealth() } }
                    item { SettingRow("ضبط تذكير", palette, onClick = onReminder) }
                    item { SettingRow("حذف تلقائي للمحادثة", palette, onClick = onAutoDelete) }
                }
                "memory" -> {
                    item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { StatCard("${state.knowledge.size}", "سؤال/جواب", palette, Modifier.weight(1f)); StatCard("${state.knowledge.map { it.source }.distinct().size}", "مصادر", palette, Modifier.weight(1f)) } }
                    item { SettingRow("استيراد ملف TXT أو PDF", palette, onClick = onImport) }
                    item { SettingRow("تصدير نسخة احتياطية", palette, onClick = onExport) }
                    item { SettingRow("تصدير الأسئلة بلا جواب", palette, onClick = onExportUnanswered) }
                    item { SettingRow("مسح سجل الأسئلة بلا جواب", palette) { destructiveAction = "unanswered" } }
                    item { SettingRow("مسح الذاكرة الحالية", palette) { destructiveAction = "memory" } }
                }
                "tools" -> {
                    item { SettingRow("حفظ المحادثة كذكرى", palette) { viewModel.saveConversationAsKnowledge() } }
                    item { SettingRow("تصدير بطاقة الشخصية (PNG)", palette, onClick = onExportCard) }
                    item { SettingRow("نسخة احتياطية كاملة", palette, onClick = onExport) }
                    item { SettingRow("استيراد نسخة احتياطية", palette, onClick = onImport) }
                    item { SettingRow("لعبة أسئلة", palette) { viewModel.startGame("quiz") } }
                    item { SettingRow("تخمين الشخصية", palette) { viewModel.startGame("guess") } }
                    item { SettingRow("تحدي السرعة", palette) { viewModel.startSpeedChallenge() } }
                    item { SettingRow("إعادة ضبط المحادثة", palette) { viewModel.clearChat() } }
                    item { SettingRow("إعادة ضبط التطبيق بالكامل", palette) { destructiveAction = "reset" } }
                }
                "emoji" -> item {
                    val emojis = listOf("😀","😃","😄","😁","😆","😂","🤣","😊","😍","🥰","😘","😎","🤔","😴","😭","😡","👍","👎","❤️","💜","🔥","✨","🌸","🌹","🌙","⭐","🎉","🎮","🤖","🦊","🖤","💖","🙏","👏","💪","☕","🍀","🌈","⚡","💯")
                    Column { emojis.chunked(8).forEach { row -> Row { row.forEach { emoji -> Text(emoji, Modifier.weight(1f).clickable { viewModel.sendMessage(emoji) }.padding(7.dp), fontSize = 25.sp, textAlign = TextAlign.Center) } } } }
                }
                else -> item { Text("", color = palette.text) }
            }
        }
        destructiveAction?.let { action ->
            val title = when (action) { "memory" -> "مسح الذاكرة؟"; "unanswered" -> "مسح سجل الأسئلة؟"; else -> "إعادة ضبط التطبيق بالكامل؟" }
            val detail = when (action) { "memory" -> "سيتم حذف جميع الأسئلة والأجوبة المستوردة والمتعلمة."; "unanswered" -> "سيتم حذف سجل الأسئلة التي لم تجد إجابة."; else -> "سيتم حذف المحادثة وقاعدة المعرفة والإعدادات نهائياً." }
            AlertDialog(
                onDismissRequest = { destructiveAction = null },
                title = { Text(title) }, text = { Text(detail) },
                confirmButton = { TextButton(onClick = {
                    when (action) { "memory" -> viewModel.clearMemory(); "unanswered" -> viewModel.clearUnanswered(); else -> viewModel.resetAll() }
                    destructiveAction = null
                }) { Text("تأكيد", color = palette.danger) } },
                dismissButton = { TextButton(onClick = { destructiveAction = null }) { Text("إلغاء") } }
            )
        }
    }
}

@Composable
private fun SettingRow(label: String, p: com.zenith.nativeapp.ui.theme.ZenithPalette, icon: String = "›", onClick: () -> Unit) {
    Surface(onClick = onClick, color = p.surface2, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, p.textMuted.copy(alpha = .13f))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(icon, color = p.primary, fontSize = 17.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.width(10.dp)); Text(label, color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold); Spacer(Modifier.weight(1f)); Icon(Icons.Default.ChevronLeft, null, tint = p.textMuted)
        }
    }
}

@Composable
private fun ChoiceRow(options: List<Pair<String, String>>, selected: String, p: com.zenith.nativeapp.ui.theme.ZenithPalette, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (id, label) -> FilterChip(selected = selected == id, onClick = { onSelect(id) }, label = { Text(label, fontSize = 11.sp) }) }
    }
}

@Composable
private fun ChoiceGrid(options: List<Pair<String, String>>, selected: String, p: com.zenith.nativeapp.ui.theme.ZenithPalette, onSelect: (String) -> Unit, columns: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        options.chunked(columns).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            row.forEach { (id, label) ->
                Surface(onClick = { onSelect(id) }, modifier = Modifier.weight(1f), color = if (selected == id) p.primary.copy(alpha = .18f) else p.surface2, shape = RoundedCornerShape(12.dp), border = BorderStroke(if (selected == id) 1.5.dp else 1.dp, if (selected == id) p.primary else p.textMuted.copy(alpha = .12f))) {
                    Text(label, Modifier.padding(vertical = 12.dp, horizontal = 4.dp), color = p.text, fontSize = 11.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                }
            }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        } }
    }
}

@Composable
private fun StatCard(value: String, label: String, p: com.zenith.nativeapp.ui.theme.ZenithPalette, modifier: Modifier = Modifier) {
    Surface(modifier, color = p.surface2, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, p.textMuted.copy(alpha = .12f))) {
        Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(value, color = p.primary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold); Text(label, color = p.textDim, fontSize = 11.sp) }
    }
}

@Composable
private fun CalculatorScreen(p: com.zenith.nativeapp.ui.theme.ZenithPalette, expression: String, result: String, onExpression: (String) -> Unit, onEquals: () -> Unit, onExit: () -> Unit) {
    Column(Modifier.fillMaxSize().background(p.bg).padding(20.dp), verticalArrangement = Arrangement.Bottom) {
        Text("Calculator", color = p.textDim, fontSize = 15.sp)
        Text(expression.ifBlank { "0" }, Modifier.fillMaxWidth().padding(vertical = 12.dp), color = p.text, fontSize = 34.sp, textAlign = TextAlign.End)
        Text(result, Modifier.fillMaxWidth().padding(bottom = 14.dp), color = p.primary, fontSize = 24.sp, textAlign = TextAlign.End)
        val keys = listOf("7","8","9","÷","4","5","6","×","1","2","3","−","C","0","=","+")
        keys.chunked(4).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
            row.forEach { key ->
                Button(onClick = {
                    when (key) { "C" -> { onExpression("") }; "=" -> onEquals(); else -> onExpression(expression + key.replace("×", "*").replace("÷", "/").replace("−", "-")) }
                }, modifier = Modifier.weight(1f).height(62.dp), colors = ButtonDefaults.buttonColors(containerColor = if (key in listOf("=", "+", "−", "×", "÷")) p.primary else p.surface)) { Text(key, fontSize = 22.sp) }
            }
        } }
        TextButton(onClick = onExit, modifier = Modifier.align(Alignment.End)) { Text("إغلاق", color = p.textDim) }
    }
}

private object SimpleExpression {
    fun evaluate(input: String): Double = Parser(input).parse()

    private class Parser(input: String) {
        private val source = input.replace(" ", "")
        private val tokens = Regex("\\d+(?:\\.\\d+)?|[+*/()-]").findAll(source).map { it.value }.toList()
        private var index = 0
        fun parse(): Double {
            require(tokens.joinToString("") == source && source.isNotEmpty())
            val result = expression()
            require(index == tokens.size)
            return result
        }
        private fun expression(): Double {
            var value = term()
            while (peek() == "+" || peek() == "-") {
                val operator = tokens[index++]
                val right = term()
                value = if (operator == "+") value + right else value - right
            }
            return value
        }
        private fun term(): Double {
            var value = factor()
            while (peek() == "*" || peek() == "/") {
                val operator = tokens[index++]
                val right = factor()
                value = if (operator == "*") value * right else value / right
            }
            return value
        }
        private fun factor(): Double {
            if (peek() == "-") { index++; return -factor() }
            if (peek() == "(") {
                index++
                val value = expression()
                require(peek() == ")")
                index++
                return value
            }
            return tokens.getOrNull(index++)?.toDoubleOrNull() ?: error("Invalid expression")
        }
        private fun peek(): String? = tokens.getOrNull(index)
    }
}

private fun com.zenith.nativeapp.ui.theme.ZenithPalette.inputBgCompat() = this.surface2
