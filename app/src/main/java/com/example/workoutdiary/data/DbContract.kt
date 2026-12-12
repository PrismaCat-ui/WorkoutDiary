package com.example.workoutdiary.data

/**
 * Имена таблиц и колонок в одном месте, чтобы не дублировать строки в коде.
 */
object DbContract {

    const val DATABASE_NAME = "workout_diary.db"
    const val DATABASE_VERSION = 1

    object Exercises {
        const val TABLE = "Exercises"
        const val ID = "id"
        const val NAME = "name"
        const val MUSCLE_GROUP = "muscleGroup"
    }

    object Workouts {
        const val TABLE = "Workouts"
        const val ID = "id"

        /** Timestamp в миллисекундах (Kotlin Long). */
        const val DATE = "date"
        const val NOTES = "notes"
    }

    object WorkoutSets {
        const val TABLE = "WorkoutSets"
        const val ID = "id"
        const val WORKOUT_ID = "workoutId"
        const val EXERCISE_ID = "exerciseId"

        /** Вес снаряда в килограммах (SQLite REAL, Kotlin Double). */
        const val WEIGHT = "weight"
        const val REPS = "reps"
    }
}
