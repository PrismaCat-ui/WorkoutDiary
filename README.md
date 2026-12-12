# Дневник тренировок — SQLite + Kotlin (Android Studio)

Учебный Android-проект: локальная база данных для мобильного дневника тренировок.
Используются «чистые» `SQLiteOpenHelper` и SQL, без Room и сторонних ORM.

## Схема базы данных

```mermaid
erDiagram
    Exercises ||--o{ WorkoutSets : "exerciseId"
    Workouts ||--o{ WorkoutSets : "workoutId"

    Exercises {
        INTEGER id PK "AUTOINCREMENT"
        TEXT name "NOT NULL"
        TEXT muscleGroup "NOT NULL"
    }

    Workouts {
        INTEGER id PK "AUTOINCREMENT"
        INTEGER date "NOT NULL, timestamp (Long)"
        TEXT notes "NULL"
    }

    WorkoutSets {
        INTEGER id PK "AUTOINCREMENT"
        INTEGER workoutId FK "NOT NULL"
        INTEGER exerciseId FK "NOT NULL"
        REAL weight "NOT NULL, кг"
        INTEGER reps "NOT NULL"
    }
```

| Таблица | Поле | Тип SQLite | Ограничения |
|---|---|---|---|
| `Exercises` | `id` | `INTEGER` | PK, AUTOINCREMENT |
| | `name` | `TEXT` | NOT NULL |
| | `muscleGroup` | `TEXT` | NOT NULL |
| `Workouts` | `id` | `INTEGER` | PK, AUTOINCREMENT |
| | `date` | `INTEGER` | NOT NULL, timestamp в мс (`Long`) |
| | `notes` | `TEXT` | NULL (опционально) |
| `WorkoutSets` | `id` | `INTEGER` | PK, AUTOINCREMENT |
| | `workoutId` | `INTEGER` | NOT NULL, FK → `Workouts(id)` **ON DELETE CASCADE** |
| | `exerciseId` | `INTEGER` | NOT NULL, FK → `Exercises(id)` ON DELETE RESTRICT |
| | `weight` | `REAL` | NOT NULL, `CHECK (weight >= 0)` |
| | `reps` | `INTEGER` | NOT NULL, `CHECK (reps > 0)` |

SQL, который выполняет приложение:

```sql
CREATE TABLE Exercises (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    muscleGroup TEXT NOT NULL
);

CREATE TABLE Workouts (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    date INTEGER NOT NULL,
    notes TEXT
);

CREATE TABLE WorkoutSets (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    workoutId INTEGER NOT NULL,
    exerciseId INTEGER NOT NULL,
    weight REAL NOT NULL CHECK (weight >= 0),
    reps INTEGER NOT NULL CHECK (reps > 0),
    FOREIGN KEY (workoutId) REFERENCES Workouts(id) ON DELETE CASCADE,
    FOREIGN KEY (exerciseId) REFERENCES Exercises(id) ON DELETE RESTRICT
);

CREATE INDEX idx_workout_sets_workout ON WorkoutSets(workoutId);
CREATE INDEX idx_workout_sets_exercise ON WorkoutSets(exerciseId);
```

## Структура проекта

```
app/src/main/java/com/example/workoutdiary/
├── MainActivity.kt                     # демо-экран: добавить/удалить тренировку
├── data/
│   ├── DbContract.kt                   # имена таблиц и колонок
│   ├── WorkoutDatabaseHelper.kt        # onCreate / onUpgrade, схема, FOREIGN KEYS
│   └── WorkoutRepository.kt            # CRUD и JOIN для подходов
└── model/
    ├── Exercise.kt
    ├── Workout.kt
    ├── WorkoutSet.kt
    ├── WorkoutSetWithExercise.kt
    └── NewSet.kt
```

## Как открыть и запустить

1. Откройте папку проекта в Android Studio: **File → Open**.
2. Дождитесь Gradle Sync. Проект использует AGP 8.7.3, Kotlin 2.0.21, Gradle 8.9, `compileSdk 35`.
3. Запустите приложение на эмуляторе или устройстве с Android 7.0+ (minSdk 24).

При первом запуске создаются 4 упражнения и одна демонстрационная тренировка с подходами.
Кнопки на экране:
- **Добавить демо-тренировку** — вставляет тренировку и шесть подходов в одной транзакции.
- **Удалить последнюю тренировку (CASCADE)** — удаляет тренировку; связанные подходы удаляются
  автоматически, что видно по счётчику «Всего подходов».

## Ключевые моменты реализации

### 1. Внешние ключи обязательно включаются

В SQLite проверка внешних ключей по умолчанию **выключена**. Без этого `ON DELETE CASCADE`
не сработает, и после удаления тренировки подходы останутся «сиротами».
В `WorkoutDatabaseHelper` это сделано через `onConfigure`:

```kotlin
override fun onConfigure(db: SQLiteDatabase) {
    super.onConfigure(db)
    db.setForeignKeyConstraintsEnabled(true) // PRAGMA foreign_keys = ON
}
```

### 2. Каскадное удаление

В DDL для `workoutId` указано:

```sql
FOREIGN KEY (workoutId) REFERENCES Workouts(id) ON DELETE CASCADE
```

Достаточно удалить строку из `Workouts`:

```kotlin
repository.deleteWorkout(workoutId)
// Все строки WorkoutSets с этим workoutId удалены самим SQLite.
```

Для `exerciseId` выбран `ON DELETE RESTRICT`: упражнение из справочника нельзя удалить,
пока на него ссылаются подходы. Это защищает историю тренировок от «битых» ссылок.

### 3. Дата как Long

В `Workouts.date` хранится timestamp в миллисекундах (`System.currentTimeMillis()`),
а для отображения он форматируется через `SimpleDateFormat`. Если удобнее хранить строку
`ГГГГ-ММ-ДД`, замените тип колонки на `TEXT` и передавайте дату строкой — остальная схема
не изменится.

### 4. Транзакции

Добавление тренировки вместе с подходами выполняется атомарно:

```kotlin
database.beginTransaction()
try {
    val workoutId = addWorkout(date, notes)
    sets.forEach { addSet(workoutId, it.exerciseId, it.weight, it.reps) }
    database.setTransactionSuccessful()
} finally {
    database.endTransaction()
}
```

## Пример использования репозитория

```kotlin
val repository = WorkoutRepository(context)

val benchId = repository.addExercise("Жим лёжа", "Грудь")
val workoutId = repository.addWorkout(notes = "Тяжёлый день")

repository.addSet(workoutId, benchId, weight = 80.0, reps = 8)
repository.addSet(workoutId, benchId, weight = 85.0, reps = 6)

val sets = repository.getSetsForWorkout(workoutId)
sets.forEach { println("${it.exerciseName}: ${it.weight} кг × ${it.reps}") }

repository.deleteWorkout(workoutId) // подходы удалятся каскадно
repository.close()
```

## Ручная проверка CASCADE в SQLite

```sql
PRAGMA foreign_keys = ON;

INSERT INTO Exercises (name, muscleGroup) VALUES ('Приседания', 'Ноги');
INSERT INTO Workouts (date, notes) VALUES (1735689600000, 'Тест');
INSERT INTO WorkoutSets (workoutId, exerciseId, weight, reps)
VALUES (1, 1, 100.0, 5);

DELETE FROM Workouts WHERE id = 1;

SELECT COUNT(*) FROM WorkoutSets WHERE workoutId = 1; -- 0
```

## Замечания для реального приложения

- В демо все операции с БД выполняются в главном потоке, чтобы код был короче.
  В рабочем приложении вызывайте их из `Dispatchers.IO` (корутины) или другого фонового потока.
- `onUpgrade` в учебном проекте пересоздаёт таблицы. При развитии схемы замените это
  на последовательные миграции (`ALTER TABLE ...`), чтобы не терять данные пользователя.
- Для защиты от дублей упражнений можно добавить уникальный индекс:
  `CREATE UNIQUE INDEX ... ON Exercises(name, muscleGroup)`.
- Для больших объёмов истории пригодятся индексы по `Workouts(date)`, а также пагинация.
