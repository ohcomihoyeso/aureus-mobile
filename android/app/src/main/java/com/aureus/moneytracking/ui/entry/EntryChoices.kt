package com.aureus.moneytracking.ui.entry

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aureus.moneytracking.contract.*
import com.aureus.moneytracking.domain.Categories
import com.aureus.moneytracking.domain.LedgerQueries
import com.aureus.moneytracking.ui.Page
import com.aureus.moneytracking.ui.ScreenState
import com.aureus.moneytracking.ui.design.*
import com.aureus.moneytracking.ui.subscriptions.DayField
import com.aureus.moneytracking.ui.subscriptions.dayText
import com.aureus.moneytracking.ui.subscriptions.parseDay
import java.time.LocalDate

internal enum class Picker { Category, Source, Destination, Date, Patterns, Discard, Delete }

internal val TransactionType.label: String
    get() = when (this) {
        TransactionType.EXPENSE -> "Pengeluaran"
        TransactionType.INCOME -> "Pemasukan"
        TransactionType.TRANSFER -> TRANSFER_CATEGORY
    }

@Composable
internal fun TypeSelector(selected: TransactionType, enabled: Boolean, onSelect: (TransactionType) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val stack = LocalDensity.current.fontScale > 1.25f
    val types = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)
    val container = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(colors.surfaceContainer).selectableGroup()
    val option: @Composable (TransactionType, Modifier) -> Unit = { type, modifier ->
            val active = type == selected
            Box(
                modifier
                    .clip(MaterialTheme.shapes.medium)
                    .background(if (active) colors.inverseSurface else colors.surfaceContainer)
                    .selectable(active, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(type) })
                    .heightIn(min = 48.dp).padding(vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(type.label, textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium,
                    color = if (active) colors.inverseOnSurface else colors.onSurfaceVariant)
            }
    }
    if (stack) Column(container) { types.forEach { option(it, Modifier.fillMaxWidth()) } }
    else Row(container) {
        types.forEach { option(it, Modifier.weight(if (it == TransactionType.TRANSFER) 0.86f else 1.1f)) }
    }
}

@Composable
internal fun EntryDetails(
    state: ScreenState,
    form: EntryForm,
    original: Transaction?,
    locked: Boolean,
    onPick: (Picker) -> Unit,
    onManage: (Page) -> Unit,
) {
    val accounts = state.snapshot.accounts
    val source = accounts.find { it.id == form.accountId }
    val destination = accounts.find { it.id == form.toAccountId }
    val categories = Categories.list(state.snapshot.categories, form.type)
    val available = form.category in categories
    val retained = original?.type == form.type && original.category == form.category
    if (!form.transfer) {
        val subtitle = when {
            form.category.isEmpty() && categories.isEmpty() -> "Tambahkan kategori untuk ${form.type.label.lowercase()}."
            form.category.isEmpty() || available -> null
            retained -> "Kategori lama transaksi ini"
            else -> "Kategori ini sudah dihapus."
        }
        LedgerRow(
            title = form.category.ifEmpty { "Pilih kategori" },
            subtitle = subtitle,
            icon = categoryIcon(form.category),
            onClick = if (locked || state.busy) null else ({ onPick(Picker.Category) }),
        ) {
            if (!locked) Icon(Icons.Outlined.ExpandMore, if (form.category.isEmpty()) null else "Ubah kategori")
        }
        if (!available && (locked || categories.isEmpty())) {
            TextButton(onClick = { onManage(Page.CATEGORIES) }, enabled = !state.busy) { Text("Kelola kategori") }
        }
    }
    val date = when (form.date) {
        state.today -> "Hari ini"
        state.today.minusDays(1) -> "Kemarin"
        else -> dateLabel(form.date)
    }
    if (form.transfer) {
        LedgerRow(source?.name ?: "Pilih akun asal", subtitle = "Dari", icon = Icons.Outlined.AccountBalanceWallet,
            onClick = if (state.busy) null else ({ onPick(Picker.Source) })) {
            Icon(Icons.Outlined.ExpandMore, "Akun asal")
        }
        val needsAccount = accounts.size < 2
        LedgerRow(
            title = destination?.name ?: if (needsAccount) "Tambah akun tujuan" else "Pilih akun tujuan",
            subtitle = "Ke", icon = Icons.Outlined.AccountBalanceWallet,
            onClick = if (state.busy) null else ({ if (needsAccount) onManage(Page.ACCOUNTS) else onPick(Picker.Destination) }),
        ) { Icon(Icons.Outlined.ExpandMore, "Akun tujuan") }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (!form.transfer) {
            TextButton(
                onClick = { onPick(Picker.Source) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                enabled = !state.busy, contentPadding = PaddingValues(4.dp),
            ) {
                Icon(Icons.Outlined.AccountBalanceWallet, "Akun", Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(source?.name ?: "Pilih akun")
            }
            VerticalDivider(Modifier.height(20.dp))
        }
        TextButton(
            onClick = { onPick(Picker.Date) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            enabled = !state.busy, contentPadding = PaddingValues(4.dp),
        ) {
            Icon(Icons.Outlined.DateRange, "Tanggal transaksi", Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(date)
        }
    }
    if (form.date > state.today) {
        Text(
            if (original?.date?.atZone(state.zone)?.toLocalDate() == form.date) "Tanggal asli dari impor."
            else "Pilih hari ini atau tanggal sebelumnya.", style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
internal fun ChoiceSheet(
    picker: Picker,
    state: ScreenState,
    form: EntryForm,
    original: Transaction?,
    onChange: (EntryForm) -> Unit,
    onManage: (Page) -> Unit,
    dismiss: () -> Unit,
) {
    val category = picker == Picker.Category
    val destination = picker == Picker.Destination
    val title = when {
        category -> "Pilih kategori"
        destination -> "Akun tujuan"
        form.transfer -> "Akun asal"
        else -> "Pilih akun"
    }
    AureusSheet(
        title, onDismiss = dismiss,
        footer = {
            TextButton(onClick = { onManage(if (category) Page.CATEGORIES else Page.ACCOUNTS) }) {
                Text(if (category) "Kelola kategori" else "Kelola akun")
            }
        },
    ) {
        if (category) {
            val names = Categories.list(state.snapshot.categories, form.type)
            val legacy = original?.takeIf { it.type == form.type && it.category !in names }?.category
            (listOfNotNull(legacy) + names).forEach { name ->
                LedgerRow(name, subtitle = if (name == legacy) "Kategori asli" else null, icon = categoryIcon(name),
                    onClick = { onChange(form.copy(category = name)) }) {
                    if (name == form.category) Icon(Icons.Outlined.Check, "Dipilih")
                }
            }
        } else {
            state.snapshot.accounts.filterNot { destination && it.id == form.accountId }.forEach { account ->
                LedgerRow(account.name, icon = Icons.Outlined.AccountBalanceWallet, onClick = {
                    onChange(if (destination) form.copy(toAccountId = account.id)
                    else form.copy(accountId = account.id, toAccountId = form.toAccountId?.takeUnless { it == account.id }))
                }) {
                    if (account.id == (if (destination) form.toAccountId else form.accountId)) Icon(Icons.Outlined.Check, "Dipilih")
                }
            }
        }
    }
}

@Composable
internal fun DateSheet(form: EntryForm, today: LocalDate, onPick: (LocalDate) -> Unit, dismiss: () -> Unit) {
    var raw by rememberSaveable { mutableStateOf(dayText(minOf(form.date, today))) }
    val custom = remember(raw) { parseDay(raw) }
    AureusSheet("Tanggal transaksi", onDismiss = dismiss) {
        listOf(today to "Hari ini", today.minusDays(1) to "Kemarin").forEach { (day, label) ->
            LedgerRow(label, subtitle = dateLabel(day), onClick = { onPick(day) }) {
                if (day == form.date) Icon(Icons.Outlined.Check, "Dipilih")
            }
        }
        DayField("Tanggal lain", raw, today, enabled = true) { raw = it }
        if (custom != null && custom > today) InlineError("Pilih hari ini atau tanggal sebelumnya.")
        PrimaryButton("Gunakan tanggal", onClick = { custom?.let(onPick) }, enabled = custom != null && custom <= today)
    }
}

@Composable
internal fun PatternsSheet(
    state: ScreenState,
    form: EntryForm,
    locked: Boolean,
    onChange: (EntryForm) -> Unit,
    dismiss: () -> Unit,
) {
    val data = state.snapshot
    val recent = remember(data, form.type, form.category) { LedgerQueries.recent(data, form.type, form.category) }
    val pins = data.templates.filter { !locked || it.type == form.type && it.category == form.category }.take(10)
    AureusSheet("Gunakan lagi", onDismiss = dismiss) {
        if (pins.isNotEmpty()) {
            SectionLabel("Favorit")
            pins.forEach { item ->
                LedgerRow(item.description, subtitle = "${item.type.label} · ${item.category}", icon = Icons.Outlined.PushPin,
                    onClick = { onChange(item.form(form.date)) }) { MoneyText(item.amount) }
            }
        }
        SectionLabel("Gunakan transaksi sebelumnya")
        if (form.category.isEmpty()) Text("Pilih kategori untuk melihat transaksi sebelumnya.")
        else if (recent.isEmpty()) Text("Belum ada transaksi sebelumnya")
        recent.forEach { item ->
            LedgerRow(item.description, subtitle = dateLabel(item.date.atZone(state.zone).toLocalDate()),
                onClick = { onChange(form.copy(amount = item.amount.toString(), description = item.description)) }) {
                MoneyText(item.amount)
            }
        }
    }
}
