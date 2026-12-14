package com.aureus.moneytracking.ui.subscriptions

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aureus.moneytracking.contract.DEFAULT_ACCOUNT_ID
import com.aureus.moneytracking.contract.Subscription
import com.aureus.moneytracking.contract.SubscriptionDraft
import com.aureus.moneytracking.domain.AmountExpression
import com.aureus.moneytracking.domain.CalendarDates
import com.aureus.moneytracking.domain.jsTrim
import com.aureus.moneytracking.ui.AppActions
import com.aureus.moneytracking.ui.ScreenState
import com.aureus.moneytracking.ui.design.*
import java.time.LocalDate

@Composable
internal fun SubscriptionEditor(
    state: ScreenState,
    actions: AppActions,
    original: Subscription?,
    close: () -> Unit,
) {
    val generation = rememberSaveable { state.ready.generation }
    val initialStart = rememberSaveable { (original?.startDate ?: state.today).toEpochDay() }
    var name by rememberSaveable { mutableStateOf(original?.name.orEmpty()) }
    var cost by rememberSaveable { mutableStateOf(original?.amount?.toString().orEmpty()) }
    var cycle by rememberSaveable { mutableStateOf((original?.cycleDays ?: 30).toString()) }
    var startText by rememberSaveable { mutableStateOf(dayText(LocalDate.ofEpochDay(initialStart))) }
    // If reconciliation advances an untouched checkpoint while this sheet is open, keep the new date.
    var chosenDue by rememberSaveable { mutableStateOf<String?>(null) }
    var accountId by rememberSaveable { mutableStateOf(original?.accountId ?: DEFAULT_ACCOUNT_ID) }
    var firstPayment by rememberSaveable { mutableStateOf(true) }
    val start = parseDay(startText)
    val days = cycle.toIntOrNull()?.takeIf { it in 1..36_600 && cycle.all(Char::isDigit) }
    val amount = subscriptionAmount(cost)
    val dueText = original?.let { chosenDue ?: dayText(it.nextPaymentDate) }
    val due = if (dueText != null) parseDay(dueText) else if (start != null && days != null) {
        CalendarDates.plus(start, days.toLong())
    } else null
    val account = state.snapshot.accounts.firstOrNull { it.id == accountId }
    val validName = name.jsTrim().length in 1..100
    val validDates = start != null && due != null && due >= start
    val valid = validName && amount != null && days != null && validDates && account != null
    val dirty = name != original?.name.orEmpty() || cost != original?.amount?.toString().orEmpty() ||
        cycle != (original?.cycleDays ?: 30).toString() || start?.toEpochDay() != initialStart ||
        chosenDue != null || accountId != (original?.accountId ?: DEFAULT_ACCOUNT_ID) || !firstPayment
    val enabled = !state.busy && generation == state.ready.generation
    EditorSheet(
        title = if (original == null) "Tambah langganan" else "Ubah langganan",
        busy = state.busy,
        dirty = dirty,
        valid = enabled && valid,
        close = close,
        save = save@{
            val price = subscriptionAmount(cost) ?: return@save
            if (!enabled || !valid || start == null || due == null || days == null) return@save
            if (original == null) {
                val draft = SubscriptionDraft(name, price, start, days, accountId, firstPayment && price > 0)
                actions.write("Langganan ditambahkan", onCommitted = close) {
                    addSubscription(draft, generation)
                }
            } else {
                val edited = original.copy(
                    name = name, amount = price, startDate = start, nextPaymentDate = due,
                    cycleDays = days, accountId = accountId,
                )
                actions.write("Langganan diperbarui", onCommitted = close) {
                    updateSubscription(edited, generation)
                }
            }
        },
    ) {
        val focus = LocalFocusManager.current
        OutlinedTextField(
            name, { name = it }, Modifier.fillMaxWidth(), enabled = enabled,
            label = { Text("Nama layanan") }, singleLine = true,
            isError = name.isNotEmpty() && !validName,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )
        if (name.isNotEmpty() && !validName) InlineError("Isi nama layanan, maksimal 100 karakter.")
        OutlinedTextField(
            cost, { cost = it }, Modifier.fillMaxWidth(), enabled = enabled,
            label = { Text("Biaya (Rp)") }, singleLine = true,
            isError = cost.isNotEmpty() && amount == null,
            supportingText = {
                Text(when {
                    cost.isEmpty() -> "Isi 0 untuk layanan gratis."
                    amount == null -> "Masukkan biaya dalam rupiah bulat, maksimal 15 digit."
                    else -> "${rupiah(amount)} per siklus"
                })
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            cycle, { cycle = it }, Modifier.fillMaxWidth(), enabled = enabled,
            label = { Text("Siklus (hari)") }, singleLine = true, isError = days == null,
            supportingText = { Text(if (days == null) "Isi 1 sampai 36.600 hari." else "Berulang setiap $days hari.") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        )
        DayField("Tanggal mulai", startText, state.today, enabled) { startText = it }
        if (original != null && dueText != null) {
            DayField("Jatuh tempo berikutnya", dueText, original.nextPaymentDate, enabled) { chosenDue = it }
            Note("Mengubah siklus tidak menggeser jatuh tempo ini. Transaksi lama tetap sama.")
        } else if (start != null && days != null) {
            if (due == null) InlineError("Pilih tanggal mulai yang lebih awal atau siklus yang lebih pendek.")
            else Text("Perpanjangan pertama pada ${dateLabel(due)}.", style = MaterialTheme.typography.titleMedium)
        }
        if (due != null && start != null && due < start) InlineError("Jatuh tempo tidak boleh sebelum tanggal mulai.")
        if (validDates && due != null && due <= state.today && amount != null && amount > 0) {
            Note("Tanggal ini sudah jatuh tempo. Aureus juga akan mencatat perpanjangan yang terlewat sampai hari ini.")
        }
        SectionLabel("Akun pembayaran")
        Column(Modifier.selectableGroup()) {
            state.snapshot.accounts.forEach { item ->
                val selected = accountId == item.id
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                        selected, enabled = enabled, role = Role.RadioButton, onClick = { accountId = item.id },
                    ),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    RadioButton(selected, onClick = null, enabled = enabled)
                    Text(item.name)
                }
            }
        }
        if (account == null) InlineError("Akun ini sudah dihapus. Pilih akun lain.")
        if (original == null) {
            val canPay = amount != 0L && enabled
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                    value = firstPayment && amount != 0L, enabled = canPay, role = Role.Checkbox,
                    onValueChange = { firstPayment = it },
                ),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Checkbox(firstPayment && amount != 0L, onCheckedChange = null, enabled = canPay)
                Text("Catat pembayaran pertama", style = MaterialTheme.typography.titleMedium)
            }
        }
        when {
            amount == 0L -> Note("Jadwal tetap berulang. Aureus tidak mencatat transaksi Rp0.")
            original == null && firstPayment && amount != null && start != null && account != null ->
                Note("Aureus mencatat pengeluaran ${rupiah(amount)} di akun ${account.name} pada ${dateLabel(start)}. Tidak ada uang yang ditransfer.")
            original == null && !firstPayment -> Note("Aureus hanya mencatat pengeluaran saat langganan diperpanjang.")
            else -> Note("Aureus mencatat pengeluaran saat jatuh tempo, tanpa membayar layanan secara otomatis.")
        }
    }
}

internal fun subscriptionAmount(raw: String): Long? =
    raw.takeIf { it.all { digit -> digit in '0'..'9' } }?.let { AmountExpression.evaluate(it, allowZero = true) }
