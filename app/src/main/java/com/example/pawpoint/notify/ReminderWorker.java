package com.example.pawpoint.notify;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.model.Reminder;
import com.example.pawpoint.util.ReminderRules;

/**
 * Fires one reminder notification. One-time reminders stay unfinished until the user
 * marks them done; repeating reminders move to their next future date and re-enqueue.
 */
public class ReminderWorker extends Worker {

    public static final String KEY_REMINDER_ID = "reminder_id";
    public static final String KEY_OCCURRENCE = "occurrence_due";

    public ReminderWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        long id = getInputData().getLong(KEY_REMINDER_ID, -1);
        long occurrence = getInputData().getLong(KEY_OCCURRENCE, 0);
        if (id <= 0) {
            return Result.success();
        }
        Context app = getApplicationContext();
        DBHelper db = DBHelper.getInstance(app);
        Reminder reminder = db.getReminder(id);
        if (reminder == null || reminder.isDone()) {
            return Result.success();
        }
        // A stale job for an old date must not notify after the reminder was edited.
        if (occurrence > 0 && Math.abs(reminder.getDueDate() - occurrence) > 1000L) {
            return Result.success();
        }
        Pet pet = db.getPet(reminder.getPetId(), reminder.getOwnerUid());
        if (pet == null) {
            return Result.success();
        }
        long shownDue = occurrence > 0 ? occurrence : reminder.getDueDate();
        NotificationHelper.showReminder(app, reminder, pet, shownDue);

        int repeat = ReminderRules.normalizeRepeatDays(reminder.getRepeatDays());
        if (repeat > 0) {
            long now = System.currentTimeMillis();
            long next = ReminderRules.nextOccurrence(reminder.getDueDate(), repeat, now);
            reminder.setDueDate(next);
            reminder.setUpdatedAt(now);
            if (db.updateReminder(reminder) > 0) {
                ReminderScheduler.enqueueFuture(app, reminder.getId(), next);
            }
        }
        return Result.success();
    }
}
