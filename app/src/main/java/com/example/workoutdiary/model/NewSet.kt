package com.example.workoutdiary.model

/**
 * Данные нового подхода для сохранения в рамках тренировки.
 * id и workoutId назначит база данных.
 */
data class NewSet(
    val exerciseId: Long,
    val weight: Double,
    val reps: Int
)
