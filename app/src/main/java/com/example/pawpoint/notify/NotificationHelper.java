package com.example.pawpoint.notify;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.pawpoint.PetDetailActivity;
import com.example.pawpoint.R;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.model.Reminder;
import com.example.pawpoint.util.ReminderFormat;

/** Builds the daily pet reminder notification and its Done / Snooze actions. */
public final class NotificationHelper {

    public static final String CHANNEL_ID = "pet_reminders";
    public static final String ACTION_DONE =
            "com.example.pawpoint.action.REMINDER_DONE";
    public static final String ACTION_SNOOZE =
            "com.example.pawpoint.action.REMINDER_SNOOZE";
    public static final String EXTRA_REMINDER_ID = "extra_reminder_id";
    public static final String EXTRA_OCCURRENCE = "extra_occurrence";

    private NotificationHelper() {
    }

    public static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null || manager.getNotificationChannel(CHANNEL_ID) != null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription(context.getString(R.string.notification_channel_description));
        manager.createNotificationChannel(channel);
    }

    /** True when notifications can be posted on this Android version. */
    public static boolean canNotify(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context,
                android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
    }

    public static void showReminder(Context context, Reminder reminder, Pet pet,
                                    long occurrenceDue) {
        if (context == null || reminder == null || pet == null) {
            return;
        }
        createChannel(context);
        if (!canNotify(context)) {
            return;
        }

        long now = System.currentTimeMillis();
        Intent openIntent = PetDetailActivity.intentFor(context, pet.getId());
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPending = PendingIntent.getActivity(context,
                requestCode(reminder.getId(), 0), openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        PendingIntent donePending = actionPending(context, reminder, occurrenceDue,
                ACTION_DONE, 1);
        PendingIntent snoozePending = actionPending(context, reminder, occurrenceDue,
                ACTION_SNOOZE, 2);

        String due = ReminderFormat.dueText(context, occurrenceDue, now);
        String text = context.getString(R.string.notification_reminder_text, pet.getName(), due);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(context, R.color.pp_primary))
                .setContentTitle(reminder.getTitle())
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setAutoCancel(true)
                .setContentIntent(openPending)
                .addAction(R.drawable.ic_notification,
                        context.getString(R.string.reminder_done), donePending)
                .addAction(R.drawable.ic_notification,
                        context.getString(R.string.reminder_snooze), snoozePending);

        try {
            NotificationManagerCompat.from(context).notify(notificationId(reminder.getId()),
                    builder.build());
        } catch (SecurityException ignored) {
            // The reminder stays in the list even when the user turns notifications off.
        }
    }

    private static PendingIntent actionPending(Context context, Reminder reminder,
                                               long occurrenceDue, String action, int slot) {
        Intent intent = new Intent(context, ReminderActionReceiver.class)
                .setAction(action)
                .putExtra(EXTRA_REMINDER_ID, reminder.getId())
                .putExtra(EXTRA_OCCURRENCE, occurrenceDue);
        return PendingIntent.getBroadcast(context, requestCode(reminder.getId(), slot),
                intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void cancel(Context context, long reminderId) {
        if (context == null) {
            return;
        }
        try {
            NotificationManagerCompat.from(context).cancel(notificationId(reminderId));
        } catch (RuntimeException ignored) {
            // Nothing to cancel.
        }
    }

    private static int notificationId(long reminderId) {
        return 10000 + (int) (Math.abs(reminderId) % 50000);
    }

    private static int requestCode(long reminderId, int slot) {
        return (int) (Math.abs(reminderId) % 50000) * 10 + slot;
    }
}
