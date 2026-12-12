package com.example.workoutdiary

import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.workoutdiary.data.WorkoutRepository
import com.example.workoutdiary.model.NewSet
import com.example.workoutdiary.model.Workout
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Экран ручного ведения дневника: пользователь сам добавляет упражнения,
 * создаёт тренировки и вводит подходы. Никаких демо-данных.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var repository: WorkoutRepository
    private lateinit var reportView: TextView

    private val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
    private val weightFormat = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 0
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        repository = WorkoutRepository(this)
        reportView = findViewById(R.id.tvReport)

        findViewById<Button>(R.id.btnAddExercise).setOnClickListener {
            showAddExerciseDialog()
        }
        findViewById<Button>(R.id.btnAddWorkout).setOnClickListener {
            showAddWorkoutDialog()
        }
        findViewById<Button>(R.id.btnAddSet).setOnClickListener {
            showAddSetDialog()
        }
        findViewById<Button>(R.id.btnDeleteLastWorkout).setOnClickListener {
            deleteLastWorkout()
        }

        refreshReport()
    }

    override fun onDestroy() {
        repository.close()
        super.onDestroy()
    }

    // ------------------------------------------------------------------
    // Диалог: добавить упражнение
    // ------------------------------------------------------------------

    private fun showAddExerciseDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
        }
        val nameInput = EditText(this).apply {
            hint = getString(R.string.hint_exercise_name)
            inputType = InputType.TYPE_CLASS_TEXT
        }
        val groupInput = EditText(this).apply {
            hint = getString(R.string.hint_muscle_group)
            inputType = InputType.TYPE_CLASS_TEXT
        }
        container.addView(nameInput)
        container.addView(groupInput)

        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_add_exercise)
            .setView(container)
            .setPositiveButton(R.string.action_save) { _, _ ->
                val name = nameInput.text.toString().trim()
                val group = groupInput.text.toString().trim()
                if (name.isEmpty() || group.isEmpty()) {
                    Toast.makeText(this, R.string.toast_fill_all_fields, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                repository.addExercise(name, group)
                refreshReport()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    // ------------------------------------------------------------------
    // Диалог: создать тренировку
    // ------------------------------------------------------------------

    private fun showAddWorkoutDialog() {
        val notesInput = EditText(this).apply {
            hint = getString(R.string.hint_workout_notes)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }

        AlertDialog.Builder(this)
            .setTitle(R.string.dialog_add_workout)
            .setView(notesInput)
            .setPositiveButton(R.string.action_create) { _, _ ->
                val notes = notesInput.text.toString().trim().ifEmpty { null }
                repository.addWorkout(notes = notes)
                refreshReport()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    // ------------------------------------------------------------------
    // Диалог: добавить подход к последней тренировке
    // ------------------------------------------------------------------

    private fun showAddSetDialog() {
        val workouts = repository.getWorkouts()
        if (workouts.isEmpty()) {
            Toast.makeText(this, R.string.toast_need_workout, Toast.LENGTH_SHORT).show()
            return
        }
        val exercises = repository.getExercises()
        if (exercises.isEmpty()) {
            Toast.makeText(this, R.string.toast_need_exercises, Toast.LENGTH_SHORT).show()
            return
        }

        val lastWorkout = workouts.first()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
        }

        val exerciseSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                exercises.map { "${it.name} (${it.muscleGroup})" }
            )
        }
        val weightInput = EditText(this).apply {
            hint = getString(R.string.hint_weight)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val repsInput = EditText(this).apply {
            hint = getString(R.string.hint_reps)
            inputType = InputType.TYPE_CLASS_NUMBER
        }

        container.addView(TextView(this).apply {
            text = getString(R.string.label_exercise)
        })
        container.addView(exerciseSpinner)
        container.addView(weightInput)
        container.addView(repsInput)

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_add_set, dateFormat.format(Date(lastWorkout.date))))
            .setView(container)
            .setPositiveButton(R.string.action_add) { _, _ ->
                val exercise = exercises[exerciseSpinner.selectedItemPosition]
                val weight = weightInput.text.toString().replace(',', '.').toDoubleOrNull()
                val reps = repsInput.text.toString().toIntOrNull()

                if (weight == null || weight < 0) {
                    Toast.makeText(this, R.string.toast_invalid_weight, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                if (reps == null || reps <= 0) {
                    Toast.makeText(this, R.string.toast_invalid_reps, Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                repository.addSet(lastWorkout.id, exercise.id, weight, reps)
                refreshReport()
            }
            .setNegativeButton(R.string.action_cancel, null)
            .show()
    }

    // ------------------------------------------------------------------
    // Удаление последней тренировки
    // ------------------------------------------------------------------

    private fun deleteLastWorkout() {
        val lastWorkout = repository.getWorkouts().firstOrNull()
        if (lastWorkout == null) {
            Toast.makeText(this, R.string.toast_nothing_to_delete, Toast.LENGTH_SHORT).show()
            return
        }

        val setsBeforeDelete = repository.getSetCount(lastWorkout.id)
        if (repository.deleteWorkout(lastWorkout.id)) {
            Toast.makeText(
                this,
                getString(R.string.toast_workout_deleted, setsBeforeDelete),
                Toast.LENGTH_LONG
            ).show()
            refreshReport()
        }
    }

    // ------------------------------------------------------------------
    // Отчёт
    // ------------------------------------------------------------------

    private fun refreshReport() {
        val workouts = repository.getWorkouts()
        val totalSets = repository.getTotalSetCount()

        reportView.text = buildString {
            append(getString(R.string.report_summary, workouts.size, totalSets))

            if (workouts.isEmpty()) {
                append(getString(R.string.report_empty))
                return@buildString
            }

            workouts.forEach { workout ->
                appendWorkout(workout)
                appendLine()
            }
        }
    }

    private fun StringBuilder.appendWorkout(workout: Workout) {
        appendLine(
            getString(
                R.string.report_date,
                dateFormat.format(Date(workout.date))
            )
        )

        workout.notes?.let { notes ->
            appendLine(getString(R.string.report_notes, notes))
        }

        val sets = repository.getSetsForWorkout(workout.id)
        if (sets.isEmpty()) {
            appendLine(getString(R.string.report_no_sets))
        } else {
            sets.forEach { set ->
                appendLine(
                    getString(
                        R.string.report_set,
                        set.exerciseName,
                        set.muscleGroup,
                        weightFormat.format(set.weight),
                        set.reps
                    )
                )
            }
        }
    }
}