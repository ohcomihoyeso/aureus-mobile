package com.aureus.moneytracking.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aureus.moneytracking.ui.ScreenState
import com.aureus.moneytracking.ui.design.InlineError
import com.aureus.moneytracking.ui.design.LedgerRow
import com.aureus.moneytracking.ui.design.PageGutter
import com.aureus.moneytracking.ui.design.monthLabel
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun <T : Any> LedgerList(
    state: ScreenState,
    selection: Any,
    bottomPadding: Dp,
    load: () -> T,
    header: @Composable (T?) -> Unit,
    content: LazyListScope.(T) -> Unit,
) {
    var attempt by remember { mutableIntStateOf(0) }
    val result = remember(state.snapshot, state.zone, state.today, selection, attempt) {
        mutableStateOf<Result<T>?>(null)
    }
    LaunchedEffect(result) {
        result.value = try {
            Result.success(withContext(Dispatchers.Default) { load() })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Result.failure(IllegalStateException())
        }
    }
    val loaded = result.value
    val data = loaded?.getOrNull()
    val position = rememberSaveable(selection, saver = LazyListState.Saver) { LazyListState() }
    // A temporary one-row list must not clamp the saved position while a tab reloads.
    val pendingPosition = rememberLazyListState()
    LazyColumn(
        state = if (data == null) pendingPosition else position,
        modifier = Modifier.fillMaxSize().windowInsetsPadding(
            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        ).imePadding(),
        contentPadding = PaddingValues(start = PageGutter, end = PageGutter, bottom = bottomPadding + 16.dp),
    ) {
        item(key = "header:controls") { header(data) }
        when {
            data != null -> content(data)
            loaded == null -> item(key = "header:loading") { LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 20.dp)) }
            else -> item(key = "header:error") {
                InlineError("Data transaksi tidak dapat ditampilkan.", Modifier.padding(top = 20.dp)) { attempt++ }
            }
        }
    }
}

@Composable
internal fun MonthControl(
    month: YearMonth?,
    current: YearMonth,
    onMonth: (YearMonth) -> Unit,
    onAll: (() -> Unit)? = null,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val base = month ?: current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onMonth(base.minusMonths(1)) }, enabled = base > YearMonth.of(1, 1)) {
            Icon(Icons.Outlined.ChevronLeft, "Bulan sebelumnya")
        }
        TextButton(onClick = { picking = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            Text(month?.let(::monthLabel) ?: "Semua bulan", Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium)
            Icon(Icons.Outlined.ExpandMore, null)
        }
        IconButton(onClick = { onMonth(base.plusMonths(1)) }, enabled = base < YearMonth.of(9999, 12)) {
            Icon(Icons.Outlined.ChevronRight, "Bulan berikutnya")
        }
    }
    if (!picking) return
    var year by rememberSaveable { mutableIntStateOf(base.year) }
    var years by rememberSaveable { mutableStateOf(false) }
    fun pick(value: YearMonth) {
        picking = false
        onMonth(value)
    }
    AlertDialog(
        onDismissRequest = { if (years) years = false else picking = false },
        title = { Text(if (years) "Pilih tahun" else "Pilih bulan") },
        text = {
            if (years) {
                LazyColumn(state = rememberLazyListState((9999 - year - 2).coerceAtLeast(0))) {
                    items(9999) { index ->
                        val value = 9999 - index
                        Choice(value.toString(), value == year) {
                            year = value
                            years = false
                        }
                    }
                }
            } else {
                LazyColumn {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { year-- }, enabled = year > 1) {
                                Icon(Icons.Outlined.ChevronLeft, "Tahun sebelumnya")
                            }
                            TextButton(onClick = { years = true }, modifier = Modifier.weight(1f)) {
                                Text(year.toString(), style = MaterialTheme.typography.titleMedium)
                                Icon(Icons.Outlined.ExpandMore, null)
                            }
                            IconButton(onClick = { year++ }, enabled = year < 9999) {
                                Icon(Icons.Outlined.ChevronRight, "Tahun berikutnya")
                            }
                        }
                    }
                    if (onAll != null) item {
                        Choice("Semua bulan", month == null) {
                            picking = false
                            onAll()
                        }
                    }
                    items(12) { index ->
                        val value = YearMonth.of(year, index + 1)
                        Choice(monthLabel(value), month == value) { pick(value) }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = { pick(current) }) { Text("Bulan ini") } },
        confirmButton = { TextButton(onClick = { picking = false }) { Text("Batal") } },
    )
}

@Composable
internal fun Choice(label: String, active: Boolean, onClick: () -> Unit) {
    LedgerRow(label, modifier = Modifier.semantics { selected = active }, onClick = onClick) {
        if (active) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.primary)
    }
}
