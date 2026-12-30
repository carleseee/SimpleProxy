package com.carlese.simpleproxy.app.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

class ProxyConverters {
    @TypeConverter
    fun fromProtocol(protocol: ProxyProtocol): String = protocol.name

    @TypeConverter
    fun toProtocol(raw: String): ProxyProtocol =
        runCatching { ProxyProtocol.valueOf(raw) }.getOrDefault(ProxyProtocol.SOCKS5)
}

@Dao
interface ProxyDao {
    @Query("SELECT * FROM proxy_profiles ORDER BY sortOrder ASC, updatedAt DESC")
    fun observeAll(): Flow<List<ProxyProfile>>

    @Query("SELECT * FROM proxy_profiles ORDER BY sortOrder ASC, updatedAt DESC")
    suspend fun getAllOnce(): List<ProxyProfile>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProxyProfile)

    @Query("DELETE FROM proxy_profiles WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(entities = [ProxyProfile::class], version = 2, exportSchema = false)
@TypeConverters(ProxyConverters::class)
abstract class ProxyDatabase : RoomDatabase() {
    abstract fun proxyDao(): ProxyDao

    companion object {
        @Volatile
        private var INSTANCE: ProxyDatabase? = null

        // v2 adds the favorite flag and the manual sort order; existing rows
        // keep sortOrder = 0 and stay ordered by updatedAt DESC like before.
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE proxy_profiles ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE proxy_profiles ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): ProxyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ProxyDatabase::class.java,
                    "simpleproxy.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
        }
    }
}
