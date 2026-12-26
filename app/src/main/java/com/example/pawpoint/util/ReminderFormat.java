package com.example.pawpoint.util;

import android.content.Context;
import android.text.format.DateFormat;

import com.example.pawpoint.R;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Friendly day-level date labels shared by Home, reminders and notifications. */
public final class ReminderFormat {

    private ReminderFormat() {
    }

    public static String dueText(Context context, long dueDate, long now) {
        int days = ReminderRules.daysUntil(dueDate, now);
        if (days == 0) {
            return context.getString(R.string.reminder_due_today);
        }
        if (days == 1) {
            return context.getString(R.string.reminder_due_tomorrow);
        }
        if (days > 1) {
            return context.getString(R.string.reminder_due_in_days, days);
        }
        return context.getString(R.string.reminder_overdue_since, shortDate(context, dueDate));
    }

    /** Locale-aware short date such as "26 Dec 2026". */
    public static String shortDate(Context context, long millis) {
        return DateFormat.getMediumDateFormat(context).format(new Date(millis));
    }

    /** Month heading for the spending tab, for example "December 2026". */
    public static String monthLabel(long monthStart) {
        return new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(new Date(monthStart));
    }

    public static String repeatLabel(Context context, int repeatDays) {
        switch (repeatDays) {
            case 7:
                return context.getString(R.string.reminder_repeat_weekly);
            case 30:
                return context.getString(R.string.reminder_repeat_monthly);
            case 90:
                return context.getString(R.string.reminder_repeat_quarterly);
            case 365:
                return context.getString(R.string.reminder_repeat_yearly);
            default:
                return "";
        }
    }
}
