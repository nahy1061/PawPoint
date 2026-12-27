package com.example.pawpoint.model;

/** One reminder paired with its pet for screens that show reminders across all pets. */
public class ReminderWithPet {

    private final Reminder reminder;
    private final Pet pet;

    public ReminderWithPet(Reminder reminder, Pet pet) {
        this.reminder = reminder;
        this.pet = pet;
    }

    public Reminder getReminder() {
        return reminder;
    }

    public Pet getPet() {
        return pet;
    }
}
