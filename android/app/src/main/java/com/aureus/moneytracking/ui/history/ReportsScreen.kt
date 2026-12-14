package com.aureus.moneytracking.ui.history

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aureus.moneytracking.contract.CategorySummary
import com.aureus.moneytracking.contract.HistoryQuery
import com.aureus.moneytracking.contract.LedgerState
import com.aureus.moneytracking.contract.TransactionType
import com.aureus.moneytracking.contract.TransactionType.EXPENSE
import com.aureus.moneytracking.contract.TransactionType.INCOME
import com.aureus.moneytracking.platform.BackupFiles
import com.aureus.moneytracking.ui.AppActions
import com.aureus.moneytracking.ui.ScreenState
import com.aureus.moneytracking.ui.design.InlineError
import com.aureus.moneytracking.ui.design.LedgerRow
import com.aureus.moneytracking.ui.design.MoneyText
import com.aureus.moneytracking.ui.design.PrimaryButton
import com.aureus.moneytracking.ui.design.ScreenHeader
import com.aureus.moneytracking.ui.design.SectionLabel
import com.aureus.moneytracking.ui.design.categoryIcon
import com.aureus.moneytracking.ui.design.monthLabel
import com.aureus.moneytracking.ui.design.rupiah
import java.math.BigInteger
import java.math.RoundingMode
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private class CsvRequest(val ready: LedgerState.Ready, val month: YearMonth, val zone: ZoneId)

@Composable
fun ReportsScreen(state: ScreenState, actions: AppActions, bottomPadding: Dp) {
    val month = state.reportMonth
    val context = LocalContext.current
    val files = remember(context) { BackupFiles(context) }
    val scope = rememberCoroutineScope()
    val generation by rememberUpdatedState(state.ready.generation)
    // Keep the requested snapshot out of the Bundle. A recreated picker must not export different data.
    var saving by remember { mutableStateOf<CsvRequest?>(null) }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var status by remember { mutableStateOf<String?>(null) }

    fun runFile(failure: String, block: suspend () -> Unit) {
        if (working) return
        error = null
        status = null
        working = true
        scope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                error = "Akses berkas ditolak. Pilih lokasi lain atau coba simpan CSV."
            } catch (_: Exception) {
                error = failure
            } finally {
                working = false
            }
        }
    }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val request = saving
        saving = null
        if (uri == null) return@rememberLauncherForActivityResult
        when {
            request == null -> error = "Proses terputus. Ulangi penyimpanan CSV."
            request.ready.generation != generation -> error = "Data telah diganti. Ekspor kembali laporan yang ditampilkan."
            else -> runFile("CSV gagal disimpan. Periksa ruang penyimpanan atau pilih lokasi lain.") {
                files.saveCsv(uri, request.ready.snapshot, request.month, request.zone)
                status = "CSV ${monthLabel(request.month)} tersimpan."
            }
        }
    }

    fun export(share: Boolean) {
        if (state.busy || working || saving != null) return
        val request = CsvRequest(state.ready, month, state.zone)
        error = null
        status = null
        if (share) {
            runFile("CSV tidak bisa dibagikan. Coba simpan berkasnya.") {
                val intent = files.shareCsv(request.ready.snapshot, request.month, request.zone)
                if (request.ready.generation == generation) context.startActivity(intent)
                else error = "Data telah diganti. Ekspor kembali laporan yang ditampilkan."
            }
        } else {
            saving = request
            try {
                saver.launch("laporan-$month.csv")
            } catch (_: Exception) {
                saving = null
                error = "Pemilih berkas tidak bisa dibuka. Periksa aplikasi berkas di perangkat ini."
            }
        }
    }

    LedgerList(
        state, month, bottomPadding,
        load = { monthReport(state.snapshot, month, state.now, state.zone) },
        header = { report ->
            Column {
                ScreenHeader("Laporan")
                MonthControl(month, YearMonth.from(state.today), actions::setReportMonth)
                if (report != null) ReportTotals(report)
            }
        },
    ) { report ->
        if (report.count == 0) item(key = "header:empty") {
            Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Belum ada transaksi bulan ini")
                Text("Tidak ada transaksi pada ${monthLabel(month)}. Pilih bulan lain atau ketuk + untuk mencatat transaksi.")
            }
        }
        if (report.hasTransfers) item(key = "header:transfers") {
            Text(
                "Nilai transfer tidak dihitung sebagai pemasukan atau pengeluaran. Biaya transfer masuk pengeluaran.",
                Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (report.count > 0) {
            item(key = "header:expenses") {
                SectionLabel("Pengeluaran per kategori", Modifier.padding(top = 20.dp, bottom = 8.dp))
                if (report.spending.isEmpty()) Text("Belum ada pengeluaran bulan ini.")
            }
            items(report.spending, key = { "category:expense:${it.name}" }) { category ->
                CategoryBar(category, report.expense, EXPENSE) {
                    actions.showHistory(HistoryQuery(month = month, type = EXPENSE, category = category.name))
                }
            }
            item(key = "header:income") {
                SectionLabel("Pemasukan per kategori", Modifier.padding(top = 20.dp, bottom = 8.dp))
                if (report.earnings.isEmpty()) Text("Belum ada pemasukan bulan ini.")
            }
            items(report.earnings, key = { "category:income:${it.name}" }) { category ->
                CategoryBar(category, report.income, INCOME) {
                    actions.showHistory(HistoryQuery(month = month, type = INCOME, category = category.name))
                }
            }
        }
        item(key = "header:export") {
            Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Ekspor CSV")
                Text("Hanya transaksi dan ringkasan ${monthLabel(month)}, bukan periode tanggal gajian.")
                Text(
                    "CSV berisi data keuangan tanpa enkripsi. Bagikan hanya kepada orang yang Anda percaya.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val enabled = report.count > 0 && !state.busy && !working && saving == null
                PrimaryButton("Simpan CSV", onClick = { export(share = false) }, enabled = enabled)
                OutlinedButton(
                    onClick = { export(share = true) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = enabled, shape = MaterialTheme.shapes.medium,
                ) { Text("Bagikan CSV") }
                if (working) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { InlineError(it) }
                status?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            }
        }
    }
}

@Composable
private fun ReportTotals(report: MonthReport) {
    Column(Modifier.padding(top = 12.dp)) {
        SectionLabel("Bersih periode")
        MoneyText(
            report.net, Modifier.fillMaxWidth().testTag("report.net"), signed = true,
            style = MaterialTheme.typography.headlineLarge, align = TextAlign.Start,
        )
        Text("${report.count} transaksi", style = MaterialTheme.typography.bodyMedium)
        report.previousNet?.let { previous ->
            Text(
                "Bersih bulan sebelumnya ${rupiah(previous, signed = true)}",
                Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LedgerRow("Pemasukan", modifier = Modifier.padding(top = 12.dp)) {
            MoneyText(report.income, Modifier.testTag("report.income"), signed = true, color = MaterialTheme.colorScheme.tertiary)
        }
        LedgerRow("Pengeluaran") { MoneyText(-report.expense, Modifier.testTag("report.expense")) }
    }
}

@Composable
private fun CategoryBar(category: CategorySummary, total: BigInteger, type: TransactionType, onClick: () -> Unit) {
    val share = percentage(category.amount, total)
    val progress = if (total.signum() == 0) 0f else category.amount.toBigDecimal()
        .divide(total.toBigDecimal(), 6, RoundingMode.HALF_UP).toFloat().coerceIn(0f, 1f)
    Column {
        LedgerRow(
            category.name, subtitle = "${category.count} transaksi · $share dari total",
            icon = categoryIcon(category.name), onClick = onClick,
        ) {
            MoneyText(
                if (type == EXPENSE) -category.amount else category.amount, signed = type == INCOME,
                color = if (type == INCOME) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp).clearAndSetSemantics {},
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}
