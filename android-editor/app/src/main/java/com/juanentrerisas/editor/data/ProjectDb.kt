package com.juanentrerisas.editor.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    val published: Boolean = false,
    /** Todos los parámetros de la edición en JSON. Vacío en proyectos antiguos. */
    @ColumnInfo(defaultValue = "''") val params: String = ""
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY id DESC") suspend fun all(): List<ProjectEntity>
    @Insert suspend fun insert(project: ProjectEntity): Long
    @Update suspend fun update(project: ProjectEntity)
    @Delete suspend fun delete(project: ProjectEntity)
}

@Database(entities = [ProjectEntity::class], version = 2, exportSchema = false)
abstract class ProjectDb : RoomDatabase() {
    abstract fun projects(): ProjectDao
    companion object {
        private val V1_V2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE projects ADD COLUMN params TEXT NOT NULL DEFAULT ''")
            }
        }
        @Volatile private var INSTANCE: ProjectDb? = null
        fun get(context: Context): ProjectDb = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext, ProjectDb::class.java, "juan_editor.db")
                .addMigrations(V1_V2).build().also { INSTANCE = it }
        }
    }
}
