package com.aureus.moneytracking.ui.subscriptions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.aureus.moneytracking.contract.AppNotification
import com.aureus.moneytracking.contract.Subscription
import com.aureus.moneytracking.ui.AppActions
import com.aureus.moneytracking.ui.Page
import com.aureus.moneytracking.ui.ScreenState
import com.aureus.moneytracking.ui.design.*
import java.math.BigInteger
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

@Composable
fun SubscriptionsScreen(state: ScreenState, actions: AppActions, bottomPadding: Dp) = key(state.ready.generation) {
    val subscriptions = state.snapshot.subscriptions
    val rules = state.snapshot.notifications
    val accounts = remember(state.snapshot.accounts) { state.snapshot.accounts.associate { it.id to it.name } }
    val assignments = remember(rules) {
        rules.flatMap { rule -> rule.subscriptionIds.map { it to rule } }.groupBy({ it.first }, { it.second })
    }
    val blocked = remember(state.blockedSubscriptionIds) { state.blockedSubscriptionIds.toSet() }
    var adding by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var ordering by rememberSaveable { mutableStateOf<String?>(null) }
    val list = rememberLazyListState()
    var drag by remember { mutableStateOf<Drag?>(null) }
    val motion = motionEnabled()
    val openReminders = { actions.open(Page.REMINDERS) }
    val add = { adding = true }
    fun move(id: String, target: String) {
        if (state.busy || id == target) return
        actions.write("Urutan langganan disimpan", onCommitted = { ordering = null }) { generation ->
            reorderSubscriptions(id, target, generation)
        }
    }
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize().windowInsetsPadding(
            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        ),
        contentPadding = PaddingValues(start = PageGutter, end = PageGutter, bottom = bottomPadding + 16.dp),
    ) {
        item {
            ScreenHeader("Langganan") { AddButton(add) }
            if (subscriptions.isNotEmpty()) {
                Note("Perkiraan per bulan", Modifier.padding(top = 12.dp))
                MoneyText(
                    remember(subscriptions) { monthlyEstimate(subscriptions) },
                    style = MaterialTheme.typography.headlineLarge, align = TextAlign.Start,
                )
                Note("Rata-rata biaya untuk 30 hari", Modifier.padding(bottom = 12.dp))
            }
            LedgerRow(
                "Pengingat", icon = Icons.Outlined.NotificationsNone, onClick = openReminders,
                subtitle = when {
                    rules.isEmpty() -> "Atur waktu sebelum jatuh tempo"
                    !state.snapshot.notificationPreferences.enabled -> "${rules.size} aturan · Pengiriman dijeda"
                    else -> "${rules.size} aturan · Atur pengiriman"
                },
            ) { Icon(Icons.Outlined.ChevronRight, null) }
            if (subscriptions.isEmpty()) {
                SectionLabel("Belum ada langganan", Modifier.padding(top = 28.dp))
                Note("Catat paket internet, musik, atau layanan lain. Aureus mencatat biayanya saat jatuh tempo, tanpa mengirim uang.", Modifier.padding(vertical = 12.dp))
                PrimaryButton("Tambah langganan", add)
            } else {
                SectionLabel("Pembayaran berikutnya", Modifier.padding(top = 20.dp))
                if (blocked.isNotEmpty()) {
                    InlineError("Ada perpanjangan yang belum tercatat. Periksa tanggal pada layanan yang ditandai.", Modifier.padding(top = 8.dp))
                }
            }
        }
        items(subscriptions, key = { it.id }) { item ->
            val id = item.id
            val active = drag?.takeIf { it.id == id }
            val marker = when {
                active != null -> Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                drag?.over == id -> Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small)
                else -> Modifier
            }
            val position = if (active != null) Modifier.zIndex(1f).graphicsLayer { translationY = active.distance }
                else if (motion) Modifier.animateItem() else Modifier
            Column(position.fillMaxWidth().then(marker)) {
                SubscriptionRow(
                    item = item, today = state.today, account = accounts.getValue(item.accountId),
                    reminders = assignments[id].orEmpty(), blocked = id in blocked, enabled = !state.busy,
                    edit = { editing = id }, delete = { deleting = id }, openReminders = openReminders,
                ) {
                    if (subscriptions.size > 1) {
                        ReorderHandle(
                            item, list, enabled = !state.busy, open = { ordering = id },
                            onDrag = { drag = it }, onDrop = { move(id, it) },
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
    }
    val selected = subscriptions.find { it.id == editing }
    if (adding || selected != null) {
        SubscriptionEditor(state, actions, selected, close = { adding = false; editing = null })
    }
    subscriptions.find { it.id == deleting }?.let { item ->
        val close = { deleting = null }
        ConfirmRemoval(
            title = "Hapus langganan?",
            detail = "${item.name}\n${rupiah(item.amount)} setiap ${item.cycleDays} hari\n\nAureus akan berhenti mencatat perpanjangan dan melepas pengingatnya. Riwayat tetap tersimpan. Batalkan layanan di penyedia jika ingin berhenti berlangganan.",
            busy = state.busy, dismiss = close,
        ) {
            actions.write("Langganan dihapus", onCommitted = close) { generation -> deleteSubscription(item.id, generation) }
        }
    }
    val index = subscriptions.indexOfFirst { it.id == ordering }
    if (index >= 0) {
        OrderSheet(subscriptions[index].name, index, subscriptions.size, state.busy, close = { ordering = null }) { destination ->
            move(subscriptions[index].id, subscriptions[destination].id)
        }
    }
}

@Composable
private fun SubscriptionRow(
    item: Subscription,
    today: LocalDate,
    account: String,
    reminders: List<AppNotification>,
    blocked: Boolean,
    enabled: Boolean,
    edit: () -> Unit,
    delete: () -> Unit,
    openReminders: () -> Unit,
    reorder: @Composable () -> Unit,
) {
    val remaining = ChronoUnit.DAYS.between(today, item.nextPaymentDate)
    val label = when {
        remaining < 0 -> "Terlambat ${-remaining} hari"
        remaining == 0L -> "Jatuh tempo hari ini"
        else -> "$remaining hari lagi"
    }
    val urgency = if (remaining <= 3) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val progress = 1f - (remaining.toFloat() / item.cycleDays).coerceIn(0f, 1f)
    LedgerRow(
        item.name, subtitle = "$account · Setiap ${item.cycleDays} hari\nMulai ${dateLabel(item.startDate)}",
        onClick = if (enabled) edit else null,
    ) { MoneyText(item.amount) }
    if (blocked) InlineError("Perpanjangan belum tercatat. Ubah tanggal jatuh tempo berikutnya dan periksa riwayat.")
    Text("$label · ${dateLabel(item.nextPaymentDate)}", Modifier.padding(vertical = 8.dp), style = MaterialTheme.typography.titleSmall, color = urgency)
    LinearProgressIndicator(
        progress = { progress }, color = urgency, trackColor = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Siklus ${item.name}" },
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        reorder()
        TextButton(onClick = edit, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) { Text("Ubah") }
        Spacer(Modifier.weight(1f))
        if (reminders.isNotEmpty()) {
            var expanded by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(Icons.Outlined.NotificationsNone, "${reminders.size} pengingat ${item.name}")
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    reminders.forEach { rule ->
                        Text("H-${rule.daysBefore} · ${rule.time}", Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                    }
                    DropdownMenuItem(text = { Text("Kelola pengingat") }, onClick = { expanded = false; openReminders() })
                }
            }
            Text("${reminders.size}", style = MaterialTheme.typography.labelLarge)
        }
        IconButton(onClick = delete, enabled = enabled) {
            Icon(Icons.Outlined.DeleteOutline, "Hapus langganan ${item.name}", tint = MaterialTheme.colorScheme.error)
        }
    }
}

private data class Drag(val id: String, val over: String, val distance: Float)

@Composable
private fun ReorderHandle(
    item: Subscription,
    list: LazyListState,
    enabled: Boolean,
    open: () -> Unit,
    onDrag: (Drag?) -> Unit,
    onDrop: (String) -> Unit,
) {
    val drop by rememberUpdatedState(onDrop)
    IconButton(
        enabled = enabled, onClick = open,
        modifier = Modifier.pointerInput(item.id, enabled) {
            if (!enabled) return@pointerInput
            var distance = 0f
            var target = item.id
            var dragging = false
            try {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        dragging = true
                        distance = 0f
                        target = item.id
                        onDrag(Drag(item.id, target, distance))
                    },
                    onDrag = { pointer, delta ->
                        pointer.consume()
                        distance += delta.y
                        val rows = list.layoutInfo.visibleItemsInfo
                        val source = rows.find { it.key == item.id }
                        if (source != null) {
                            val center = source.offset + source.size / 2f + distance
                            target = rows.filter { it.key is String }.minByOrNull {
                                abs(it.offset + it.size / 2f - center)
                            }?.key as? String ?: item.id
                            onDrag(Drag(item.id, target, distance))
                        }
                    },
                    onDragEnd = { dragging = false; onDrag(null); drop(target) },
                    onDragCancel = { dragging = false; onDrag(null) },
                )
            } finally {
                if (dragging) onDrag(null)
            }
        },
    ) { Icon(Icons.Outlined.DragHandle, "Ubah urutan ${item.name}") }
}

@Composable
private fun OrderSheet(name: String, index: Int, count: Int, busy: Boolean, close: () -> Unit, move: (Int) -> Unit) {
    var target by rememberSaveable { mutableStateOf((index + 1).toString()) }
    val position = target.toIntOrNull()?.takeIf { it in 1..count && it != index + 1 }
    AureusSheet(
        "Ubah urutan", guardDismissal = busy, onDismiss = { if (!busy) close() },
        footer = { PrimaryButton("Pindahkan", { position?.let { move(it - 1) } }, enabled = !busy && position != null) },
    ) {
        SectionLabel(name)
        Note("Posisi ${index + 1} dari $count")
        if (index > 0) LedgerRow("Naik satu posisi", icon = Icons.Outlined.ArrowUpward, onClick = { if (!busy) move(index - 1) })
        if (index < count - 1) LedgerRow("Turun satu posisi", icon = Icons.Outlined.ArrowDownward, onClick = { if (!busy) move(index + 1) })
        OutlinedTextField(
            target, { target = it }, Modifier.fillMaxWidth(), label = { Text("Posisi baru") },
            singleLine = true, enabled = !busy, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            supportingText = { Text("Pilih posisi 1 sampai $count.") },
        )
    }
}

// Combine exact daily rates first. Rounding each subscription separately loses rupiah.
internal fun monthlyEstimate(items: List<Subscription>): BigInteger {
    var numerator = BigInteger.ZERO
    var denominator = BigInteger.ONE
    for (item in items) {
        val cycle = item.cycleDays.toBigInteger()
        val factor = cycle / denominator.gcd(cycle)
        denominator *= factor
        numerator = numerator * factor + item.amount.toBigInteger() * (denominator / cycle)
    }
    return (numerator * 30.toBigInteger() + denominator.shiftRight(1)) / denominator
}
