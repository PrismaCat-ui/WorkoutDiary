package com.example.workoutdiary.model

data class WorkoutSet(
    val id: Long,
    val workoutId: Long,
    val exerciseId: Long,
    val weight: Double,
    val reps: Int
)
