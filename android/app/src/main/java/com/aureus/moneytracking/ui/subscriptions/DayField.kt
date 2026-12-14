package com.aureus.moneytracking.ui.subscriptions

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.DialogInterface
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aureus.moneytracking.domain.INDONESIAN
import com.aureus.moneytracking.ui.design.dateLabel
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

private val dayFormat = DateTimeFormatter.ofPattern("ddMMuuuu").withResolverStyle(ResolverStyle.STRICT)
internal fun dayText(date: LocalDate): String = date.format(dayFormat)
internal fun parseDay(text: String): LocalDate? = try {
    LocalDate.parse(text, dayFormat).takeIf { it.year in 1..9999 }
} catch (_: DateTimeParseException) {
    null
}

@Composable
internal fun DayField(label: String, text: String, fallback: LocalDate, enabled: Boolean, change: (String) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val date = remember(text) { parseDay(text) }
    OutlinedTextField(
        text, change, Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
        label = { Text(label) }, isError = date == null,
        supportingText = { Text(if (date == null) "Isi tanggal yang valid. Contoh: 17082026." else dateLabel(date)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        trailingIcon = {
            IconButton(onClick = { focus.clearFocus(); picking = true }, enabled = enabled) {
                Icon(Icons.Outlined.CalendarMonth, "Pilih ${label.lowercase(INDONESIAN)}")
            }
        },
    )
    if (picking) {
        val context = pickerContext()
        val initial = date ?: fallback
        DisposableEffect(context) {
            val picker = DatePickerDialog(
                context, { _, year, month, day -> change(dayText(LocalDate.of(year, month + 1, day))) },
                initial.year, initial.monthValue - 1, initial.dayOfMonth,
            )
            picker.setOnDismissListener { picking = false }
            picker.show()
            picker.getButton(DialogInterface.BUTTON_POSITIVE)?.text = "Pilih tanggal"
            onDispose { picker.setOnDismissListener(null); picker.dismiss() }
        }
    }
}

@Composable
internal fun TimeField(time: String, enabled: Boolean, change: (String) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    OutlinedButton(
        onClick = { focus.clearFocus(); picking = true }, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Icon(Icons.Outlined.Schedule, null)
        Spacer(Modifier.width(8.dp))
        Text("Waktu $time")
    }
    if (picking) {
        val context = pickerContext()
        DisposableEffect(context) {
            val initial = LocalTime.parse(time)
            val picker = TimePickerDialog(
                context, { _, hour, minute -> change(LocalTime.of(hour, minute).toString()) },
                initial.hour, initial.minute, true,
            )
            picker.setOnDismissListener { picking = false }
            picker.show()
            picker.getButton(DialogInterface.BUTTON_POSITIVE)?.text = "Gunakan waktu"
            onDispose { picker.setOnDismissListener(null); picker.dismiss() }
        }
    }
}

@Composable
private fun pickerContext(): Context {
    val base = LocalContext.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return remember(base, dark) {
        val theme = if (dark) android.R.style.Theme_Material else android.R.style.Theme_Material_Light
        ContextThemeWrapper(base, theme).apply {
            applyOverrideConfiguration(Configuration().apply { setLocale(INDONESIAN) })
        }
    }
}
