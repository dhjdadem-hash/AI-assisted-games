package com.aigaming.agent

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlin.random.Random
import kotlinx.coroutines.launch

private val Bg = Color(0xFF060913)
private val Cyan = Color(0xFF2BE4FF)
private val Violet = Color(0xFF7B5CFF)
private val Mint = Color(0xFF35E0A1)
private val Rose = Color(0xFFFF4D6D)
private val Muted = Color(0x99FFFFFF)

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) { super.attachBaseContext(Lang.wrap(newBase)) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AgentRuntime.init(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, onPrimary = Color.Black, background = Bg, surface = Color(0xFF0E1426))) {
                Root()
            }
        }
    }
}

fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

fun Modifier.glass(r: Dp = 22.dp): Modifier = this.clip(RoundedCornerShape(r))
    .background(Brush.verticalGradient(listOf(Color(0x26FFFFFF), Color(0x0DFFFFFF))))
    .border(1.dp, Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color(0x14FFFFFF))), RoundedCornerShape(r))

@Composable fun NeonButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, filled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(modifier.height(44.dp).clip(shape)
        .background(if (filled) Brush.horizontalGradient(listOf(Cyan, Violet)) else Brush.horizontalGradient(listOf(Color(0x1FFFFFFF), Color(0x1FFFFFFF))))
        .border(1.dp, if (filled) Color.Transparent else Color(0x44FFFFFF), shape)
        .alpha(if (enabled) 1f else 0.4f)
        .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp), Alignment.Center) {
        Text(text, color = if (filled) Color(0xFF04101A) else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
    }
}

@Composable fun OptionChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(Modifier.clip(shape)
        .background(if (selected) Brush.horizontalGradient(listOf(Cyan, Violet)) else Brush.horizontalGradient(listOf(Color(0x1FFFFFFF), Color(0x1FFFFFFF))))
        .border(1.dp, if (selected) Color.Transparent else Color(0x44FFFFFF), shape)
        .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 9.dp), Alignment.Center) {
        Text(text, color = if (selected) Color(0xFF04101A) else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable fun LogoMark(dim: Dp) {
    Canvas(Modifier.size(dim)) {
        val s = this.size.minDimension
        drawRoundRect(Brush.linearGradient(listOf(Cyan, Violet)), size = Size(s, s), cornerRadius = CornerRadius(s * 0.28f))
        val cx = s / 2; val cy = s / 2; val r = s * 0.32f
        val p = Path().apply {
            moveTo(cx, cy - r); quadraticBezierTo(cx, cy, cx + r, cy); quadraticBezierTo(cx, cy, cx, cy + r)
            quadraticBezierTo(cx, cy, cx - r, cy); quadraticBezierTo(cx, cy, cx, cy - r); close()
        }
        drawPath(p, Color(0xFF04101A))
    }
}

@Composable fun LangChips() {
    val ctx = LocalContext.current
    val cur = remember { Store.lang(ctx) }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("system" to R.string.lang_system, "en" to R.string.lang_en, "ar" to R.string.lang_ar).forEach { (code, res) ->
            OptionChip(stringResource(res), cur == code) {
                if (code != cur) { Store.setLang(ctx, code); ctx.findActivity()?.recreate() }
            }
        }
    }
}

@Composable fun Root() {
    var started by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Bg)
        .background(Brush.radialGradient(listOf(Color(0x332BE4FF), Color.Transparent), center = Offset(300f, 0f), radius = 1100f))
        .background(Brush.radialGradient(listOf(Color(0x337B5CFF), Color.Transparent), center = Offset(900f, 1900f), radius = 1300f))) {
        if (!started) Welcome { started = true } else Shell()
    }
}

@Composable fun Welcome(onStart: () -> Unit) {
    val t = rememberInfiniteTransition(label = "pulse")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "p")
    Column(Modifier.fillMaxSize().padding(28.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Box(Modifier.size(190.dp), Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = this.size.minDimension / 2
                drawCircle(Cyan.copy(alpha = (1f - p) * 0.5f), radius = r * (0.55f + 0.45f * p), style = Stroke(3f))
                drawCircle(Violet.copy(alpha = (1f - p) * 0.35f), radius = r * (0.4f + 0.6f * p), style = Stroke(2f))
            }
            LogoMark(96.dp)
        }
        Spacer(Modifier.height(28.dp))
        Text(stringResource(R.string.app_name), fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp, color = Color.White)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.tagline), color = Cyan, letterSpacing = 1.5.sp, fontSize = 13.sp)
        Spacer(Modifier.height(36.dp))
        LangChips()
        Spacer(Modifier.height(28.dp))
        NeonButton(stringResource(R.string.start), Modifier.fillMaxWidth(), onClick = onStart)
    }
}

data class NavItem(val label: Int, val icon: ImageVector)

@Composable fun Shell() {
    var tab by rememberSaveable { mutableStateOf(0) }
    var arena by rememberSaveable { mutableStateOf(false) }
    if (arena) {
        ArenaScreen { arena = false }
    } else {
        val items = listOf(NavItem(R.string.nav_library, Icons.Filled.Home), NavItem(R.string.nav_keys, Icons.Filled.Lock),
            NavItem(R.string.nav_activity, Icons.Filled.Info), NavItem(R.string.nav_settings, Icons.Filled.Settings))
        Scaffold(containerColor = Color.Transparent, bottomBar = {
            NavigationBar(containerColor = Color(0xFF0A0F1E)) {
                items.forEachIndexed { i, n ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i },
                        icon = { Icon(n.icon, contentDescription = null) },
                        label = { Text(stringResource(n.label), fontSize = 11.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Cyan, selectedTextColor = Cyan,
                            indicatorColor = Color(0x332BE4FF), unselectedIconColor = Muted, unselectedTextColor = Muted))
                }
            }
        }) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                when (tab) {
                    0 -> LibraryScreen { arena = true }
                    1 -> KeysScreen()
                    2 -> ActivityScreen()
                    else -> SettingsScreen()
                }
            }
        }
    }
}

data class Game(val name: String, val pkg: String, val userAdded: Boolean)

object Catalog {
    @Suppress("DEPRECATION")
    fun all(c: Context): List<Game> {
        val pm = c.packageManager
        val list = LinkedHashMap<String, Game>()
        fun add(pkg: String, user: Boolean) {
            if (pkg == c.packageName || list.containsKey(pkg)) return
            if (pm.getLaunchIntentForPackage(pkg) == null) return
            val n = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
            list[pkg] = Game(n, pkg, user)
        }
        Store.added(c).forEach { add(it, true) }
        runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList()).forEach { ai ->
            val isGame = ai.category == ApplicationInfo.CATEGORY_GAME || (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0
            if (isGame) add(ai.packageName, false)
        }
        return list.values.sortedBy { it.name.lowercase() }
    }
}

@Composable fun rememberLauncher(openArena: () -> Unit): (Game) -> Unit {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<Game?>(null) }
    var warn by remember { mutableStateOf<Game?>(null) }
    val capture = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val g = pending; pending = null
        val data = r.data
        if (g != null && r.resultCode == Activity.RESULT_OK && data != null) {
            ctx.startForegroundService(Intent(ctx, OverlayService::class.java)
                .putExtra("code", r.resultCode).putExtra("data", data).putExtra("name", g.name).putExtra("pkg", g.pkg))
            if (g.pkg == ARENA_PKG) openArena() else ctx.packageManager.getLaunchIntentForPackage(g.pkg)?.let { ctx.startActivity(it) }
        } else Toast.makeText(ctx, R.string.toast_capture_denied, Toast.LENGTH_LONG).show()
    }
    fun go(g: Game) {
        pending = g
        capture.launch(ctx.getSystemService(MediaProjectionManager::class.java).createScreenCaptureIntent())
    }
    warn?.let { g ->
        AlertDialog(onDismissRequest = { warn = null }, containerColor = Color(0xFF0E1426),
            title = { Text(stringResource(R.string.warn_title)) },
            text = { Text(stringResource(R.string.warn_body), fontSize = 14.sp) },
            confirmButton = { TextButton(onClick = { Store.setAccepted(ctx, true); warn = null; go(g) }) { Text(stringResource(R.string.understand)) } },
            dismissButton = { TextButton(onClick = { warn = null }) { Text(stringResource(R.string.cancel)) } })
    }
    return { g ->
        when {
            Store.activeProvider(ctx) == null -> Toast.makeText(ctx, R.string.toast_need_key, Toast.LENGTH_LONG).show()
            !Settings.canDrawOverlays(ctx) -> {
                Toast.makeText(ctx, R.string.toast_need_overlay, Toast.LENGTH_LONG).show()
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
            }
            AgentAccessibilityService.instance == null -> {
                Toast.makeText(ctx, R.string.toast_need_access, Toast.LENGTH_LONG).show()
                ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            !Store.accepted(ctx) -> warn = g
            else -> go(g)
        }
        Unit
    }
}

@Composable fun GameIcon(pkg: String, name: String, dim: Dp) {
    val ctx = LocalContext.current
    val bmp = remember(pkg) { runCatching { ctx.packageManager.getApplicationIcon(pkg).toBitmap(128, 128).asImageBitmap() }.getOrNull() }
    if (bmp != null) Image(bmp, null, Modifier.size(dim).clip(RoundedCornerShape(16.dp)))
    else Box(Modifier.size(dim).clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(Cyan, Violet))), Alignment.Center) {
        Text(name.take(1).uppercase(), color = Color(0xFF04101A), fontWeight = FontWeight.Black, fontSize = 22.sp)
    }
}

@Composable fun GameCard(g: Game, subtitle: String, onPlay: () -> Unit, onConfigure: () -> Unit, onRemove: (() -> Unit)?) {
    val accent = Color.hsv(((g.name.hashCode() and 0x7fffffff) % 360).toFloat(), 0.55f, 0.95f)
    Column(Modifier.fillMaxWidth().glass().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GameIcon(g.pkg, g.name, 56.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(g.name, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White, maxLines = 1)
                Text(subtitle, fontSize = 12.sp, color = Muted, maxLines = 1)
            }
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(accent))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeonButton(stringResource(R.string.play_ai), Modifier.weight(1f), onClick = onPlay)
            NeonButton(stringResource(R.string.configure), Modifier.weight(1f), filled = false, onClick = onConfigure)
        }
        if (onRemove != null) TextButton(onClick = onRemove) { Text(stringResource(R.string.remove), color = Rose) }
    }
}

@Composable fun ScreenTitle(title: Int, sub: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LogoMark(40.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(stringResource(title), fontSize = 22.sp, fontWeight = FontWeight.Black, color = Color.White, letterSpacing = 1.sp)
            Text(stringResource(sub), fontSize = 12.sp, color = Muted)
        }
    }
}

@Composable fun LibraryScreen(openArena: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var cfg by remember { mutableStateOf<Game?>(null) }
    var adding by remember { mutableStateOf(false) }
    val games = remember(tick) { Catalog.all(ctx) }
    val begin = rememberLauncher(openArena)
    val arenaGame = Game(stringResource(R.string.test_arena), ARENA_PKG, false)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { ScreenTitle(R.string.lib_title, R.string.lib_sub) }
        item { GameCard(arenaGame, stringResource(R.string.test_arena_desc), { begin(arenaGame) }, { cfg = arenaGame }, null) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.detected), Modifier.weight(1f), color = Muted, fontSize = 13.sp, letterSpacing = 1.sp)
                NeonButton(stringResource(R.string.add_game), filled = false) { adding = true }
            }
        }
        if (games.isEmpty()) item { Text(stringResource(R.string.no_games), color = Muted) }
        items(games, key = { it.pkg }) { g ->
            GameCard(g, g.pkg, { begin(g) }, { cfg = g },
                if (g.userAdded) ({ Store.setAdded(ctx, Store.added(ctx) - g.pkg); tick++ }) else null)
        }
    }
    cfg?.let { g ->
        val saved = remember(g.pkg) { Store.loadProfile(ctx, g.pkg) }
        var name by remember { mutableStateOf(saved.aiName) }
        var skill by remember { mutableStateOf(saved.skill) }
        var pers by remember { mutableStateOf(saved.personality) }
        var ins by remember { mutableStateOf(saved.instructions) }
        AlertDialog(onDismissRequest = { cfg = null }, containerColor = Color(0xFF0E1426),
            title = { Text(g.name, maxLines = 1) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.ai_name)) }, singleLine = true)
                    Text(stringResource(R.string.skill_level), color = Muted, fontSize = 12.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Skill.values().forEach { s -> OptionChip(stringResource(s.labelRes()), skill == s) { skill = s } }
                    }
                    Text(stringResource(R.string.play_style), color = Muted, fontSize = 12.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Personality.values().forEach { s -> OptionChip(stringResource(s.labelRes()), pers == s) { pers = s } }
                    }
                    OutlinedTextField(ins, { ins = it }, label = { Text(stringResource(R.string.ai_instructions)) }, minLines = 2)
                }
            },
            confirmButton = { TextButton(onClick = { Store.saveProfile(ctx, GameProfile(g.pkg, name, skill, pers, ins)); cfg = null }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { cfg = null }) { Text(stringResource(R.string.cancel)) } })
    }
    if (adding) {
        val pm = ctx.packageManager
        val apps = remember {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                .distinctBy { it.first }.sortedBy { it.second.lowercase() }
        }
        var q by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { adding = false }, containerColor = Color(0xFF0E1426),
            title = { Text(stringResource(R.string.add_game)) },
            confirmButton = { TextButton(onClick = { adding = false }) { Text(stringResource(R.string.close)) } },
            text = {
                Column {
                    OutlinedTextField(q, { q = it }, label = { Text(stringResource(R.string.search)) }, singleLine = true)
                    LazyColumn(Modifier.height(320.dp)) {
                        items(apps.filter { it.second.contains(q, true) }) { a ->
                            TextButton(onClick = { Store.setAdded(ctx, Store.added(ctx) + a.first); adding = false; tick++ }) { Text(a.second) }
                        }
                    }
                }
            })
    }
}

@Composable fun KeysScreen() {
    val ctx = LocalContext.current
    val sec = remember { Store.secure(ctx) }
    var active by remember { mutableStateOf(sec.getString("active", null)) }
    val savedMsg = stringResource(R.string.saved)
    val testing = stringResource(R.string.testing)
    val connected = stringResource(R.string.connected)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { ScreenTitle(R.string.keys_title, R.string.keys_sub) }
        items(providerDefs) { def ->
            var key by remember { mutableStateOf(sec.getString("${def.id}.key", "") ?: "") }
            var model by remember { mutableStateOf(sec.getString("${def.id}.model", def.defaultModel) ?: def.defaultModel) }
            var status by remember { mutableStateOf("") }
            val scope = rememberCoroutineScope()
            Column(Modifier.fillMaxWidth().glass().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(def.title, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
                    if (active == def.id) Text(stringResource(R.string.active), color = Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.api_key)) },
                    singleLine = true, visualTransformation = PasswordVisualTransformation())
                OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.model)) }, singleLine = true)
                if (status.isNotEmpty()) Text(status, fontSize = 12.sp, color = Cyan)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeonButton(stringResource(R.string.save), Modifier.weight(1f)) {
                        sec.edit().putString("${def.id}.key", key.trim()).putString("${def.id}.model", model.trim()).apply(); status = savedMsg
                    }
                    NeonButton(stringResource(R.string.test), Modifier.weight(1f), filled = false) {
                        status = testing
                        scope.launch { val r = Brain.test(def.id, key.trim()); status = if (r == "OK") connected else r }
                    }
                    NeonButton(stringResource(R.string.use_provider), Modifier.weight(1.3f), filled = false) {
                        sec.edit().putString("${def.id}.key", key.trim()).putString("${def.id}.model", model.trim()).putString("active", def.id).apply()
                        active = def.id
                    }
                }
            }
        }
    }
}

@Composable fun StatTile(value: String, label: Int, modifier: Modifier) {
    Column(modifier.glass().padding(16.dp)) {
        Text(value, fontSize = 28.sp, fontWeight = FontWeight.Black, color = Cyan)
        Text(stringResource(label), fontSize = 12.sp, color = Muted)
    }
}

@Composable fun ActivityScreen() {
    val ctx = LocalContext.current
    val s = remember { Store.stats(ctx) }
    val hist = remember { Store.history(ctx) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle(R.string.act_title, R.string.act_sub) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(s.sessions.toString(), R.string.st_sessions, Modifier.weight(1f))
                    StatTile(s.steps.toString(), R.string.st_steps, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(s.errors.toString(), R.string.st_errors, Modifier.weight(1f))
                    StatTile((s.seconds / 60).toString(), R.string.st_minutes, Modifier.weight(1f))
                }
            }
        }
        item { Text(stringResource(R.string.recent), color = Muted, fontSize = 13.sp, letterSpacing = 1.sp) }
        items(hist) { line ->
            val p = line.split("|")
            if (p.size >= 5) Column(Modifier.fillMaxWidth().glass(16.dp).padding(12.dp)) {
                Text(p[0], fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                Text(stringResource(R.string.hist_detail, p[1], p[2].toIntOrNull() ?: 0, (p[3].toLongOrNull() ?: 0L) / 60), fontSize = 12.sp, color = Muted)
            }
        }
    }
}

@Composable fun PermRow(title: Int, ok: Boolean, action: Int, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().glass().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(stringResource(if (ok) R.string.granted else R.string.required), color = if (ok) Mint else Rose, fontSize = 12.sp)
        }
        if (!ok) NeonButton(stringResource(action), filled = true, onClick = onClick)
    }
}

@Composable fun SettingsScreen() {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val lo = LocalLifecycleOwner.current
    DisposableEffect(lo) {
        val ob = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lo.lifecycle.addObserver(ob)
        onDispose { lo.lifecycle.removeObserver(ob) }
    }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val t = tick
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScreenTitle(R.string.set_title, R.string.set_sub)
        PermRow(R.string.perm_overlay, Settings.canDrawOverlays(ctx) && t >= 0, R.string.grant) {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
        }
        PermRow(R.string.perm_access, AgentAccessibilityService.instance != null && t >= 0, R.string.grant) {
            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        PermRow(R.string.perm_mic, ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED && t >= 0, R.string.grant) {
            mic.launch(Manifest.permission.RECORD_AUDIO)
        }
        Text(stringResource(R.string.language), color = Muted, fontSize = 13.sp, letterSpacing = 1.sp)
        LangChips()
        NeonButton(stringResource(R.string.close_overlay), Modifier.fillMaxWidth(), filled = false) {
            ctx.stopService(Intent(ctx, OverlayService::class.java))
        }
        Text(stringResource(R.string.disclaimer), fontSize = 12.sp, color = Muted)
    }
}

@Composable fun ArenaScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val radius = 70f
    var size by remember { mutableStateOf(IntSize.Zero) }
    var target by remember { mutableStateOf(Offset(300f, 400f)) }
    var hits by remember { mutableIntStateOf(0) }
    var misses by remember { mutableIntStateOf(0) }
    fun respawn() {
        if (size.width > 2 * radius && size.height > 2 * radius)
            target = Offset(radius + Random.nextFloat() * (size.width - 2 * radius), radius + Random.nextFloat() * (size.height - 2 * radius))
    }
    LaunchedEffect(size) { respawn() }
    Column(Modifier.fillMaxSize().background(Bg).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.back), color = Cyan) }
            Text(stringResource(R.string.test_arena), Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Color.White)
            Text(stringResource(R.string.arena_score, hits, misses), color = Cyan, fontSize = 13.sp)
        }
        Box(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp).glass().onSizeChanged { size = it }
            .pointerInput(target, size) {
                detectTapGestures { o -> if ((o - target).getDistance() <= radius) { hits++; respawn() } else misses++ }
            }) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Cyan.copy(alpha = 0.25f), radius * 1.4f, target)
                drawCircle(Cyan, radius, target)
                drawCircle(Color.White, radius * 0.4f, target)
            }
        }
    }
}
