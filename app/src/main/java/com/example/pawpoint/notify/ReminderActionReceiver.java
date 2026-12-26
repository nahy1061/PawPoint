package com.example.pawpoint.notify;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.model.Reminder;
import com.example.pawpoint.util.ReminderRules;

/** Handles the notification Done and Snooze 1 day buttons. */
public class ReminderActionReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null || intent.getAction() == null) {
            return;
        }
        long id = intent.getLongExtra(NotificationHelper.EXTRA_REMINDER_ID, -1);
        long occurrence = intent.getLongExtra(NotificationHelper.EXTRA_OCCURRENCE, 0);
        if (id <= 0) {
            return;
        }
        DBHelper db = DBHelper.getInstance(context);
        Reminder reminder = db.getReminder(id);
        NotificationHelper.cancel(context, id);
        if (reminder == null) {
            return;
        }
        long now = System.currentTimeMillis();
        String action = intent.getAction();

        if (NotificationHelper.ACTION_DONE.equals(action)) {
            if (reminder.isDone()) {
                return;
            }
            int repeat = ReminderRules.normalizeRepeatDays(reminder.getRepeatDays());
            // A repeating worker already moved the row to its next date when it notified.
            if (repeat > 0 && reminder.getDueDate() > occurrence) {
                return;
            }
            ReminderRules.markDone(reminder, now);
            reminder.setUpdatedAt(now);
            db.updateReminder(reminder);
            if (reminder.isDone()) {
                ReminderScheduler.cancel(context, id);
            } else {
                ReminderScheduler.schedule(context, reminder);
            }
            return;
        }

        if (NotificationHelper.ACTION_SNOOZE.equals(action)) {
            int repeat = ReminderRules.normalizeRepeatDays(reminder.getRepeatDays());
            if (repeat > 0 && reminder.getDueDate() > occurrence) {
                reminder.setDueDate(ReminderRules.snoozeOneDay(occurrence, now));
                reminder.setDone(false);
            } else {
                ReminderRules.snooze(reminder, now);
            }
            reminder.setUpdatedAt(now);
            db.updateReminder(reminder);
            ReminderScheduler.schedule(context, reminder);
        }
    }
}
