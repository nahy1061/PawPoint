package com.example.pawpoint.notify;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.model.Reminder;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Schedules day-level reminder checks with WorkManager (no exact-alarm permission).
 * Each reminder has a stable tag so edits/deletes can cancel all its pending work.
 */
public final class ReminderScheduler {

    private static final String UNIQUE_PREFIX = "pawpoint_reminder_";
    private static final String TAG_PREFIX = "pawpoint_reminder_tag_";

    private ReminderScheduler() {
    }

    /** Adds or edits a reminder: replace old pending work and schedule the current date. */
    public static void schedule(Context context, Reminder reminder) {
        if (context == null || reminder == null || reminder.getId() <= 0) {
            return;
        }
        Context app = context.getApplicationContext();
        cancelWork(app, reminder.getId());
        if (reminder.isDone()) {
            return;
        }
        long delay = reminder.getDueDate() - System.currentTimeMillis();
        if (delay < 1000L) {
            delay = 1000L;
        }
        enqueue(app, reminder.getId(), reminder.getDueDate(), delay, ExistingWorkPolicy.REPLACE);
    }

    /** Used by a repeating worker for the next date: do not cancel the worker that is running. */
    static void enqueueFuture(Context context, long reminderId, long dueDate) {
        long delay = Math.max(1000L, dueDate - System.currentTimeMillis());
        enqueue(context.getApplicationContext(), reminderId, dueDate, delay,
                ExistingWorkPolicy.KEEP);
    }

    /** Cancels future checks and clears the notification for this reminder. */
    public static void cancel(Context context, long reminderId) {
        if (context == null) {
            return;
        }
        cancelWork(context.getApplicationContext(), reminderId);
        NotificationHelper.cancel(context, reminderId);
    }

    private static void cancelWork(Context context, long reminderId) {
        WorkManager.getInstance(context).cancelAllWorkByTag(tag(reminderId));
    }

    private static void enqueue(Context app, long reminderId, long dueDate, long delayMs,
                                ExistingWorkPolicy policy) {
        Data input = new Data.Builder()
                .putLong(ReminderWorker.KEY_REMINDER_ID, reminderId)
                .putLong(ReminderWorker.KEY_OCCURRENCE, dueDate)
                .build();
        OneTimeWorkRequest request = new OneTimeWorkRequest.Builder(ReminderWorker.class)
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(input)
                .addTag(tag(reminderId))
                .build();
        WorkManager.getInstance(app).enqueueUniqueWork(uniqueName(reminderId, dueDate),
                policy, request);
    }

    /**
     * Adds missing work for pending future reminders, for example after a reboot or
     * phone clock/timezone change. Existing work is kept (KEEP), never duplicated.
     */
    public static void restoreUpcoming(Context context) {
        if (context == null) {
            return;
        }
        Context app = context.getApplicationContext();
        long now = System.currentTimeMillis();
        List<Reminder> pending = DBHelper.getInstance(app).getPendingRemindersAfter(now);
        for (Reminder reminder : pending) {
            long delay = Math.max(1000L, reminder.getDueDate() - now);
            enqueue(app, reminder.getId(), reminder.getDueDate(), delay, ExistingWorkPolicy.KEEP);
        }
    }

    private static String tag(long reminderId) {
        return TAG_PREFIX + reminderId;
    }

    private static String uniqueName(long reminderId, long dueDate) {
        return UNIQUE_PREFIX + reminderId + "_" + dueDate;
    }
}
