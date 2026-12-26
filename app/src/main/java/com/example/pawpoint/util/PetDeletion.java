package com.example.pawpoint.util;

import android.content.Context;

import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.local.PhotoStore;
import com.example.pawpoint.model.Pet;
import com.example.pawpoint.model.Reminder;
import com.example.pawpoint.notify.ReminderScheduler;

import java.util.List;

/** Deletes a pet safely: start by cancelling its pending reminders/notifications. */
public final class PetDeletion {

    private PetDeletion() {
    }

    /** @return true when the pet row was deleted */
    public static boolean delete(Context context, Pet pet) {
        if (context == null || pet == null || pet.getId() <= 0) {
            return false;
        }
        String uid = new SessionManager(context).getUid();
        DBHelper db = DBHelper.getInstance(context);
        List<Reminder> reminders = db.getRemindersForPet(uid, pet.getId());
        for (Reminder reminder : reminders) {
            ReminderScheduler.cancel(context, reminder.getId());
        }
        int deleted = db.deletePet(pet.getId(), uid);
        if (deleted > 0) {
            PhotoStore.deleteOwnedPhoto(context, pet.getPhotoUri());
            return true;
        }
        return false;
    }
}
