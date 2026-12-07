package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "clipboard_entries")
data class ClipboardEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val content: String,
  val timestampMs: Long = System.currentTimeMillis(),
  val pinned: Boolean = false,
  val useCount: Int = 1,
  val category: String = "TEXT", // TEXT, LINK, SNIPPET
)

@Entity(tableName = "user_dictionary")
data class UserWordEntity(
  @PrimaryKey val word: String,
  val languageTag: String = "EN", // EN, TG, TA
  val frequency: Int = 1,
  val isCustomAdded: Boolean = false,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "snippets")
data class SnippetEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val shortcut: String,
  val expansion: String,
  val folder: String = "General",
  val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "app_rules")
data class AppRuleEntity(
  @PrimaryKey val packageName: String,
  val modeName: String = "AUTO", // AUTO, ULTRA_LIGHTWEIGHT, PREMIUM
  val themeIdOverride: String? = null,
  val languageOverride: String? = null,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

@Dao
interface ClipboardDao {
  @Query("SELECT * FROM clipboard_entries ORDER BY pinned DESC, timestampMs DESC")
  fun observeAll(): Flow<List<ClipboardEntity>>

  @Query("SELECT * FROM clipboard_entries ORDER BY pinned DESC, timestampMs DESC LIMIT :limit")
  suspend fun getRecent(limit: Int = 50): List<ClipboardEntity>

  @Query("SELECT * FROM clipboard_entries WHERE content LIKE '%' || :query || '%' ORDER BY pinned DESC, useCount DESC, timestampMs DESC")
  fun search(query: String): Flow<List<ClipboardEntity>>

  @Query("SELECT * FROM clipboard_entries WHERE content = :content LIMIT 1")
  suspend fun findByContent(content: String): ClipboardEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entry: ClipboardEntity): Long

  @Query("UPDATE clipboard_entries SET pinned = :pinned WHERE id = :id")
  suspend fun setPinned(id: Long, pinned: Boolean)

  @Query("UPDATE clipboard_entries SET useCount = useCount + 1, timestampMs = :now WHERE id = :id")
  suspend fun incrementUse(id: Long, now: Long = System.currentTimeMillis())

  @Query("DELETE FROM clipboard_entries WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM clipboard_entries WHERE pinned = 0 AND timestampMs < :cutoffMs")
  suspend fun deleteExpired(cutoffMs: Long)

  @Query("DELETE FROM clipboard_entries WHERE pinned = 0")
  suspend fun clearUnpinned()

  @Query("DELETE FROM clipboard_entries")
  suspend fun clearAll()
}

@Dao
interface UserDictionaryDao {
  @Query("SELECT * FROM user_dictionary ORDER BY frequency DESC, word ASC")
  fun observeAll(): Flow<List<UserWordEntity>>

  @Query("SELECT * FROM user_dictionary ORDER BY frequency DESC")
  suspend fun getAllSnapshot(): List<UserWordEntity>

  @Query("SELECT * FROM user_dictionary WHERE word = :word LIMIT 1")
  suspend fun getWord(word: String): UserWordEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entity: UserWordEntity)

  @Query("DELETE FROM user_dictionary WHERE word = :word")
  suspend fun deleteWord(word: String)

  @Query("DELETE FROM user_dictionary WHERE isCustomAdded = 0")
  suspend fun clearLearnedWords()

  @Query("DELETE FROM user_dictionary")
  suspend fun clearAll()
}

@Dao
interface SnippetDao {
  @Query("SELECT * FROM snippets ORDER BY shortcut ASC")
  fun observeAll(): Flow<List<SnippetEntity>>

  @Query("SELECT * FROM snippets ORDER BY shortcut ASC")
  suspend fun getAllSnapshot(): List<SnippetEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(snippet: SnippetEntity): Long

  @Query("DELETE FROM snippets WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM snippets")
  suspend fun clearAll()
}

@Dao
interface AppRuleDao {
  @Query("SELECT * FROM app_rules ORDER BY packageName ASC")
  fun observeAll(): Flow<List<AppRuleEntity>>

  @Query("SELECT * FROM app_rules")
  suspend fun getAllSnapshot(): List<AppRuleEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(rule: AppRuleEntity)

  @Query("DELETE FROM app_rules WHERE packageName = :packageName")
  suspend fun deleteByPackage(packageName: String)

  @Query("DELETE FROM app_rules")
  suspend fun clearAll()
}

@Database(
  entities = [
    ClipboardEntity::class,
    UserWordEntity::class,
    SnippetEntity::class,
    AppRuleEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class SonicDatabase : RoomDatabase() {
  abstract fun clipboardDao(): ClipboardDao

  abstract fun userDictionaryDao(): UserDictionaryDao

  abstract fun snippetDao(): SnippetDao

  abstract fun appRuleDao(): AppRuleDao

  companion object {
    @Volatile private var INSTANCE: SonicDatabase? = null

    fun getInstance(context: Context): SonicDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                SonicDatabase::class.java,
                "sonic_keyboard.db",
              )
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
