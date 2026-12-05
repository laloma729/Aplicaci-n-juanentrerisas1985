package com.juanentrerisas.editor.data

import android.content.Context
import androidx.room.*

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val date: String,
    val type: String,
    val template: String,
    val text: String,
    val format: String,
    val filter: String,
    val speed: Float,
    val brand: Boolean,
    val published: Boolean = false
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY id DESC") suspend fun all(): List<ProjectEntity>
    @Insert suspend fun insert(project: ProjectEntity): Long
    @Update suspend fun update(project: ProjectEntity)
    @Delete suspend fun delete(project: ProjectEntity)
}

@Database(entities = [ProjectEntity::class], version = 1, exportSchema = false)
abstract class ProjectDb : RoomDatabase() {
    abstract fun projects(): ProjectDao
    companion object {
        @Volatile private var INSTANCE: ProjectDb? = null
        fun get(context: Context): ProjectDb = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, ProjectDb::class.java, "juan_editor.db").build().also { INSTANCE = it }
        }
    }
}
