package com.vyvyan.badminton.data.local

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.vyvyan.badminton.domain.model.DrillCategory
import com.vyvyan.badminton.domain.model.Hand
import com.vyvyan.badminton.domain.model.Level

/** Starter content written once, when the database is first created. Users can edit or delete it. */
object SeedData {
    data class SeedDrill(val name: String, val category: DrillCategory, val minutes: Int, val description: String)

    val drills = listOf(
        SeedDrill("Drive", DrillCategory.Drive, 10, "Fast, flat exchanges at mid-court height."),
        SeedDrill("Clear", DrillCategory.Clear, 10, "High, deep shots that push the opponent to the back line."),
        SeedDrill("Drop shot", DrillCategory.Drop, 10, "Soft shots from the back that fall just over the net."),
        SeedDrill("Smash", DrillCategory.Smash, 10, "Steep, powerful attacking shots from above the head."),
        SeedDrill("Net kill", DrillCategory.Net, 10, "Quick, sharp shots that push a loose net reply down."),
    )

    const val TRAINEE_NAME = "Vivian"
    const val TRAINEE_AVATAR = "eevee"
}

class SeedDatabaseCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        SeedData.drills.forEach {
            db.execSQL(
                "INSERT INTO drill (name, category, defaultDurationMin, defaultReps, description, archived) VALUES (?, ?, ?, NULL, ?, 0)",
                arrayOf<Any>(it.name, it.category.name, it.minutes, it.description),
            )
        }
        db.execSQL(
            "INSERT INTO trainee (name, nickname, birthYear, level, dominantHand, avatarKey, createdAt) VALUES (?, NULL, NULL, ?, ?, ?, ?)",
            arrayOf<Any>(SeedData.TRAINEE_NAME, Level.Beginner.name, Hand.Right.name, SeedData.TRAINEE_AVATAR, System.currentTimeMillis()),
        )
    }
}
