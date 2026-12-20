package ch.rodriges17.steptrack

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity data class Reading(@PrimaryKey val utc: Long, val endUtc: Long, val day: String,
    val offset: Int, val inferred: Boolean, val steps: Long, val changed: Long)
@Entity data class Goal(@PrimaryKey val day: String, val amount: Int, val changed: Long)
@Entity data class Exclusion(@PrimaryKey val first: String, val last: String)

@Dao interface Archive {
    @Query("SELECT * FROM Reading ORDER BY utc") fun readings(): Flow<List<Reading>>
    @Query("SELECT * FROM Goal ORDER BY day") fun goals(): Flow<List<Goal>>
    @Query("SELECT * FROM Exclusion") suspend fun exclusions(): List<Exclusion>
    @Query("SELECT * FROM Reading WHERE utc >= :start AND utc < :end")
    suspend fun range(start: Long, end: Long): List<Reading>
    @Upsert suspend fun save(rows: List<Reading>)
    @Upsert suspend fun goal(goal: Goal)
    @Upsert suspend fun block(exclusion: Exclusion)
    @Query("DELETE FROM Reading WHERE day BETWEEN :first AND :last")
    suspend fun erase(first: String, last: String)
    @Query("DELETE FROM Goal") suspend fun clearGoals()
    @Query("DELETE FROM Exclusion") suspend fun clearBlocks()
}

@Database(entities = [Reading::class, Goal::class, Exclusion::class], version = 1, exportSchema = false)
abstract class StepDatabase : RoomDatabase() {
    abstract fun archive(): Archive
    companion object {
        @Volatile private var instance: StepDatabase? = null
        fun open(context: Context) = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, StepDatabase::class.java,
                "steps.db").build().also { instance = it }
        }
    }
}
