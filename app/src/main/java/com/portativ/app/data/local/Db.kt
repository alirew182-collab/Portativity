package com.portativ.app.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** Офлайн-кэш ответов API (ключ → JSON) — кэшируется всё, что пришло с сервера. */
@Entity(tableName = "cache")
data class CacheEntity(@PrimaryKey val key: String, val json: String, val updatedAt: Long)

@Entity(tableName = "favorites")
data class FavoriteEntity(@PrimaryKey val deviceId: String, val targetKzt: Double? = null, val lastKzt: Double? = null, val addedAt: Long = System.currentTimeMillis())

@Dao
interface CacheDao {
    @Query("SELECT * FROM cache WHERE `key` = :key") suspend fun get(key: String): CacheEntity?
    @Query("SELECT * FROM cache WHERE `key` = :key") fun observe(key: String): Flow<CacheEntity?>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(e: CacheEntity)
    @Query("DELETE FROM cache") suspend fun clear()
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites ORDER BY addedAt DESC") fun observe(): Flow<List<FavoriteEntity>>
    @Query("SELECT * FROM favorites") suspend fun all(): List<FavoriteEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(e: FavoriteEntity)
    @Query("DELETE FROM favorites WHERE deviceId = :id") suspend fun delete(id: String)
}

@Database(entities = [CacheEntity::class, FavoriteEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cache(): CacheDao
    abstract fun favorites(): FavoriteDao
}
