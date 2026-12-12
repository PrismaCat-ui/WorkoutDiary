package com.example.workoutdiary.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Создаёт и обновляет локальную базу SQLite.
 *
 * Важно: внешние ключи в SQLite по умолчанию выключены. Метод
 * [onConfigure] включает их, иначе ON DELETE CASCADE работать не будет.
 */
class WorkoutDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DbContract.DATABASE_NAME,
    null,
    DbContract.DATABASE_VERSION
) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        // PRAGMA foreign_keys = ON для каждого подключения.
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(CREATE_EXERCISES)
        db.execSQL(CREATE_WORKOUTS)
        db.execSQL(CREATE_WORKOUT_SETS)
        db.execSQL(CREATE_INDEX_WORKOUT_SETS_WORKOUT)
        db.execSQL(CREATE_INDEX_WORKOUT_SETS_EXERCISE)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Версия 1 — первая версия схемы, миграций пока нет.
        // При изменении структуры увеличьте DATABASE_VERSION и замените
        // пересоздание таблиц на последовательные ALTER TABLE-миграции,
        // чтобы не потерять данные пользователя.
        db.execSQL("DROP TABLE IF EXISTS ${DbContract.WorkoutSets.TABLE}")
        db.execSQL("DROP TABLE IF EXISTS ${DbContract.Workouts.TABLE}")
        db.execSQL("DROP TABLE IF EXISTS ${DbContract.Exercises.TABLE}")
        onCreate(db)
    }

    private companion object {

        val CREATE_EXERCISES = """
            CREATE TABLE ${DbContract.Exercises.TABLE} (
                ${DbContract.Exercises.ID} INTEGER PRIMARY KEY AUTOINCREMENT,
                ${DbContract.Exercises.NAME} TEXT NOT NULL,
                ${DbContract.Exercises.MUSCLE_GROUP} TEXT NOT NULL
            )
        """.trimIndent()

        val CREATE_WORKOUTS = """
            CREATE TABLE ${DbContract.Workouts.TABLE} (
                ${DbContract.Workouts.ID} INTEGER PRIMARY KEY AUTOINCREMENT,
                ${DbContract.Workouts.DATE} INTEGER NOT NULL,
                ${DbContract.Workouts.NOTES} TEXT
            )
        """.trimIndent()

        val CREATE_WORKOUT_SETS = """
            CREATE TABLE ${DbContract.WorkoutSets.TABLE} (
                ${DbContract.WorkoutSets.ID} INTEGER PRIMARY KEY AUTOINCREMENT,
                ${DbContract.WorkoutSets.WORKOUT_ID} INTEGER NOT NULL,
                ${DbContract.WorkoutSets.EXERCISE_ID} INTEGER NOT NULL,
                ${DbContract.WorkoutSets.WEIGHT} REAL NOT NULL
                    CHECK (${DbContract.WorkoutSets.WEIGHT} >= 0),
                ${DbContract.WorkoutSets.REPS} INTEGER NOT NULL
                    CHECK (${DbContract.WorkoutSets.REPS} > 0),
                FOREIGN KEY (${DbContract.WorkoutSets.WORKOUT_ID})
                    REFERENCES ${DbContract.Workouts.TABLE} (${DbContract.Workouts.ID})
                    ON DELETE CASCADE,
                FOREIGN KEY (${DbContract.WorkoutSets.EXERCISE_ID})
                    REFERENCES ${DbContract.Exercises.TABLE} (${DbContract.Exercises.ID})
                    ON DELETE RESTRICT
            )
        """.trimIndent()

        val CREATE_INDEX_WORKOUT_SETS_WORKOUT = """
            CREATE INDEX idx_workout_sets_workout
            ON ${DbContract.WorkoutSets.TABLE} (${DbContract.WorkoutSets.WORKOUT_ID})
        """.trimIndent()

        val CREATE_INDEX_WORKOUT_SETS_EXERCISE = """
            CREATE INDEX idx_workout_sets_exercise
            ON ${DbContract.WorkoutSets.TABLE} (${DbContract.WorkoutSets.EXERCISE_ID})
        """.trimIndent()
    }
}
