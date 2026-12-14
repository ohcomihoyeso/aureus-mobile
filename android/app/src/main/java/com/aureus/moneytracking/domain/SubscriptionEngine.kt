package com.aureus.moneytracking.domain

import com.aureus.moneytracking.contract.*
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

internal data class RenewalResult(val snapshot: LedgerSnapshot, val blocked: List<String>)

internal object SubscriptionEngine {
    private const val MAX_RENEWALS = 1_000
    private val colors = listOf(
        "bg-red-200 text-red-800", "bg-blue-200 text-blue-800", "bg-green-200 text-green-800",
        "bg-yellow-200 text-yellow-800", "bg-purple-200 text-purple-800", "bg-pink-200 text-pink-800",
    )

    fun add(
        snapshot: LedgerSnapshot,
        draft: SubscriptionDraft,
        id: String,
        transactionId: String,
        now: Instant,
        zone: ZoneId,
    ): LedgerSnapshot {
        val next = CalendarDates.plus(draft.startDate, draft.cycleDays.toLong())
            ?: invalid("nextPaymentDate", "Tanggal jatuh tempo tidak valid")
        val subscription = Subscription(
            id, draft.name.jsTrim(), draft.amount, draft.startDate, draft.cycleDays, next,
            colors[snapshot.subscriptions.size % colors.size], draft.accountId,
        )
        val transactions = if (draft.createTransactionNow && draft.amount > 0) {
            // Unlike manual entry, the first payment can be on a future start date.
            val clock = now.truncatedTo(ChronoUnit.MILLIS).atZone(zone).toLocalTime()
            val at = paymentTime(draft.startDate, clock, zone)
            val first = Transaction(
                transactionId, TransactionType.EXPENSE, draft.amount, "Langganan",
                "Langganan Baru: ${subscription.name}", at, draft.accountId,
            )
            listOf(first) + snapshot.transactions
        } else snapshot.transactions
        return snapshot.copy(subscriptions = snapshot.subscriptions + subscription, transactions = transactions).checked()
    }

    fun update(snapshot: LedgerSnapshot, subscription: Subscription): LedgerSnapshot {
        val index = snapshot.subscriptionIndex(subscription.id)
        val subscriptions = snapshot.subscriptions.toMutableList()
        subscriptions[index] = subscription.copy(name = subscription.name.jsTrim())
        return snapshot.copy(subscriptions = subscriptions).checked()
    }

    fun delete(snapshot: LedgerSnapshot, id: String): LedgerSnapshot {
        val index = snapshot.subscriptionIndex(id)
        val subscriptions = snapshot.subscriptions.toMutableList().apply { removeAt(index) }
        val notifications = snapshot.notifications.map { it.copy(subscriptionIds = it.subscriptionIds - id) }
        return snapshot.copy(subscriptions = subscriptions, notifications = notifications).checked()
    }

    fun reorder(snapshot: LedgerSnapshot, activeId: String, overId: String): LedgerSnapshot {
        val from = snapshot.subscriptionIndex(activeId)
        val to = snapshot.subscriptionIndex(overId)
        val subscriptions = snapshot.subscriptions.toMutableList()
        subscriptions.add(to, subscriptions.removeAt(from))
        return snapshot.copy(subscriptions = subscriptions).checked()
    }

    private fun LedgerSnapshot.subscriptionIndex(id: String): Int = subscriptions.indexOfFirst { it.id == id }.also {
        if (it < 0) invalid("id", "Langganan tidak ditemukan")
    }

    fun addNotification(snapshot: LedgerSnapshot, id: String, draft: NotificationDraft): LedgerSnapshot {
        val rule = snapshot.notification(id, draft, original = null)
        return snapshot.copy(notifications = snapshot.notifications + rule).checked()
    }

    fun updateNotification(snapshot: LedgerSnapshot, id: String, draft: NotificationDraft): LedgerSnapshot {
        val index = snapshot.notificationIndex(id)
        val notifications = snapshot.notifications.toMutableList()
        notifications[index] = snapshot.notification(id, draft, notifications[index])
        return snapshot.copy(notifications = notifications).checked()
    }

    fun deleteNotification(snapshot: LedgerSnapshot, id: String): LedgerSnapshot {
        val index = snapshot.notificationIndex(id)
        val notifications = snapshot.notifications.toMutableList().apply { removeAt(index) }
        return snapshot.copy(notifications = notifications).checked()
    }

    private fun LedgerSnapshot.notificationIndex(id: String): Int = notifications.indexOfFirst { it.id == id }.also {
        if (it < 0) invalid("id", "Notifikasi tidak ditemukan")
    }

    private fun LedgerSnapshot.notification(id: String, draft: NotificationDraft, original: AppNotification?): AppNotification {
        val rule = AppNotification(id, draft.title.jsTrim(), draft.message.jsTrim(), draft.daysBefore, draft.time, draft.subscriptionIds)
        fun sameContent(other: AppNotification) = other.title == rule.title && other.message == rule.message &&
            other.daysBefore == rule.daysBefore && other.time == rule.time

        // Assignment-only edits must still work for identical rules retained from a backup.
        if ((original == null || !sameContent(original)) && notifications.any(::sameContent)) {
            invalid("notifications", "Notifikasi ini sudah ada")
        }
        return rule
    }

    private fun LedgerSnapshot.checked(): LedgerSnapshot = frozen().also { validateLedger(it) }

    private fun paymentTime(day: LocalDate, time: LocalTime, zone: ZoneId): Instant {
        val at = day.atTime(time).atZone(zone)
        if (at.toLocalDate() != day) invalid("date", "Tanggal tidak tersedia di zona waktu ini")
        return validateInstant(at.toInstant())
    }

    fun reconcile(snapshot: LedgerSnapshot, now: Instant, zone: ZoneId): RenewalResult {
        validateLedger(snapshot)
        val today = now.atZone(zone).toLocalDate()
        val blocked = mutableListOf<String>()
        val additions = mutableListOf<Transaction>()
        val ids = snapshot.transactions.mapTo(mutableSetOf()) { it.id }
        val subscriptions = snapshot.subscriptions.map { subscription ->
            var due = subscription.nextPaymentDate
            if (due > today) return@map subscription
            val planned = mutableListOf<Transaction>()
            var occurrences = 0
            while (due <= today && occurrences < MAX_RENEWALS) {
                val next = CalendarDates.plus(due, subscription.cycleDays.toLong()) ?: break
                val at = try {
                    paymentTime(due, LocalTime.NOON, zone)
                } catch (_: BackupValidationException) {
                    break
                }
                if (subscription.amount > 0) {
                    planned += Transaction(
                        "renewal_${subscription.id}_$due", TransactionType.EXPENSE, subscription.amount,
                        "Langganan", "Perpanjangan: ${subscription.name}", at, subscription.accountId,
                    )
                }
                occurrences++
                due = next
            }
            // Do not publish partial charges or advance a checkpoint that is still overdue.
            if (due <= today) {
                blocked += subscription.id
                subscription
            } else {
                additions += planned.filter { ids.add(it.id) }
                subscription.copy(nextPaymentDate = due)
            }
        }
        val result = snapshot.copy(transactions = additions + snapshot.transactions, subscriptions = subscriptions)
        return RenewalResult(result.frozen(), immutable(blocked))
    }
}
