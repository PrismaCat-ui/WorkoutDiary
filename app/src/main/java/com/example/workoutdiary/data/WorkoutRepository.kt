package com.example.workoutdiary.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import com.example.workoutdiary.model.Exercise
import com.example.workoutdiary.model.NewSet
import com.example.workoutdiary.model.Workout
import com.example.workoutdiary.model.WorkoutSetWithExercise

/**
 * Слой доступа к данным. UI работает с моделями и не пишет SQL напрямую.
 */
class WorkoutRepository(context: Context) {

    private val helper = WorkoutDatabaseHelper(context)
    private val database: SQLiteDatabase
        get() = helper.writableDatabase

    // ---------------------------------------------------------------------
    // Упражнения
    // ---------------------------------------------------------------------

    fun addExercise(name: String, muscleGroup: String): Long {
        val values = ContentValues().apply {
            put(DbContract.Exercises.NAME, name)
            put(DbContract.Exercises.MUSCLE_GROUP, muscleGroup)
        }
        return database.insertOrThrow(DbContract.Exercises.TABLE, null, values)
    }

    fun getExercises(): List<Exercise> =
        database.query(
            DbContract.Exercises.TABLE,
            null,
            null,
            null,
            null,
            null,
            "${DbContract.Exercises.NAME} COLLATE NOCASE"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(cursor.toExercise())
                }
            }
        }

    /**
     * Удалить упражнение, которое уже используется в подходах, нельзя:
     * внешний ключ объявлен с ON DELETE RESTRICT.
     *
     * @return true, если строка удалена; false, если упражнение используется.
     */
    fun deleteExercise(id: Long): Boolean = try {
        database.delete(
            DbContract.Exercises.TABLE,
            "${DbContract.Exercises.ID} = ?",
            arrayOf(id.toString())
        ) > 0
    } catch (_: SQLiteConstraintException) {
        false
    }

    // ---------------------------------------------------------------------
    // Тренировки
    // ---------------------------------------------------------------------

    fun addWorkout(
        date: Long = System.currentTimeMillis(),
        notes: String? = null
    ): Long {
        val values = ContentValues().apply {
            put(DbContract.Workouts.DATE, date)
            if (notes.isNullOrBlank()) {
                putNull(DbContract.Workouts.NOTES)
            } else {
                put(DbContract.Workouts.NOTES, notes.trim())
            }
        }
        return database.insertOrThrow(DbContract.Workouts.TABLE, null, values)
    }

    fun getWorkouts(): List<Workout> =
        database.query(
            DbContract.Workouts.TABLE,
            null,
            null,
            null,
            null,
            null,
            "${DbContract.Workouts.DATE} DESC, ${DbContract.Workouts.ID} DESC"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(cursor.toWorkout())
                }
            }
        }

    /**
     * Удаляет тренировку. Все связанные строки WorkoutSets удаляются
     * автоматически благодаря FOREIGN KEY ... ON DELETE CASCADE.
     */
    fun deleteWorkout(id: Long): Boolean =
        database.delete(
            DbContract.Workouts.TABLE,
            "${DbContract.Workouts.ID} = ?",
            arrayOf(id.toString())
        ) > 0

    // ---------------------------------------------------------------------
    // Подходы
    // ---------------------------------------------------------------------

    fun addSet(workoutId: Long, exerciseId: Long, weight: Double, reps: Int): Long {
        val values = ContentValues().apply {
            put(DbContract.WorkoutSets.WORKOUT_ID, workoutId)
            put(DbContract.WorkoutSets.EXERCISE_ID, exerciseId)
            put(DbContract.WorkoutSets.WEIGHT, weight)
            put(DbContract.WorkoutSets.REPS, reps)
        }
        return database.insertOrThrow(DbContract.WorkoutSets.TABLE, null, values)
    }

    /**
     * Сохраняет тренировку и все её подходы атомарно: при ошибке
     * (например, неверный exerciseId) откатывается вся тренировка.
     */
    fun addWorkoutWithSets(
        date: Long = System.currentTimeMillis(),
        notes: String? = null,
        sets: List<NewSet>
    ): Long {
        database.beginTransaction()
        return try {
            val workoutId = addWorkout(date, notes)
            sets.forEach { set ->
                addSet(workoutId, set.exerciseId, set.weight, set.reps)
            }
            database.setTransactionSuccessful()
            workoutId
        } finally {
            database.endTransaction()
        }
    }

    fun getSetsForWorkout(workoutId: Long): List<WorkoutSetWithExercise> {
        val sql = """
            SELECT
                ws.${DbContract.WorkoutSets.ID} AS set_id,
                ws.${DbContract.WorkoutSets.WORKOUT_ID} AS set_workout_id,
                ws.${DbContract.WorkoutSets.EXERCISE_ID} AS set_exercise_id,
                e.${DbContract.Exercises.NAME} AS exercise_name,
                e.${DbContract.Exercises.MUSCLE_GROUP} AS exercise_muscle_group,
                ws.${DbContract.WorkoutSets.WEIGHT} AS set_weight,
                ws.${DbContract.WorkoutSets.REPS} AS set_reps
            FROM ${DbContract.WorkoutSets.TABLE} AS ws
            INNER JOIN ${DbContract.Exercises.TABLE} AS e
                ON e.${DbContract.Exercises.ID} = ws.${DbContract.WorkoutSets.EXERCISE_ID}
            WHERE ws.${DbContract.WorkoutSets.WORKOUT_ID} = ?
            ORDER BY ws.${DbContract.WorkoutSets.ID}
        """.trimIndent()

        return database.rawQuery(sql, arrayOf(workoutId.toString())).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        WorkoutSetWithExercise(
                            id = cursor.getLong(cursor.getColumnIndexOrThrow("set_id")),
                            workoutId = cursor.getLong(
                                cursor.getColumnIndexOrThrow("set_workout_id")
                            ),
                            exerciseId = cursor.getLong(
                                cursor.getColumnIndexOrThrow("set_exercise_id")
                            ),
                            exerciseName = cursor.getString(
                                cursor.getColumnIndexOrThrow("exercise_name")
                            ),
                            muscleGroup = cursor.getString(
                                cursor.getColumnIndexOrThrow("exercise_muscle_group")
                            ),
                            weight = cursor.getDouble(
                                cursor.getColumnIndexOrThrow("set_weight")
                            ),
                            reps = cursor.getInt(cursor.getColumnIndexOrThrow("set_reps"))
                        )
                    )
                }
            }
        }
    }

    fun getSetCount(workoutId: Long): Int =
        database.rawQuery(
            """
            SELECT COUNT(*)
            FROM ${DbContract.WorkoutSets.TABLE}
            WHERE ${DbContract.WorkoutSets.WORKOUT_ID} = ?
            """.trimIndent(),
            arrayOf(workoutId.toString())
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }

    fun getTotalSetCount(): Int =
        database.rawQuery(
            "SELECT COUNT(*) FROM ${DbContract.WorkoutSets.TABLE}",
            null
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }

    fun close() {
        helper.close()
    }

    private fun Cursor.toExercise(): Exercise = Exercise(
        id = getLong(getColumnIndexOrThrow(DbContract.Exercises.ID)),
        name = getString(getColumnIndexOrThrow(DbContract.Exercises.NAME)),
        muscleGroup = getString(getColumnIndexOrThrow(DbContract.Exercises.MUSCLE_GROUP))
    )

    private fun Cursor.toWorkout(): Workout {
        val notesIndex = getColumnIndexOrThrow(DbContract.Workouts.NOTES)
        return Workout(
            id = getLong(getColumnIndexOrThrow(DbContract.Workouts.ID)),
            date = getLong(getColumnIndexOrThrow(DbContract.Workouts.DATE)),
            notes = if (isNull(notesIndex)) null else getString(notesIndex)
        )
    }
}
