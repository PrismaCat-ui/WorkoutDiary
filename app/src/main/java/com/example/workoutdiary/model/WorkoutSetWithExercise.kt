package com.example.workoutdiary.model

/**
 * Подход вместе с данными упражнения — результат JOIN для отображения в UI.
 */
data class WorkoutSetWithExercise(
    val id: Long,
    val workoutId: Long,
    val exerciseId: Long,
    val exerciseName: String,
    val muscleGroup: String,
    val weight: Double,
    val reps: Int
)
