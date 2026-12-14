package com.aureus.moneytracking.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.aureus.moneytracking.contract.ThemeMode
import com.aureus.moneytracking.ui.AppActions
import com.aureus.moneytracking.ui.Page
import com.aureus.moneytracking.ui.ScreenState
import com.aureus.moneytracking.ui.design.*
import com.aureus.moneytracking.ui.updates.UpdateSettings

private enum class Detail { THEME, BACKUP, ABOUT }

@Composable
fun SettingsScreen(state: ScreenState, actions: AppActions) {
    var detail by rememberSaveable { mutableStateOf<Detail?>(null) }
    val scroll = rememberScrollState()
    val close = { detail = null }
    when (detail) {
        Detail.BACKUP -> {
            BackupPage(state.ready, actions, state.busy, onBack = close)
            return
        }
        Detail.ABOUT -> {
            BackHandler(onBack = close)
            About(state.update.installedVersion, close)
            return
        }
        else -> Unit
    }

    val data = state.snapshot
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(scroll).padding(horizontal = PageGutter)) {
        ScreenHeader("Pengaturan", onBack = actions::back)
        SectionLabel("Keuangan", Modifier.padding(top = 20.dp))
        Destination(
            "Kelola kategori", Icons.Outlined.Category,
            "${data.categories.expense.size} pengeluaran, ${data.categories.income.size} pemasukan",
        ) { actions.open(Page.CATEGORIES) }
        Destination("Akun", Icons.Outlined.AccountBalanceWallet, "${data.accounts.size} akun") {
            actions.open(Page.ACCOUNTS)
        }
        Destination("Anggaran", Icons.Outlined.Savings, "Awal bulan pada tanggal ${data.monthStartDay}") {
            actions.open(Page.BUDGETS)
        }
        Destination("Pengingat langganan", Icons.Outlined.Notifications, "${data.notifications.size} aturan pengingat") {
            actions.open(Page.REMINDERS)
        }

        SectionLabel("Aplikasi", Modifier.padding(top = 20.dp))
        Destination("Tema", Icons.Outlined.Palette, data.theme.label) { detail = Detail.THEME }
        Destination("Cadangkan dan pulihkan", Icons.Outlined.SaveAlt, "Simpan atau buka cadangan JSON") {
            detail = Detail.BACKUP
        }
        Destination("Tentang Aureus", Icons.Outlined.Info, "Versi ${state.update.installedVersion}") {
            detail = Detail.ABOUT
        }
        Spacer(Modifier.height(20.dp))
        UpdateSettings(state.update)
        Spacer(Modifier.height(24.dp))
    }
    if (detail == Detail.THEME) {
        AureusSheet("Tema", onDismiss = close) {
            Column(Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    val selected = mode == data.theme
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).selectable(
                            selected = selected, enabled = !state.busy, role = Role.RadioButton,
                            onClick = {
                                if (selected) close() else actions.write("Tema diubah", onCommitted = close) { generation ->
                                    setTheme(mode, generation)
                                }
                            },
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RadioButton(selected, onClick = null, enabled = !state.busy)
                        Text(mode.label)
                    }
                }
            }
        }
    }
}

internal val ThemeMode.label: String
    get() = when (this) {
        ThemeMode.SYSTEM -> "Ikuti sistem"
        ThemeMode.LIGHT -> "Terang"
        ThemeMode.DARK -> "Gelap"
    }

@Composable
private fun Destination(title: String, icon: ImageVector, subtitle: String, open: () -> Unit) {
    LedgerRow(title, subtitle = subtitle, icon = icon, onClick = open) {
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun About(version: String, onBack: () -> Unit) {
    val context = LocalContext.current
    var linkError by remember { mutableStateOf(false) }
    fun open(url: String) {
        linkError = try {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
            false
        } catch (_: ActivityNotFoundException) {
            true
        } catch (_: SecurityException) {
            true
        }
    }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = PageGutter).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ScreenHeader("Tentang Aureus", onBack = onBack)
        Text("Versi $version", style = MaterialTheme.typography.titleMedium)
        SupportingText("Aureus adalah aplikasi sumber terbuka untuk mencatat keuangan pribadi.")

        SectionLabel("Data dan privasi", Modifier.padding(top = 12.dp))
        SupportingText(
            "Anda bisa mencatat transaksi tanpa internet. Aureus menyimpan data keuangan di perangkat ini. " +
                "Simpan cadangan sebelum mengganti perangkat atau menghapus aplikasi.",
        )
        SupportingText("Saat memeriksa pembaruan, Aureus menghubungi GitHub tanpa mengirim data keuangan.")
        SupportingText(
            "Jika Anda memilih input suara, layanan pengenal ucapan di perangkat bisa mengirim audio ke server penyedia layanan.",
        )

        SectionLabel("Proyek dan pembuat", Modifier.padding(top = 12.dp))
        LedgerRow(
            "Aureus di GitHub", subtitle = "Kode sumber dan laporan masalah",
            onClick = { open("https://github.com/ratatulieoi/aureus-mobile") },
        ) { Icon(Icons.Outlined.OpenInNew, "Buka tautan eksternal") }
        LedgerRow("Instagram", subtitle = "@rmeydani_", onClick = { open("https://instagram.com/rmeydani_") }) {
            Icon(Icons.Outlined.OpenInNew, "Buka tautan eksternal")
        }
        if (linkError) InlineError("Tautan tidak bisa dibuka. Pastikan ada peramban di perangkat ini.")
    }
}

@Composable
internal fun SupportingText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
