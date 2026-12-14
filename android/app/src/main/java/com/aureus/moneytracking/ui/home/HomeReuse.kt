package com.aureus.moneytracking.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aureus.moneytracking.contract.Transaction
import com.aureus.moneytracking.contract.TransactionTemplate
import com.aureus.moneytracking.contract.TransactionType
import com.aureus.moneytracking.contract.TransactionType.EXPENSE
import com.aureus.moneytracking.contract.TransactionType.INCOME
import com.aureus.moneytracking.ui.AppActions
import com.aureus.moneytracking.ui.EntryRequest
import com.aureus.moneytracking.ui.design.LedgerRow
import com.aureus.moneytracking.ui.design.MoneyText
import com.aureus.moneytracking.ui.design.categoryIcon
import com.aureus.moneytracking.ui.design.dateLabel
import java.math.BigInteger
import java.time.ZoneId

@Composable
internal fun HomeAmount(type: TransactionType, amount: BigInteger, fee: Long = 0) {
    Column(horizontalAlignment = Alignment.End) {
        MoneyText(
            if (type == EXPENSE) amount.negate() else amount,
            signed = type == INCOME,
            color = if (type == INCOME) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
        )
        if (fee > 0) {
            Text("Biaya transfer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MoneyText(fee.toBigInteger().negate(), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun HomeFavorite(template: TransactionTemplate, busy: Boolean, actions: AppActions) {
    Column {
        LedgerRow(
            template.description,
            subtitle = template.category,
            icon = categoryIcon(template.category),
            onClick = { actions.entry(EntryRequest.Favorite(template.id)) },
        ) { HomeAmount(template.type, template.amount.toBigInteger(), template.fee) }
        TextButton(
            onClick = {
                val id = template.id
                actions.write("Favorit dilepas") { generation -> deleteTemplate(id, generation) }
            },
            enabled = !busy,
            modifier = Modifier.heightIn(min = 48.dp).align(Alignment.End),
        ) {
            Text("Lepas favorit")
        }
    }
}

@Composable
internal fun HomeRecent(transaction: Transaction, zone: ZoneId, busy: Boolean, actions: AppActions) {
    Column {
        LedgerRow(
            transaction.description,
            subtitle = "${transaction.category} · ${dateLabel(transaction.date.atZone(zone).toLocalDate())}",
            icon = categoryIcon(transaction.category),
            onClick = { actions.entry(EntryRequest.Edit(transaction.id)) },
        ) { HomeAmount(transaction.type, transaction.amount.toBigInteger(), transaction.fee) }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = { actions.entry(EntryRequest.Repeat(transaction.id)) },
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Ulangi") }
            TextButton(
                onClick = {
                    val id = transaction.id
                    actions.write("Transaksi dijadikan favorit") { generation -> pinTransaction(id, generation) }
                },
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(Icons.Outlined.PushPin, null, Modifier.size(18.dp))
                Text("Favoritkan", Modifier.padding(start = 4.dp))
            }
        }
    }
}
