package com.financetracker.app.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.financetracker.app.MainActivity
import com.financetracker.app.R
import com.financetracker.app.data.AppDatabase
import com.financetracker.app.data.entity.RecurringItem
import com.financetracker.app.ui.components.formatRupiah
import com.financetracker.app.ui.components.todayEpochDay
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class ReminderReceiver @JvmOverloads constructor(
  private val coroutineContext: CoroutineContext = Dispatchers.IO,
  private val dbProvider: (Context) -> AppDatabase = { AppDatabase.getInstance(it) }
) : BroadcastReceiver() {

  private val receiverScope = CoroutineScope(SupervisorJob() + coroutineContext)
  var lastJob: kotlinx.coroutines.Job? = null
    internal set

  override fun onReceive(context: Context, intent: Intent) {
    when (intent.action) {
      ReminderScheduler.ACTION_FIRE -> {
        val itemId = intent.getLongExtra(ReminderScheduler.EXTRA_ITEM_ID, -1L)
        if (itemId < 0) return
        val pendingResult = goAsync()
        lastJob = receiverScope.launch {
          try {
            withTimeout(8_000L) {
              onReminderFired(context.applicationContext, itemId)
            }
          } catch (e: TimeoutCancellationException) {
            Log.e("ReminderReceiver", "Timed out processing reminder $itemId", e)
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            Log.e("ReminderReceiver", "Error processing reminder $itemId", e)
          } finally {
            pendingResult?.finish()
          }
        }
      }

      Intent.ACTION_BOOT_COMPLETED,
      Intent.ACTION_MY_PACKAGE_REPLACED -> {
        val pendingResult = goAsync()
        lastJob = receiverScope.launch {
          try {
            withTimeout(8_000L) {
              val items = dbProvider(context.applicationContext)
                .recurringItemDao()
                .getAllOnce()
              if (!ReminderScheduler.rescheduleAll(context.applicationContext, items)) {
                runCatching { Log.w("ReminderReceiver", "Failed to reschedule one or more reminders") }
              }
            }
          } catch (e: TimeoutCancellationException) {
            Log.e("ReminderReceiver", "Timed out processing reschedule intent", e)
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            Log.e("ReminderReceiver", "Error processing reschedule intent", e)
          } finally {
            pendingResult?.finish()
          }
        }
      }
    }
  }

  /** Post a notification only (never writes a Transaction), then advance to the next occurrence. */
  @SuppressLint("MissingPermission")
  private suspend fun onReminderFired(context: Context, itemId: Long) {
    val db = dbProvider(context)
    val item = db.recurringItemDao().getByIdOnce(itemId)
    if (item == null) {
      runCatching { ReminderScheduler.cancel(context, itemId) }
        .onFailure { e -> Log.w("ReminderReceiver", "Failed to cancel missing reminder $itemId", e) }
      return
    }

    if (canPostNotifications(context)) {
      ReminderScheduler.ensureChannel(context)
      val category = db.categoryDao().getByIdOnce(item.categoryId)
      val categoryName = category?.name ?: "Pengingat"
      val contentIntent = PendingIntent.getActivity(
        context,
        itemId.toInt(),
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle("$categoryName · ${formatRupiah(item.amount)}")
        .setContentText("Jatuh tempo hari ini. Ketuk untuk mencatat secara manual.")
        .setContentIntent(contentIntent)
        .setAutoCancel(true)
        .build()
      try {
        NotificationManagerCompat.from(context).notify(itemId.toInt(), notification)
      } catch (e: SecurityException) {
        Log.w("ReminderReceiver", "Notification permission missing when posting reminder $itemId", e)
      }
    } else {
      runCatching {
        Log.w("ReminderReceiver", "Notification permission not granted; skipping reminder $itemId")
      }
    }

    val nextDue = item.frequency.nextDueEpochDay(item.nextDueDate, todayEpochDay())
    val advanced = item.copy(nextDueDate = nextDue)
    db.recurringItemDao().update(advanced)
    runCatching { ReminderScheduler.schedule(context, advanced) }
      .onFailure { e -> Log.w("ReminderReceiver", "Failed to schedule next reminder $itemId", e) }
  }

  private fun canPostNotifications(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
      PackageManager.PERMISSION_GRANTED
}
