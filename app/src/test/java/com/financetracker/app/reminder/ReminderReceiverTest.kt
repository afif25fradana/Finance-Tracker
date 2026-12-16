package com.financetracker.app.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import com.financetracker.app.data.AppDatabase
import com.financetracker.app.data.entity.Category
import com.financetracker.app.data.entity.RecurringFrequency
import com.financetracker.app.data.entity.RecurringItem
import com.financetracker.app.data.entity.TransactionType
import com.financetracker.app.ui.components.formatRupiah
import com.financetracker.app.ui.components.todayEpochDay
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import org.robolectric.shadows.ShadowNotificationManager

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderReceiverTest {

  private val testDispatcher = StandardTestDispatcher()
  private lateinit var context: Context
  private lateinit var db: AppDatabase
  private lateinit var shadowAlarmManager: ShadowAlarmManager
  private lateinit var shadowNotificationManager: ShadowNotificationManager

  @Before
  fun setUp() {
    context = RuntimeEnvironment.getApplication()
    db = AppDatabase.createInMemory(context, withDefaultSeed = false)

    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    shadowAlarmManager = Shadows.shadowOf(alarmManager)

    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    shadowNotificationManager = Shadows.shadowOf(notificationManager)
  }

  @After
  fun tearDown() {
    ThrowingAlarmManagerShadow.shouldThrow = false
    db.close()
  }

  @Test
  fun onReceive_myPackageReplaced_reschedulesAllRecurringItemsFromDatabase() = runBlocking {
    val catId = db.categoryDao().insert(
      Category(name = "Bills", type = TransactionType.EXPENSE, color = 0xFF112233, icon = "receipt", isDefault = true)
    )
    val itemId = db.recurringItemDao().insert(
      RecurringItem(categoryId = catId, amount = 150_000L, frequency = RecurringFrequency.MONTHLY, nextDueDate = 20000L)
    )

    val receiver = ReminderReceiver(coroutineContext = Dispatchers.IO, dbProvider = { db })
    receiver.onReceive(context, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
    receiver.lastJob?.join()

    val scheduled = shadowAlarmManager.scheduledAlarms
    assertEquals(1, scheduled.size)
    val alarm = scheduled.first()
    assertEquals(AlarmManager.RTC_WAKEUP, alarm.type)
    assertTrue(alarm.isAllowWhileIdle)
    val shadowPi = Shadows.shadowOf(alarm.operation)
    assertEquals(ReminderScheduler.ACTION_FIRE, shadowPi.savedIntent.action)
    assertEquals(itemId, shadowPi.savedIntent.getLongExtra(ReminderScheduler.EXTRA_ITEM_ID, -1L))
  }

  @Test
  fun onReceive_bootCompleted_reschedulesAllRecurringItemsFromDatabase() = runBlocking {
    val catId = db.categoryDao().insert(
      Category(name = "Bills", type = TransactionType.EXPENSE, color = 0xFF112233, icon = "receipt", isDefault = true)
    )
    val item1Id = db.recurringItemDao().insert(
      RecurringItem(categoryId = catId, amount = 100_000L, frequency = RecurringFrequency.MONTHLY, nextDueDate = 20000L)
    )
    val item2Id = db.recurringItemDao().insert(
      RecurringItem(categoryId = catId, amount = 250_000L, frequency = RecurringFrequency.WEEKLY, nextDueDate = 20010L)
    )

    val receiver = ReminderReceiver(coroutineContext = Dispatchers.IO, dbProvider = { db })
    receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
    receiver.lastJob?.join()

    val scheduled = shadowAlarmManager.scheduledAlarms
    assertEquals(2, scheduled.size)

    val alarm1 = scheduled.first { Shadows.shadowOf(it.operation).requestCode == item1Id.toInt() }
    assertEquals(AlarmManager.RTC_WAKEUP, alarm1.type)
    assertTrue(alarm1.isAllowWhileIdle)
    val expectedTrigger1 = LocalDate.ofEpochDay(20000L)
      .atTime(ReminderScheduler.DEFAULT_REMINDER_HOUR, ReminderScheduler.DEFAULT_REMINDER_MINUTE)
      .atZone(ZoneId.systemDefault())
      .toInstant()
      .toEpochMilli()
    assertEquals(expectedTrigger1, alarm1.triggerAtMs)
    val shadowPi1 = Shadows.shadowOf(alarm1.operation)
    assertEquals(ReminderScheduler.ACTION_FIRE, shadowPi1.savedIntent.action)
    assertEquals(item1Id, shadowPi1.savedIntent.getLongExtra(ReminderScheduler.EXTRA_ITEM_ID, -1L))

    val alarm2 = scheduled.first { Shadows.shadowOf(it.operation).requestCode == item2Id.toInt() }
    assertEquals(AlarmManager.RTC_WAKEUP, alarm2.type)
    assertTrue(alarm2.isAllowWhileIdle)
    val expectedTrigger2 = LocalDate.ofEpochDay(20010L)
      .atTime(ReminderScheduler.DEFAULT_REMINDER_HOUR, ReminderScheduler.DEFAULT_REMINDER_MINUTE)
      .atZone(ZoneId.systemDefault())
      .toInstant()
      .toEpochMilli()
    assertEquals(expectedTrigger2, alarm2.triggerAtMs)
    val shadowPi2 = Shadows.shadowOf(alarm2.operation)
    assertEquals(ReminderScheduler.ACTION_FIRE, shadowPi2.savedIntent.action)
    assertEquals(item2Id, shadowPi2.savedIntent.getLongExtra(ReminderScheduler.EXTRA_ITEM_ID, -1L))
  }

  @Test
  fun onReceive_bootCompleted_withNoItems_schedulesNothing() = runBlocking {
    val receiver = ReminderReceiver(coroutineContext = Dispatchers.IO, dbProvider = { db })
    receiver.onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
    receiver.lastJob?.join()

    assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())
  }

  @Test
  fun onReceive_fire_postsNotificationAndAdvancesDueDateAndReschedules() = runBlocking {
    Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    val catId = db.categoryDao().insert(
      Category(name = "Groceries", type = TransactionType.EXPENSE, color = 0xFF445566, icon = "shopping_cart", isDefault = true)
    )
    val initialDueDate = 20000L
    val itemId = db.recurringItemDao().insert(
      RecurringItem(categoryId = catId, amount = 150_000L, frequency = RecurringFrequency.MONTHLY, nextDueDate = initialDueDate)
    )

    val receiver = ReminderReceiver(coroutineContext = Dispatchers.IO, dbProvider = { db })
    val intent = Intent(ReminderScheduler.ACTION_FIRE).putExtra(ReminderScheduler.EXTRA_ITEM_ID, itemId)
    receiver.onReceive(context, intent)
    receiver.lastJob?.join()

    val notification = shadowNotificationManager.getNotification(itemId.toInt())
    assertNotNull(notification)
    assertEquals(ReminderScheduler.CHANNEL_ID, notification.channelId)
    assertEquals("Groceries · ${formatRupiah(150_000L)}", notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
    assertEquals("Due today. Tap to log it manually — nothing was auto-added.", notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())

    val updatedItem = db.recurringItemDao().getByIdOnce(itemId)
    assertNotNull(updatedItem)
    val expectedNextDue = RecurringFrequency.MONTHLY.nextDueEpochDay(initialDueDate, todayEpochDay())
    assertEquals(expectedNextDue, updatedItem!!.nextDueDate)
    assertTrue(updatedItem.nextDueDate > initialDueDate)

    assertEquals(1, shadowAlarmManager.scheduledAlarms.size)
    val scheduled = shadowAlarmManager.scheduledAlarms.first()
    val expectedTrigger = LocalDate.ofEpochDay(expectedNextDue)
      .atTime(ReminderScheduler.DEFAULT_REMINDER_HOUR, ReminderScheduler.DEFAULT_REMINDER_MINUTE)
      .atZone(ZoneId.systemDefault())
      .toInstant()
      .toEpochMilli()
    assertEquals(expectedTrigger, scheduled.triggerAtMs)
    val shadowPi = Shadows.shadowOf(scheduled.operation)
    assertEquals(itemId.toInt(), shadowPi.requestCode)
    assertEquals(ReminderScheduler.ACTION_FIRE, shadowPi.savedIntent.action)
    assertEquals(itemId, shadowPi.savedIntent.getLongExtra(ReminderScheduler.EXTRA_ITEM_ID, -1L))
  }

  @Test
  fun onReceive_fire_whenItemNotFound_cancelsAlarmWithoutPostingNotification() = runBlocking {
    Shadows.shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    val nonExistentId = 999L
    ReminderScheduler.schedule(
      context,
      RecurringItem(id = nonExistentId, categoryId = 1L, amount = 50_000L, frequency = RecurringFrequency.DAILY, nextDueDate = 20000L)
    )
    assertEquals(1, shadowAlarmManager.scheduledAlarms.size)

    val receiver = ReminderReceiver(coroutineContext = Dispatchers.IO, dbProvider = { db })
    val intent = Intent(ReminderScheduler.ACTION_FIRE).putExtra(ReminderScheduler.EXTRA_ITEM_ID, nonExistentId)
    receiver.onReceive(context, intent)
    receiver.lastJob?.join()

    assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())
    assertTrue(shadowNotificationManager.allNotifications.isEmpty())
  }

  @Test
  fun onReceive_fire_whenNotificationPermissionDenied_advancesDueDateAndReschedulesWithoutNotification() = runBlocking {
    Shadows.shadowOf(RuntimeEnvironment.getApplication()).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)

    val catId = db.categoryDao().insert(
      Category(name = "Internet", type = TransactionType.EXPENSE, color = 0xFF778899, icon = "wifi", isDefault = true)
    )
    val initialDueDate = 20000L
    val itemId = db.recurringItemDao().insert(
      RecurringItem(categoryId = catId, amount = 300_000L, frequency = RecurringFrequency.MONTHLY, nextDueDate = initialDueDate)
    )

    val receiver = ReminderReceiver(coroutineContext = Dispatchers.IO, dbProvider = { db })
    val intent = Intent(ReminderScheduler.ACTION_FIRE).putExtra(ReminderScheduler.EXTRA_ITEM_ID, itemId)
    receiver.onReceive(context, intent)
    receiver.lastJob?.join()

    assertTrue(shadowNotificationManager.allNotifications.isEmpty())

    val updatedItem = db.recurringItemDao().getByIdOnce(itemId)
    assertNotNull(updatedItem)
    val expectedNextDue = RecurringFrequency.MONTHLY.nextDueEpochDay(initialDueDate, todayEpochDay())
    assertEquals(expectedNextDue, updatedItem!!.nextDueDate)

    assertEquals(1, shadowAlarmManager.scheduledAlarms.size)
    val scheduled = shadowAlarmManager.scheduledAlarms.first()
    val expectedTrigger = LocalDate.ofEpochDay(expectedNextDue)
      .atTime(ReminderScheduler.DEFAULT_REMINDER_HOUR, ReminderScheduler.DEFAULT_REMINDER_MINUTE)
      .atZone(ZoneId.systemDefault())
      .toInstant()
      .toEpochMilli()
    assertEquals(expectedTrigger, scheduled.triggerAtMs)
  }

  @Test
  fun onReceive_fire_withNegativeItemId_doesNothing() = runBlocking {
    val catId = db.categoryDao().insert(
      Category(name = "Health", type = TransactionType.EXPENSE, color = 0xFFAABBCC, icon = "health", isDefault = true)
    )
    val initialDueDate = 20000L
    val itemId = db.recurringItemDao().insert(
      RecurringItem(categoryId = catId, amount = 75_000L, frequency = RecurringFrequency.MONTHLY, nextDueDate = initialDueDate)
    )

    val receiver = ReminderReceiver(coroutineContext = Dispatchers.IO, dbProvider = { db })
    val intent = Intent(ReminderScheduler.ACTION_FIRE).putExtra(ReminderScheduler.EXTRA_ITEM_ID, -1L)
    receiver.onReceive(context, intent)
    receiver.lastJob?.join()

    assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())
    assertTrue(shadowNotificationManager.allNotifications.isEmpty())

    val item = db.recurringItemDao().getByIdOnce(itemId)
    assertNotNull(item)
    assertEquals(initialDueDate, item!!.nextDueDate)
  }

  @Test
  @Config(sdk = [34], shadows = [ThrowingAlarmManagerShadow::class])
  fun onReceive_fire_whenAlarmManagerThrows_stillUpdatesDatabaseAndFinishes() = runBlocking {
    ThrowingAlarmManagerShadow.shouldThrow = true
    val catId = db.categoryDao().insert(
      Category(name = "Bills", type = TransactionType.EXPENSE, color = 0xFF112233, icon = "receipt", isDefault = true)
    )
    val initialDueDate = 20000L
    val itemId = db.recurringItemDao().insert(
      RecurringItem(categoryId = catId, amount = 100_000L, frequency = RecurringFrequency.MONTHLY, nextDueDate = initialDueDate)
    )

    val receiver = ReminderReceiver(coroutineContext = Dispatchers.IO, dbProvider = { db })
    val intent = Intent(ReminderScheduler.ACTION_FIRE).putExtra(ReminderScheduler.EXTRA_ITEM_ID, itemId)
    receiver.onReceive(context, intent)
    receiver.lastJob?.join()

    val updatedItem = db.recurringItemDao().getByIdOnce(itemId)
    assertNotNull(updatedItem)
    assertTrue(updatedItem!!.nextDueDate > initialDueDate)
    assertTrue(receiver.lastJob?.isCompleted == true)
  }

  @Test
  fun onReceive_fire_whenWorkExceedsTimeout_abortsAt8SecondsAndFinishesJob() = runTest(testDispatcher) {
    val neverCompletes = CompletableDeferred<Unit>()
    val slowDb = object : com.financetracker.app.data.AppDatabase() {
      override fun categoryDao(): com.financetracker.app.data.dao.CategoryDao = db.categoryDao()
      override fun transactionDao(): com.financetracker.app.data.dao.TransactionDao = db.transactionDao()
      override fun debtDao(): com.financetracker.app.data.dao.DebtDao = db.debtDao()
      override fun backupDao(): com.financetracker.app.data.dao.BackupDao = db.backupDao()
      override fun recurringItemDao(): com.financetracker.app.data.dao.RecurringItemDao =
        object : com.financetracker.app.data.dao.RecurringItemDao {
          override fun getAll() = db.recurringItemDao().getAll()
          override suspend fun getAllOnce() = db.recurringItemDao().getAllOnce()
          override suspend fun getByIdOnce(id: Long): RecurringItem? {
            neverCompletes.await()
            return null
          }
          override suspend fun insert(item: RecurringItem) = 0L
          override suspend fun update(item: RecurringItem) {}
          override suspend fun delete(item: RecurringItem) {}
        }
      override fun createOpenHelper(config: androidx.room.DatabaseConfiguration) =
        throw UnsupportedOperationException()
      override fun createInvalidationTracker() = db.invalidationTracker
      override fun clearAllTables() {}
    }

    val receiver = ReminderReceiver(coroutineContext = testDispatcher, dbProvider = { slowDb })
    ContextCompat.registerReceiver(
      context,
      receiver,
      IntentFilter(ReminderScheduler.ACTION_FIRE),
      ContextCompat.RECEIVER_NOT_EXPORTED
    )
    try {
      val intent = Intent(ReminderScheduler.ACTION_FIRE)
        .setPackage(context.packageName)
        .putExtra(ReminderScheduler.EXTRA_ITEM_ID, 42L)
      context.sendBroadcast(intent)
      Shadows.shadowOf(Looper.getMainLooper()).idle()

      val shadowReceiver = Shadows.shadowOf(receiver)
      assertTrue(shadowReceiver.wentAsync())
      val pendingResult = shadowReceiver.originalPendingResult
      assertNotNull(pendingResult)
      val future = Shadows.shadowOf(pendingResult).future

      testDispatcher.scheduler.runCurrent()
      assertTrue(receiver.lastJob?.isActive == true)
      assertFalse(receiver.lastJob?.isCompleted == true)
      assertFalse(future.isDone)

      testDispatcher.scheduler.advanceTimeBy(7_999L)
      testDispatcher.scheduler.runCurrent()
      assertTrue(receiver.lastJob?.isActive == true)
      assertFalse(receiver.lastJob?.isCompleted == true)
      assertFalse(future.isDone)

      testDispatcher.scheduler.advanceTimeBy(1L)
      testDispatcher.scheduler.runCurrent()

      assertTrue("lastJob must complete when 8s timeout triggers", receiver.lastJob?.isCompleted == true)
      assertFalse(receiver.lastJob?.isCancelled == true)
      assertTrue("PendingResult.finish() must complete the future at 8_000ms", future.isDone)
    } finally {
      context.unregisterReceiver(receiver)
    }
  }

  @Test
  fun onReceive_bootCompleted_whenWorkExceedsTimeout_abortsAt8SecondsAndFinishesJob() = runTest(testDispatcher) {
    val neverCompletes = CompletableDeferred<Unit>()
    val slowDb = object : com.financetracker.app.data.AppDatabase() {
      override fun categoryDao(): com.financetracker.app.data.dao.CategoryDao = db.categoryDao()
      override fun transactionDao(): com.financetracker.app.data.dao.TransactionDao = db.transactionDao()
      override fun debtDao(): com.financetracker.app.data.dao.DebtDao = db.debtDao()
      override fun backupDao(): com.financetracker.app.data.dao.BackupDao = db.backupDao()
      override fun recurringItemDao(): com.financetracker.app.data.dao.RecurringItemDao =
        object : com.financetracker.app.data.dao.RecurringItemDao {
          override fun getAll() = db.recurringItemDao().getAll()
          override suspend fun getAllOnce(): List<RecurringItem> {
            neverCompletes.await()
            return emptyList()
          }
          override suspend fun getByIdOnce(id: Long) = db.recurringItemDao().getByIdOnce(id)
          override suspend fun insert(item: RecurringItem) = 0L
          override suspend fun update(item: RecurringItem) {}
          override suspend fun delete(item: RecurringItem) {}
        }
      override fun createOpenHelper(config: androidx.room.DatabaseConfiguration) =
        throw UnsupportedOperationException()
      override fun createInvalidationTracker() = db.invalidationTracker
      override fun clearAllTables() {}
    }

    val app = RuntimeEnvironment.getApplication()
    Shadows.shadowOf(app).registeredReceivers
      .filter { it.broadcastReceiver is ReminderReceiver }
      .forEach { context.unregisterReceiver(it.broadcastReceiver) }

    val receiver = ReminderReceiver(coroutineContext = testDispatcher, dbProvider = { slowDb })
    ContextCompat.registerReceiver(
      context,
      receiver,
      IntentFilter(Intent.ACTION_BOOT_COMPLETED),
      ContextCompat.RECEIVER_NOT_EXPORTED
    )
    try {
      val intent = Intent(Intent.ACTION_BOOT_COMPLETED).setPackage(context.packageName)
      context.sendBroadcast(intent)
      Shadows.shadowOf(Looper.getMainLooper()).idle()

      val shadowReceiver = Shadows.shadowOf(receiver)
      assertTrue(shadowReceiver.wentAsync())
      val pendingResult = shadowReceiver.originalPendingResult
      assertNotNull(pendingResult)
      val future = Shadows.shadowOf(pendingResult).future

      testDispatcher.scheduler.runCurrent()
      assertTrue(receiver.lastJob?.isActive == true)
      assertFalse(receiver.lastJob?.isCompleted == true)
      assertFalse(future.isDone)

      testDispatcher.scheduler.advanceTimeBy(7_999L)
      testDispatcher.scheduler.runCurrent()
      assertTrue(receiver.lastJob?.isActive == true)
      assertFalse(receiver.lastJob?.isCompleted == true)
      assertFalse(future.isDone)

      testDispatcher.scheduler.advanceTimeBy(1L)
      testDispatcher.scheduler.runCurrent()

      assertTrue("lastJob must complete when 8s timeout triggers", receiver.lastJob?.isCompleted == true)
      assertFalse(receiver.lastJob?.isCancelled == true)
      assertTrue("PendingResult.finish() must complete the future at 8_000ms", future.isDone)
    } finally {
      context.unregisterReceiver(receiver)
    }
  }

  @Implements(AlarmManager::class)
  class ThrowingAlarmManagerShadow : ShadowAlarmManager() {
    companion object {
      var shouldThrow = false
    }

    @Implementation
    override fun setAndAllowWhileIdle(type: Int, triggerAtMillis: Long, operation: PendingIntent?) {
      if (shouldThrow) throw SecurityException("Exact alarm permission denied")
      super.setAndAllowWhileIdle(type, triggerAtMillis, operation)
    }
  }
}
