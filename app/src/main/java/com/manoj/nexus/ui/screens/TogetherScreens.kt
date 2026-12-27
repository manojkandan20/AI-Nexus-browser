package com.manoj.nexus.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.manoj.nexus.ai.AiResult
import com.manoj.nexus.ai.FocusGuardian
import com.manoj.nexus.ai.LearningJourney
import com.manoj.nexus.ai.SkillRunner
import com.manoj.nexus.ai.SkillStep
import com.manoj.nexus.ai.SkillStepType
import com.manoj.nexus.ai.TextTools
import com.manoj.nexus.ai.hostOf
import com.manoj.nexus.data.*
import com.manoj.nexus.designsystem.*
import com.manoj.nexus.ui.AppState
import com.manoj.nexus.ui.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLEncoder
import kotlin.math.roundToInt

// ------------------------------------------------------------------------------------------------
// 12. AI Browser Skill Creator
// ------------------------------------------------------------------------------------------------

@Composable
fun SkillsScreen(state: AppState) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Skills", onBack = { state.back() }) {
            NexusIconButton(Icons.Filled.Add, "New skill", {
                val s = Skill(NexusStore.newId(), "New skill", listOf(SkillStep(SkillStepType.Search, "{input}")), System.currentTimeMillis())
                state.life.saveSkill(s); state.open(Screen.SkillDetail(s.id))
            })
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item { Text("Teach Nexus a workflow once, with checkpoints where it waits for you. Use {input} for the part that changes each time, like a job title.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(state.life.skills, key = { it.id }) { s -> NexusListRow(s.name, supporting = "${s.steps.size} steps · ${s.steps.count { it.type == SkillStepType.Checkpoint }} checkpoints", icon = Icons.Filled.AccountTree, onClick = { state.open(Screen.SkillDetail(s.id)) }) }
        }
    }
}

private sealed interface RunState {
    data object Idle : RunState
    data class Running(val step: Int, val log: List<String>) : RunState
    data class Waiting(val step: Int, val log: List<String>) : RunState
    data class Done(val log: List<String>) : RunState
}

@Composable
fun SkillDetailScreen(state: AppState, id: Long) {
    val skill = state.life.skills.firstOrNull { it.id == id }
    if (skill == null) { EmptyState("Skill not found", "It may have been deleted."); return }
    var name by remember(id) { mutableStateOf(skill.name) }
    var steps by remember(id) { mutableStateOf(skill.steps) }
    var input by remember { mutableStateOf("") }
    var run by remember { mutableStateOf<RunState>(RunState.Idle) }
    var pageUrl by remember { mutableStateOf("") }
    var pageText by remember { mutableStateOf("") }
    var addType by remember { mutableStateOf(SkillStepType.Read) }
    var typeMenu by remember { mutableStateOf(false) }
    fun save() = state.life.saveSkill(skill.copy(name = name.ifBlank { "Skill" }, steps = steps))

    // The runner reads pages in the background, so it works while you stay on this screen.
    fun go(from: Int, log: List<String>) {
        val bound = SkillRunner.bind(steps, input)
        state.scope.launch {
            var i = from; val out = log.toMutableList()
            AiActivity.running++
            try {
                while (i < bound.size) {
                    val s = bound[i]
                    run = RunState.Running(i, out.toList())
                    when (s.type) {
                        SkillStepType.Open -> { pageUrl = state.browser.resolve(s.value); pageText = fetchText(pageUrl).orEmpty(); out += "Opened ${hostOf(pageUrl)} (${TextTools.words(pageText).size} words)" }
                        SkillStepType.Search -> { pageUrl = "https://html.duckduckgo.com/html/?q=" + URLEncoder.encode(s.value, "UTF-8"); pageText = fetchText(pageUrl).orEmpty(); out += "Searched \"${s.value}\"" }
                        SkillStepType.Read -> { val pts = TextTools.summarize(pageText, s.value, 5); out += "Read the page: " + pts.joinToString(" ").take(500) }
                        SkillStepType.IfContains -> {
                            val next = SkillRunner.next(bound, i, pageText)
                            out += if (next == i + 1) "The page mentions \"${s.value}\", so continuing." else "The page doesn't mention \"${s.value}\", so skipping ahead."
                            i = next; continue
                        }
                        SkillStepType.Ask -> {
                            val r = state.ask("You run one step of a browsing workflow. Answer briefly from the page text only.", "${s.value}\n\nPage (${pageUrl}):\n${pageText.take(12000)}")
                            out += when (r) { is AiResult.Success -> r.text; AiResult.NotConfigured -> "On-device: " + TextTools.summarize(pageText, s.value, 3).joinToString(" "); else -> "Couldn't answer this step." }
                        }
                        SkillStepType.Save -> {
                            val gid = state.life.goals.firstOrNull { it.title.equals(s.value, true) }?.id ?: createGoal(state, s.value.ifBlank { name })
                            val g = state.life.goals.first { it.id == gid }
                            state.life.saveGoal(g.copy(links = (g.links + SavedLink(pageUrl, "Result of $name")).distinctBy { it.url }, notes = g.notes + "\n\n$name:\n" + out.takeLast(3).joinToString("\n"), lastActive = System.currentTimeMillis()))
                            out += "Saved to the goal \"${g.title}\""
                        }
                        SkillStepType.Checkpoint -> { out += "Checkpoint: ${s.value}"; run = RunState.Waiting(i, out.toList()); state.announce("Waiting for you: ${s.value}"); return@launch }
                    }
                    i++
                }
                run = RunState.Done(out.toList()); state.announce("Skill finished")
            } finally { AiActivity.running-- }
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar(name, onBack = { save(); state.back() }) {
            NexusIconButton(Icons.Filled.Delete, "Delete skill", { state.life.deleteSkill(skill); state.back() })
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                OutlinedTextField(name, { name = it }, label = { Text("Skill name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                SectionHeader("Steps")
            }
            items(steps.size) { i ->
                val s = steps[i]
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Surface(shape = CircleShape, color = if (s.type == SkillStepType.Checkpoint) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(32.dp)) {
                        Box(contentAlignment = Alignment.Center) { Text("${i + 1}", style = MaterialTheme.typography.labelLarge) }
                    }
                    Spacer(Modifier.width(Nexus.spacing.sm))
                    Column(Modifier.weight(1f)) {
                        Text(s.type.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(s.value, { v -> steps = steps.toMutableList().also { it[i] = s.copy(value = v) } }, placeholder = { Text(s.type.hint) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Column {
                        NexusIconButton(Icons.Filled.KeyboardArrowUp, "Move step ${i + 1} up", { steps = steps.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) } }, enabled = i > 0)
                        NexusIconButton(Icons.Filled.Close, "Remove step ${i + 1}", { steps = steps.toMutableList().also { it.removeAt(i) } })
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        NexusSecondaryButton(addType.label, { typeMenu = true }, icon = Icons.Filled.ArrowDropDown)
                        DropdownMenu(typeMenu, { typeMenu = false }) { SkillStepType.entries.forEach { t -> DropdownMenuItem(text = { Text(t.label) }, onClick = { addType = t; typeMenu = false }) } }
                    }
                    Spacer(Modifier.width(Nexus.spacing.sm))
                    NexusTextButton("Add step", { steps = steps + SkillStep(addType, "") })
                }
                NexusTextButton("Save skill", { save(); state.announce("Skill saved") })
                SectionHeader("Run it")
                OutlinedTextField(input, { input = it }, label = { Text("Fill {input} with") }, placeholder = { Text("senior") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(Nexus.spacing.sm))
                when (val r = run) {
                    RunState.Idle -> NexusPrimaryButton("Run skill", { save(); go(0, emptyList()) }, icon = Icons.Filled.PlayArrow, enabled = steps.isNotEmpty())
                    is RunState.Running -> Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(Nexus.sizes.icon)); Spacer(Modifier.width(8.dp)); Text("Step ${r.step + 1}: ${steps.getOrNull(r.step)?.type?.label}") }
                    is RunState.Waiting -> Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        NexusPrimaryButton("Continue", { go(r.step + 1, r.log) }, icon = Icons.Filled.Check)
                        NexusSecondaryButton("Stop", { run = RunState.Done(r.log + "Stopped by you") })
                        if (pageUrl.isNotBlank()) NexusTextButton("See page", { state.go(pageUrl, newTab = true) })
                    }
                    is RunState.Done -> Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        NexusSecondaryButton("Run again", { go(0, emptyList()) }, icon = Icons.Filled.Replay)
                        if (pageUrl.isNotBlank()) NexusTextButton("Open last page", { state.go(pageUrl, newTab = true) })
                    }
                }
                val log = when (val r = run) { is RunState.Running -> r.log; is RunState.Waiting -> r.log; is RunState.Done -> r.log; else -> emptyList() }
                Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                    log.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp)) }
                }
                Text("Skills never sign in, buy, send or submit anything. Checkpoints wait for you.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Nexus.spacing.md))
                Spacer(Modifier.height(Nexus.spacing.xxl))
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// 16. AI Visual Search Canvas
// ------------------------------------------------------------------------------------------------

@Composable
fun CanvasesScreen(state: AppState) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Visual canvas", onBack = { state.back() }) {
            NexusIconButton(Icons.Filled.Add, "New canvas", { val c = Canvas(NexusStore.newId(), "New canvas", emptyList(), System.currentTimeMillis()); state.life.saveCanvas(c); state.open(Screen.CanvasDetail(c.id)) })
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item { Text("Put photos, screenshots, notes and links on one canvas. Nexus reads them together, like a design brief.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (state.life.canvases.isEmpty()) item { EmptyState("No canvases yet", "Tap + to start one.", actionLabel = "New canvas", onAction = { val c = Canvas(NexusStore.newId(), "New canvas", emptyList(), System.currentTimeMillis()); state.life.saveCanvas(c); state.open(Screen.CanvasDetail(c.id)) }) }
            items(state.life.canvases, key = { it.id }) { c -> NexusListRow(c.name, supporting = "${c.items.size} items", icon = Icons.Filled.Dashboard, onClick = { state.open(Screen.CanvasDetail(c.id)) }) }
        }
    }
}

private fun loadBitmap(path: String, max: Int = 512): android.graphics.Bitmap? = runCatching {
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(path, o)
    var s = 1; while (o.outWidth / s > max * 2 || o.outHeight / s > max * 2) s *= 2
    BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = s })
}.getOrNull()

/** Dominant colours of a picture, found on the phone (no AI). */
fun palette(bmp: android.graphics.Bitmap, count: Int = 5): List<Int> {
    val buckets = mutableMapOf<Int, Int>()
    val step = maxOf(1, minOf(bmp.width, bmp.height) / 48)
    var y = 0
    while (y < bmp.height) { var x = 0; while (x < bmp.width) {
        val p = bmp.getPixel(x, y); val q = ((p shr 16 and 0xFF) / 32 shl 10) or ((p shr 8 and 0xFF) / 32 shl 5) or ((p and 0xFF) / 32)
        buckets[q] = (buckets[q] ?: 0) + 1; x += step }; y += step }
    return buckets.entries.sortedByDescending { it.value }.take(count).map { e ->
        val r = (e.key shr 10 and 7) * 32 + 16; val g = (e.key shr 5 and 7) * 32 + 16; val b = (e.key and 7) * 32 + 16
        (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CanvasDetailScreen(state: AppState, id: Long) {
    val c = state.life.canvases.firstOrNull { it.id == id }
    if (c == null) { EmptyState("Canvas not found", ""); return }
    val ctx = LocalContext.current
    var name by remember(id) { mutableStateOf(c.name) }
    var note by remember { mutableStateOf("") }
    var listMode by remember { mutableStateOf(false) }
    val task = rememberAiTask()
    val dir = remember { File(ctx.filesDir, "canvas").apply { mkdirs() } }
    fun save(update: Canvas) = state.life.saveCanvas(update.copy(name = name.ifBlank { "Canvas" }))
    fun add(kind: String, content: String) {
        val n = c.items.size
        save(c.copy(items = c.items + CanvasItem(NexusStore.newId(), kind, content, 24f + (n % 3) * 110f, 24f + (n / 3) * 130f)))
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) state.scope.launch {
            val f = withContext(Dispatchers.IO) { runCatching { File(dir, "${NexusStore.newId()}.jpg").also { out -> ctx.contentResolver.openInputStream(uri)!!.use { i -> out.outputStream().use { i.copyTo(it) } } } }.getOrNull() }
            if (f != null) add("image", f.absolutePath) else state.announce("Couldn't add that picture.")
        }
    }
    val bitmaps = remember(c.items.size) { c.items.filter { it.kind == "image" }.associate { it.id to loadBitmap(it.content) } }
    val colours = remember(bitmaps) { bitmaps.values.filterNotNull().flatMap { palette(it, 3) }.distinct().take(8) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar(name, onBack = { save(c); state.back() }) {
            NexusIconButton(if (listMode) Icons.Filled.Dashboard else Icons.AutoMirrored.Filled.List, if (listMode) "Show as canvas" else "Show as list", { listMode = !listMode })
            NexusIconButton(Icons.Filled.Delete, "Delete canvas", { state.life.deleteCanvas(c); state.back() })
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                OutlinedTextField(name, { name = it }, label = { Text("Canvas name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(Nexus.spacing.sm))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm), verticalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                    NexusSecondaryButton("Add a picture", { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, icon = Icons.Filled.Image)
                    val page = state.browser.active?.page
                    if (page != null) NexusSecondaryButton("Add this page", { add("link", page.url + " " + page.title) }, icon = Icons.Filled.Link)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(note, { note = it }, label = { Text("Add a note") }, placeholder = { Text("Budget ₹8 lakh, Tamil temple style") }, modifier = Modifier.weight(1f))
                    NexusIconButton(Icons.Filled.Add, "Add note", { add("text", note.trim()); note = "" }, enabled = note.isNotBlank())
                }
                Spacer(Modifier.height(Nexus.spacing.sm))
            }
            item {
                if (!listMode) {
                    val density = LocalDensity.current
                    Box(Modifier.fillMaxWidth().height(420.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(Nexus.radii.lg)).semantics { contentDescription = "Canvas with ${c.items.size} items. Drag to arrange. Switch to list view to edit with TalkBack." }) {
                        c.items.forEach { it0 ->
                            var pos by remember(it0.id) { mutableStateOf(androidx.compose.ui.geometry.Offset(it0.x, it0.y)) }
                            Box(Modifier
                                .offset { IntOffset(with(density) { pos.x.dp.roundToPx() }, with(density) { pos.y.dp.roundToPx() }) }
                                .width(100.dp)
                                .pointerInput(it0.id) {
                                    detectDragGestures(onDragEnd = { save(c.copy(items = c.items.map { x -> if (x.id == it0.id) x.copy(x = pos.x, y = pos.y) else x })) }) { change, drag ->
                                        change.consume(); pos = androidx.compose.ui.geometry.Offset((pos.x + drag.x / density.density).coerceAtLeast(0f), (pos.y + drag.y / density.density).coerceAtLeast(0f))
                                    }
                                }) { CanvasTile(it0, bitmaps[it0.id]?.asImageBitmap()) }
                        }
                    }
                }
            }
            if (listMode) items(c.items, key = { it.id }) { item ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Box(Modifier.width(100.dp)) { CanvasTile(item, bitmaps[item.id]?.asImageBitmap()) }
                    Spacer(Modifier.weight(1f))
                    NexusIconButton(Icons.Filled.Delete, "Remove item", { save(c.copy(items = c.items - item)) })
                }
            }
            item {
                if (colours.isNotEmpty()) {
                    SectionHeader("Colour palette from your pictures")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        colours.forEach { col -> Box(Modifier.size(36.dp).background(Color(col), RoundedCornerShape(Nexus.radii.sm)).semantics { contentDescription = "Colour #%06X".format(col and 0xFFFFFF) }) }
                    }
                }
                SectionHeader("Understand it together")
                NexusPrimaryButton("Generate direction, materials, costs and suppliers", {
                    val notes = c.items.filter { it.kind == "text" }.joinToString("\n") { "- ${it.content}" }
                    val links = c.items.filter { it.kind == "link" }.joinToString("\n") { "- ${it.content}" }
                    task.run {
                        val jpegs = withContext(Dispatchers.IO) { bitmaps.values.filterNotNull().map { b -> java.io.ByteArrayOutputStream().also { b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray() } }
                        val prompt = "Read these items as one brief.\nNotes:\n$notes\nLinks:\n$links\nColours found: ${colours.joinToString { "#%06X".format(it and 0xFFFFFF) }}\n\n" +
                            "Give: Design direction, Material suggestions, Colour palette, Equipment needed, Cost estimate (ranges in INR, say they are rough), and kinds of suppliers to contact. Short Markdown."
                        val r = state.ai.completeImages("You are a design and project consultant. Be specific and practical. ${state.twinContext()}", prompt, jpegs)
                        if (r is AiResult.NotConfigured) AiResult.Success(buildString {
                            append("On-device reading (add an AI key to analyse the pictures):\n\n")
                            if (colours.isNotEmpty()) append("Colour palette: ${colours.take(5).joinToString { "#%06X".format(it and 0xFFFFFF) }}\n\n")
                            val kw = TextTools.keywords(notes + " " + links, limit = 8)
                            if (kw.isNotEmpty()) append("Main themes: ${kw.joinToString(", ")}\n\n")
                            com.manoj.nexus.ai.IntentNavigator.template(notes).budgetLines.takeIf { it.isNotEmpty() }?.let { append("Budget lines to plan: ${it.joinToString(", ")}\n") }
                        }) else r
                    }
                }, icon = Icons.Filled.AutoAwesome, enabled = c.items.isNotEmpty())
                AiOutput(state, task, busyLabel = "Reading the canvas…")
                Spacer(Modifier.height(Nexus.spacing.xxl))
            }
        }
    }
}

@Composable
private fun CanvasTile(item: CanvasItem, bmp: ImageBitmap?) {
    Surface(shape = RoundedCornerShape(Nexus.radii.md), color = MaterialTheme.colorScheme.surfaceVariant, shadowElevation = 2.dp) {
        when (item.kind) {
            "image" -> if (bmp != null) Image(bmp, contentDescription = "Picture", contentScale = ContentScale.Crop, modifier = Modifier.size(100.dp)) else Text("Picture", Modifier.padding(8.dp))
            "link" -> Column(Modifier.padding(8.dp)) { Icon(Icons.Filled.Link, null, Modifier.size(16.dp)); Text(item.content.substringAfter(' ').ifBlank { hostOf(item.content) }, style = MaterialTheme.typography.labelSmall, maxLines = 3) }
            else -> Text(item.content, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp), maxLines = 5)
        }
    }
}

// ------------------------------------------------------------------------------------------------
// 11. AI Collaborative Browser Room
// ------------------------------------------------------------------------------------------------

@Composable
fun RoomsScreen(state: AppState) {
    var name by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar("Collaboration rooms", onBack = { state.back() })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                Text("Review sites together: collect notes, vote on options, agree actions and keep a decision history. Share the room with your team as a message; they can import it and send it back.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(name, { name = it }, label = { Text("New room") }, placeholder = { Text("Competitor website review") }, singleLine = true, modifier = Modifier.weight(1f))
                    NexusIconButton(Icons.Filled.Add, "Create room", {
                        val r = Room(NexusStore.newId(), name.trim(), listOf("Me"), emptyList(), emptyList(), emptyList(), emptyList(), System.currentTimeMillis())
                        state.life.saveRoom(r); name = ""; state.open(Screen.RoomDetail(r.id))
                    }, enabled = name.isNotBlank())
                }
                Text("Live shared browsing and voice need accounts and a server, which this version doesn't have yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = Nexus.spacing.sm))
            }
            items(state.life.rooms, key = { it.id }) { r -> NexusListRow(r.name, supporting = "${r.people.size} people · ${r.notes.size} notes · ${r.decisions.size} decisions", icon = Icons.Filled.Groups, onClick = { state.open(Screen.RoomDetail(r.id)) }) }
        }
    }
}

fun roomText(r: Room): String = com.manoj.nexus.ai.Handoff.encode(buildList {
    add("type" to "room"); add("name" to r.name); add("people" to r.people.joinToString("|"))
    r.notes.forEach { add("note" to "${it.author}|${it.url}|${it.text}") }
    r.options.forEach { add("option" to it.text + "|" + it.votes.joinToString(",")) }
    r.actions.forEach { add("action" to (if (it.done) "x:" else "o:") + it.text) }
    r.decisions.forEach { add("decision" to it) }
})

fun mergeRoom(state: AppState, into: Room, text: String): Room? {
    val f = com.manoj.nexus.ai.Handoff.decode(text) ?: return null
    if (f.firstOrNull { it.first == "type" }?.second != "room") return null
    val notes = f.filter { it.first == "note" }.map { it.second.split('|', limit = 3) }.filter { it.size == 3 }.map { RoomNote(it[0], it[2], it[1], System.currentTimeMillis()) }
    val options = f.filter { it.first == "option" }.map { RoomOption(it.second.substringBefore('|'), it.second.substringAfter('|').split(',').filter { v -> v.isNotBlank() }) }
    val merged = into.copy(
        people = (into.people + (f.firstOrNull { it.first == "people" }?.second?.split('|') ?: emptyList())).filter { it.isNotBlank() }.distinct(),
        notes = (into.notes + notes).distinctBy { it.author + it.text },
        options = (into.options + options).groupBy { it.text }.map { (t, l) -> RoomOption(t, l.flatMap { it.votes }.distinct()) },
        actions = (into.actions + f.filter { it.first == "action" }.map { CheckItem(it.second.drop(2), it.second.startsWith("x:")) }).distinctBy { it.text },
        decisions = (into.decisions + f.filter { it.first == "decision" }.map { it.second }).distinct(),
    )
    state.life.saveRoom(merged)
    return merged
}

@Composable
fun RoomDetailScreen(state: AppState, id: Long) {
    val r = state.life.rooms.firstOrNull { it.id == id }
    if (r == null) { EmptyState("Room not found", ""); return }
    val ctx = LocalContext.current
    var me by remember { mutableStateOf(r.people.firstOrNull() ?: "Me") }
    var note by remember { mutableStateOf("") }
    var option by remember { mutableStateOf("") }
    var action by remember { mutableStateOf("") }
    var person by remember { mutableStateOf("") }
    var paste by remember { mutableStateOf("") }
    val task = rememberAiTask()
    fun save(x: Room) = state.life.saveRoom(x)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar(r.name, onBack = { state.back() }) {
            NexusIconButton(Icons.Filled.Share, "Share room", {
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Join my AI Nexus room \"${r.name}\": paste this into the room's Import box.\n\n" + roomText(r)), "Share the room").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            })
            NexusIconButton(Icons.Filled.Delete, "Delete room", { state.life.deleteRoom(r); state.back() })
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                SectionHeader("People")
                Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.xs)) { r.people.forEach { p -> NexusChip(p, p == me, { me = p }) } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(person, { person = it }, label = { Text("Add a person") }, singleLine = true, modifier = Modifier.weight(1f))
                    NexusIconButton(Icons.Filled.PersonAdd, "Add person", { save(r.copy(people = (r.people + person.trim()).distinct())); person = "" }, enabled = person.isNotBlank())
                }
                Text("You're writing as $me.", style = MaterialTheme.typography.bodySmall)
                SectionHeader("Notes on pages")
                r.notes.forEach { n -> NexusListRow(n.text, supporting = n.author + (if (n.url.isNotBlank()) " · " + hostOf(n.url) else ""), icon = Icons.AutoMirrored.Filled.Comment, onClick = if (n.url.isNotBlank()) ({ state.go(n.url, newTab = true) }) else null) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(note, { note = it }, label = { Text("Note on the open page") }, modifier = Modifier.weight(1f))
                    NexusIconButton(Icons.AutoMirrored.Filled.Send, "Add note", { save(r.copy(notes = r.notes + RoomNote(me, note.trim(), state.browser.active?.url.orEmpty(), System.currentTimeMillis()))); note = "" }, enabled = note.isNotBlank())
                }
                SectionHeader("Vote on options")
                r.options.forEachIndexed { i, o ->
                    val mine = me in o.votes
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(o.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text("${o.votes.size}", style = MaterialTheme.typography.titleMedium)
                        NexusIconButton(if (mine) Icons.Filled.ThumbUp else Icons.Filled.ThumbUpOffAlt, if (mine) "Remove my vote for ${o.text}" else "Vote for ${o.text}", {
                            save(r.copy(options = r.options.toMutableList().also { it[i] = o.copy(votes = if (mine) o.votes - me else o.votes + me) }))
                        })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(option, { option = it }, label = { Text("Add an option") }, singleLine = true, modifier = Modifier.weight(1f))
                    NexusIconButton(Icons.Filled.Add, "Add option", { save(r.copy(options = r.options + RoomOption(option.trim(), emptyList()))); option = "" }, enabled = option.isNotBlank())
                }
                val leader = r.options.maxByOrNull { it.votes.size }
                if (leader != null && leader.votes.isNotEmpty()) NexusTextButton("Record decision: ${leader.text}", { save(r.copy(decisions = r.decisions + "${leader.text} (${leader.votes.size} votes, ${java.text.DateFormat.getDateInstance().format(java.util.Date())})")) })
                SectionHeader("Action items")
                r.actions.forEachIndexed { i, a ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(a.done, { d -> save(r.copy(actions = r.actions.toMutableList().also { it[i] = a.copy(done = d) })) })
                        Text(a.text, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(action, { action = it }, label = { Text("Add an action") }, singleLine = true, modifier = Modifier.weight(1f))
                    NexusIconButton(Icons.Filled.Add, "Add action", { save(r.copy(actions = r.actions + CheckItem(action.trim()))); action = "" }, enabled = action.isNotBlank())
                }
                SectionHeader("Decision history")
                if (r.decisions.isEmpty()) Text("No decisions yet.", style = MaterialTheme.typography.bodyMedium)
                r.decisions.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                SectionHeader("AI facilitator")
                NexusSecondaryButton("Summarise and suggest a strategy", {
                    task.run { state.ask("You facilitate a team meeting. From the notes, votes and actions: summarise themes, note disagreements, propose a strategy and list missing action items with owners. Short Markdown.",
                        "Room: ${r.name}\nPeople: ${r.people}\nNotes:\n${r.notes.joinToString("\n") { "${it.author}: ${it.text} (${it.url})" }}\nOptions: ${r.options.joinToString { "${it.text}=${it.votes.size}" }}\nActions: ${r.actions.joinToString { it.text }}\nDecisions: ${r.decisions}") }
                }, icon = Icons.Filled.AutoAwesome)
                AiOutput(state, task, offline = {
                    Text("On-device summary: ${r.notes.size} notes from ${r.notes.map { it.author }.distinct().size} people. Top option: ${leader?.text ?: "none yet"}. ${r.actions.count { !it.done }} open actions.", style = MaterialTheme.typography.bodyMedium)
                })
                SectionHeader("Import a teammate's copy")
                OutlinedTextField(paste, { paste = it }, label = { Text("Paste the room they sent") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                NexusTextButton("Merge into this room", { val m = mergeRoom(state, r, paste); state.announce(if (m == null) "That isn't a room." else "Merged"); if (m != null) paste = "" }, enabled = paste.isNotBlank())
                Spacer(Modifier.height(Nexus.spacing.xxl))
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// 19. AI Browser Focus Guardian
// ------------------------------------------------------------------------------------------------

@Composable
fun FocusScreen(state: AppState) {
    var objective by remember { mutableStateOf(state.focusObjective) }
    var minutes by remember { mutableFloatStateOf(25f) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.focusEndsAt) { while (state.focusEndsAt > System.currentTimeMillis()) { now = System.currentTimeMillis(); delay(1000) }; now = System.currentTimeMillis() }
    val running = state.focusEndsAt > now
    val distracting = state.browser.tabs.filter { !it.isHome && FocusGuardian.isDistracting(it.url, it.title, objective) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar("Focus guardian", onBack = { state.back() })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                Text("Pick one objective. Nexus points out tabs that pull you away and keeps them for later. It suggests, it never blocks.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(objective, { objective = it }, label = { Text("What are you focusing on?") }, placeholder = { Text("Finish the portfolio case study") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = Nexus.spacing.sm), enabled = !running)
                if (!running) {
                    ValueSlider("Length", minutes, 10f..90f, steps = 15, format = { "${it.roundToInt()} min" }) { minutes = it }
                    NexusPrimaryButton("Start focus session", {
                        state.focusObjective = objective.trim(); state.focusEndsAt = System.currentTimeMillis() + minutes.roundToInt() * 60_000L
                        state.settings.mood = com.manoj.nexus.designsystem.Mood.Focus
                        state.life.saveFocus(FocusSession(NexusStore.newId(), objective.trim(), System.currentTimeMillis(), minutes.roundToInt(), false, emptyList()))
                        state.announce("Focus started for ${minutes.roundToInt()} minutes")
                    }, icon = Icons.Filled.CenterFocusStrong, enabled = objective.isNotBlank())
                } else {
                    val left = (state.focusEndsAt - now) / 1000
                    Text("%d:%02d left".format(left / 60, left % 60), style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(vertical = Nexus.spacing.md).semantics { contentDescription = "${left / 60} minutes left" })
                    Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.sm)) {
                        NexusPrimaryButton("I'm done", {
                            state.life.focus.firstOrNull()?.let { state.life.saveFocus(it.copy(completed = true)) }
                            state.focusEndsAt = 0; state.settings.mood = com.manoj.nexus.designsystem.Mood.Default; state.announce("Nice. Objective completed.")
                        }, icon = Icons.Filled.Check)
                        NexusSecondaryButton("Stop", { state.focusEndsAt = 0; state.settings.mood = com.manoj.nexus.designsystem.Mood.Default })
                    }
                }
                SectionHeader("Tabs that might distract you · ${distracting.size}")
                if (distracting.isEmpty()) Text("None. Your open tabs fit your objective.", style = MaterialTheme.typography.bodyMedium)
            }
            items(distracting, key = { it.id }) { t ->
                NexusListRow(t.title.ifBlank { t.url }, supporting = hostOf(t.url), icon = Icons.Filled.Tv, trailing = {
                    NexusTextButton("Save for later", {
                        state.life.focus.firstOrNull()?.let { s -> state.life.saveFocus(s.copy(savedForLater = s.savedForLater + SavedLink(t.url, t.title))) }
                        state.browser.close(t); state.announce("Saved for later")
                    })
                })
            }
            item {
                val later = state.life.focus.flatMap { it.savedForLater }.distinctBy { it.url }
                if (later.isNotEmpty()) {
                    SectionHeader("Saved for later")
                    later.take(10).forEach { l -> NexusListRow(l.title, supporting = hostOf(l.url), icon = Icons.Filled.WatchLater, onClick = { state.go(l.url, newTab = true) }) }
                }
                SectionHeader("Your focus so far")
                val done = state.life.focus.filter { it.completed }
                Text("${done.size} objectives completed, ${done.sumOf { it.minutes }} focused minutes.", style = MaterialTheme.typography.bodyMedium)
                done.take(5).forEach { Text("✓ ${it.objective}", style = MaterialTheme.typography.bodyMedium) }
                Spacer(Modifier.height(Nexus.spacing.xxl))
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// 17. AI Learning Journey
// ------------------------------------------------------------------------------------------------

@Composable
fun PathsScreen(state: AppState) {
    var topic by remember { mutableStateOf("") }
    val suggested = remember(state.store.history.size) { com.manoj.nexus.ai.GraphBuilder.build(state.store.history.take(400)).nodes.sortedByDescending { it.weight }.take(4).map { it.id } }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        NexusTopBar("Learning journey", onBack = { state.back() }) { NexusIconButton(Icons.Filled.Quiz, "Quiz on this page", { state.open(Screen.Learn) }) }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                Text("Turn what you read into a learning path with stages, quizzes and the gaps to work on next.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(topic, { topic = it }, label = { Text("What do you want to learn?") }, placeholder = { Text("SQL") }, singleLine = true, modifier = Modifier.weight(1f))
                    NexusIconButton(Icons.Filled.Add, "Create path", { val p = LearningPath(NexusStore.newId(), topic.trim(), emptyList(), emptyMap(), System.currentTimeMillis()); state.life.savePath(p); topic = ""; state.open(Screen.PathDetail(p.id)) }, enabled = topic.isNotBlank())
                }
                if (suggested.isNotEmpty()) {
                    Text("From your browsing:", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = Nexus.spacing.sm))
                    Row(horizontalArrangement = Arrangement.spacedBy(Nexus.spacing.xs)) { suggested.forEach { s -> ActionChip(s, { topic = s }) } }
                }
            }
            items(state.life.paths, key = { it.id }) { p ->
                val total = LearningJourney.curriculum(p.topic).size
                NexusListRow(p.topic, supporting = "${p.done.size} of $total stages", icon = Icons.Filled.School, onClick = { state.open(Screen.PathDetail(p.id)) })
            }
        }
    }
}

@Composable
fun PathDetailScreen(state: AppState, id: Long) {
    val p = state.life.paths.firstOrNull { it.id == id }
    if (p == null) { EmptyState("Path not found", ""); return }
    val stages = remember(p.topic) { LearningJourney.curriculum(p.topic) }
    val next = LearningJourney.nextStage(p.done.toSet(), p.scores, stages.size)
    var quizFor by remember { mutableStateOf<Int?>(null) }
    var picked by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    val page = state.browser.active?.page
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar(p.topic, onBack = { state.back() }) { NexusIconButton(Icons.Filled.Delete, "Delete path", { state.life.deletePath(p); state.back() }) }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                ScoreMeter("Progress", p.done.size * 100 / stages.size, words = { "${p.done.size} of ${stages.size} stages" })
                if (next != null) InfoBanner("Next: ${stages[next].title}", icon = Icons.Filled.School, actionLabel = "Start", onAction = { state.go(stages[next].query, newTab = true) })
                val gaps = p.scores.filter { it.value < 70 }.keys.map { stages[it].title }
                if (gaps.isNotEmpty()) Text("Knowledge gaps: ${gaps.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = Nexus.spacing.sm))
                SectionHeader("Stages")
            }
            items(stages.size) { i ->
                val s = stages[i]
                Column(Modifier.fillMaxWidth().padding(vertical = Nexus.spacing.xs)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(i in p.done, { d -> state.life.savePath(p.copy(done = if (d) (p.done + i).distinct() else p.done - i)) })
                        Column(Modifier.weight(1f)) {
                            Text("${i + 1}. ${s.title}", style = MaterialTheme.typography.bodyLarge)
                            p.scores[i]?.let { Text("Quiz: $it%", style = MaterialTheme.typography.bodySmall, color = if (it >= 70) Nexus.extra.success else MaterialTheme.colorScheme.error) }
                        }
                        NexusTextButton("Learn", { state.go(s.query, newTab = true) })
                    }
                    if (page != null) NexusTextButton("Quiz me on the open page", { quizFor = i; picked = emptyMap() })
                    if (quizFor == i && page != null) {
                        val qs = remember(page.url) { TextTools.quiz(page.text, page.title, 4) }
                        if (qs.isEmpty()) Text("This page doesn't have enough text for a quiz.", style = MaterialTheme.typography.bodySmall)
                        qs.forEachIndexed { qi, q ->
                            Text(q.prompt, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = Nexus.spacing.sm))
                            q.options.forEachIndexed { oi, o ->
                                val chosen = picked[qi] == oi
                                NexusChip(o + if (picked.containsKey(qi) && oi == q.answer) " ✓" else "", chosen, { picked = picked + (qi to oi) })
                            }
                        }
                        if (qs.isNotEmpty() && picked.size == qs.size) {
                            val score = qs.indices.count { picked[it] == qs[it].answer } * 100 / qs.size
                            Text("You scored $score%.", style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                            NexusTextButton("Save score", { state.life.savePath(p.copy(scores = p.scores + (i to score), done = if (score >= 70) (p.done + i).distinct() else p.done)); quizFor = null })
                        }
                    }
                }
            }
            item {
                SectionHeader("Practice from videos")
                Text("Open a video page with a transcript or description, then use Quiz me to turn it into practice questions.", style = MaterialTheme.typography.bodySmall)
                NexusTextButton("Find videos on ${p.topic}", { state.go("https://m.youtube.com/results?search_query=" + URLEncoder.encode("${p.topic} tutorial", "UTF-8"), newTab = true) })
                NexusTextButton("See it as a learning map", { state.open(Screen.Graph) })
                Spacer(Modifier.height(Nexus.spacing.xxl))
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------
// 13. AI Browser Accessibility Companion (+ 5. Adaptive website experience)
// ------------------------------------------------------------------------------------------------

private data class AccessProfile(val name: String, val line: String, val apply: (com.manoj.nexus.data.SettingsStore) -> Unit)

@Composable
fun AccessScreen(state: AppState) {
    val s = state.settings
    val profiles = listOf(
        AccessProfile("Dyslexia", "Wider spacing, clear font, simpler pages") { it.dyslexiaReading = true; it.simplifiedUi = true },
        AccessProfile("Low vision", "High contrast, larger reading text") { it.highContrast = true; it.webTextZoom = 150 },
        AccessProfile("Less overload", "Calm mood, fewer suggestions, decluttered pages") { it.simplifiedUi = true; it.ambientSuggestions = false; it.mood = com.manoj.nexus.designsystem.Mood.Default },
        AccessProfile("Motion sensitive", "No animations, still ant") { it.reduceMotionOverride = true },
        AccessProfile("Standard", "Turn all of these off") { it.dyslexiaReading = false; it.simplifiedUi = false; it.highContrast = false; it.reduceMotionOverride = false; it.webTextZoom = 100; it.ambientSuggestions = true },
    )
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        NexusTopBar("Accessibility companion", onBack = { state.back() })
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Nexus.spacing.gutter)) {
            item {
                Text("Choose what helps you. It applies to Nexus and to every website.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SectionHeader("Quick profiles")
            }
            items(profiles, key = { it.name }) { p -> NexusListRow(p.name, supporting = p.line, icon = Icons.Filled.AccessibilityNew, onClick = { p.apply(s); state.browser.applySettings(); state.announce("${p.name} profile applied") }) }
            item {
                SectionHeader("Fine-tune")
                ToggleRow("Dyslexia-friendly reading", s.dyslexiaReading, { s.dyslexiaReading = it; state.browser.applySettings() })
                ToggleRow("High contrast", s.highContrast, { s.highContrast = it; state.browser.applySettings() })
                ToggleRow("Less clutter on pages", s.simplifiedUi, { s.simplifiedUi = it; state.browser.applySettings() })
                ToggleRow("Reduce motion", s.reduceMotionOverride, { s.reduceMotionOverride = it })
                ValueSlider("Page text size", s.webTextZoom.toFloat(), 80f..200f, steps = 11, format = { "${it.roundToInt()}%" }) { s.webTextZoom = (it / 10).roundToInt() * 10; state.browser.applySettings() }
                ValueSlider("Information density", s.density.toFloat(), 1f..3f, steps = 1, format = { listOf("Light", "Balanced", "Full")[it.roundToInt() - 1] }) { s.density = it.roundToInt() }
                Text("Light shows short summaries first and hides extras across Nexus.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SectionHeader("Help on the page")
                NexusListRow("Read this page aloud", icon = Icons.AutoMirrored.Filled.VolumeUp, onClick = { state.browser.active?.page?.let { state.speak(it.text) } ?: state.announce("Open a page first.") })
                NexusListRow("Simple language", supporting = "Plain words, short sentences", icon = Icons.Filled.TextFields, onClick = { state.open(Screen.Reader(com.manoj.nexus.ui.ReaderView.Simple)) })
                NexusListRow("Explain it visually", supporting = "The page as easy-to-scan cards", icon = Icons.Filled.ViewAgenda, onClick = { state.open(Screen.Reader(com.manoj.nexus.ui.ReaderView.Cards)) })
                NexusListRow("Step-by-step form guidance", icon = Icons.AutoMirrored.Filled.Assignment, onClick = { state.open(Screen.FormGuide) })
                NexusListRow("Translate the page", icon = Icons.Filled.Translate, onClick = { state.open(Screen.Reader(com.manoj.nexus.ui.ReaderView.Translate)) })
                NexusListRow("Voice: long-press the Nexus button", supporting = "Ask or go anywhere by speaking", icon = Icons.Filled.Mic)
                Spacer(Modifier.height(Nexus.spacing.xxl))
            }
        }
    }
}
