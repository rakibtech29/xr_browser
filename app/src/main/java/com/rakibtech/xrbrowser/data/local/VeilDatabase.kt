package com.rakibtech.xrbrowser.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.rakibtech.xrbrowser.data.model.BrowserProfile
import com.rakibtech.xrbrowser.data.model.CustomFingerprintEntity
import com.rakibtech.xrbrowser.data.model.DeviceCategory
import com.rakibtech.xrbrowser.data.model.FingerprintVault
import com.rakibtech.xrbrowser.data.model.ProfileCookieEntry
import com.rakibtech.xrbrowser.data.model.ProfileWithProxy
import com.rakibtech.xrbrowser.data.model.ProxyConfig
import com.rakibtech.xrbrowser.data.model.ProxyStatus
import com.rakibtech.xrbrowser.data.model.ProxyType
import com.rakibtech.xrbrowser.data.model.VeilUrls
import com.rakibtech.xrbrowser.data.model.WebRtcMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class VeilTypeConverters {
    @TypeConverter
    fun fromDeviceCategory(value: DeviceCategory): String = value.name

    @TypeConverter
    fun toDeviceCategory(value: String): DeviceCategory =
        runCatching { DeviceCategory.valueOf(value) }.getOrDefault(DeviceCategory.ANDROID)

    @TypeConverter
    fun fromWebRtcMode(value: WebRtcMode): String = value.name

    @TypeConverter
    fun toWebRtcMode(value: String): WebRtcMode =
        runCatching { WebRtcMode.valueOf(value) }.getOrDefault(WebRtcMode.DISABLED)

    @TypeConverter
    fun fromProxyType(value: ProxyType): String = value.name

    @TypeConverter
    fun toProxyType(value: String): ProxyType =
        runCatching { ProxyType.valueOf(value) }.getOrDefault(ProxyType.HTTP)

    @TypeConverter
    fun fromProxyStatus(value: ProxyStatus): String = value.name

    @TypeConverter
    fun toProxyStatus(value: String): ProxyStatus =
        runCatching { ProxyStatus.valueOf(value) }.getOrDefault(ProxyStatus.UNTESTED)
}

@Dao
interface ProfileDao {
    @Transaction
    @Query("SELECT * FROM browser_profiles ORDER BY isPinned DESC, COALESCE(lastLaunchedAt, createdAt) DESC")
    fun observeProfilesWithProxy(): Flow<List<ProfileWithProxy>>

    @Transaction
    @Query("SELECT * FROM browser_profiles WHERE id = :id LIMIT 1")
    fun observeProfileWithProxy(id: Long): Flow<ProfileWithProxy?>

    @Transaction
    @Query("SELECT * FROM browser_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileWithProxy(id: Long): ProfileWithProxy?

    @Query("SELECT * FROM browser_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileById(id: Long): BrowserProfile?

    @Query("SELECT COUNT(*) FROM browser_profiles")
    suspend fun countProfiles(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: BrowserProfile): Long

    @Update
    suspend fun updateProfile(profile: BrowserProfile)

    @Delete
    suspend fun deleteProfile(profile: BrowserProfile)

    @Query("DELETE FROM browser_profiles WHERE id = :id")
    suspend fun deleteProfileById(id: Long)

    @Query("UPDATE browser_profiles SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("UPDATE browser_profiles SET launchCount = launchCount + 1, lastLaunchedAt = :timestamp WHERE id = :id")
    suspend fun recordLaunch(id: Long, timestamp: Long)

    @Query("UPDATE browser_profiles SET cookieCount = :count WHERE id = :id")
    suspend fun updateCookieCount(id: Long, count: Int)
}

@Dao
interface ProxyDao {
    @Query("SELECT * FROM proxies ORDER BY CASE lastStatus WHEN 'ONLINE' THEN 0 WHEN 'CHECKING' THEN 1 WHEN 'UNTESTED' THEN 2 ELSE 3 END, createdAt DESC")
    fun observeAllProxies(): Flow<List<ProxyConfig>>

    @Query("SELECT * FROM proxies")
    suspend fun getAllProxies(): List<ProxyConfig>

    @Query("SELECT * FROM proxies WHERE id = :id LIMIT 1")
    suspend fun getProxyById(id: Long): ProxyConfig?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProxy(proxy: ProxyConfig): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProxies(proxies: List<ProxyConfig>): List<Long>

    @Update
    suspend fun updateProxy(proxy: ProxyConfig)

    @Query("DELETE FROM proxies WHERE id = :id")
    suspend fun deleteProxyById(id: Long)

    @Query("SELECT COUNT(*) FROM browser_profiles WHERE proxyId = :proxyId")
    suspend fun countAssignedProfiles(proxyId: Long): Int
}

@Dao
interface CookieDao {
    @Query("SELECT * FROM profile_cookies WHERE profileId = :profileId")
    suspend fun getCookiesForProfile(profileId: Long): List<ProfileCookieEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCookie(entry: ProfileCookieEntry)

    @Query("DELETE FROM profile_cookies WHERE profileId = :profileId")
    suspend fun clearCookiesForProfile(profileId: Long)

    @Query("DELETE FROM profile_cookies")
    suspend fun clearAllCookies()
}

@Dao
interface CustomFingerprintDao {
    @Query("SELECT * FROM custom_fingerprints ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CustomFingerprintEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CustomFingerprintEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<CustomFingerprintEntity>)

    @Query("DELETE FROM custom_fingerprints WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [
        BrowserProfile::class,
        ProxyConfig::class,
        ProfileCookieEntry::class,
        CustomFingerprintEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
@TypeConverters(VeilTypeConverters::class)
abstract class VeilDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun proxyDao(): ProxyDao
    abstract fun cookieDao(): CookieDao
    abstract fun customFingerprintDao(): CustomFingerprintDao

    companion object {
        @Volatile
        private var INSTANCE: VeilDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_fingerprints` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `vendorTag` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `osName` TEXT NOT NULL,
                        `osVersion` TEXT NOT NULL,
                        `browserName` TEXT NOT NULL,
                        `browserVersion` TEXT NOT NULL,
                        `userAgent` TEXT NOT NULL,
                        `platform` TEXT NOT NULL,
                        `screenWidth` INTEGER NOT NULL,
                        `screenHeight` INTEGER NOT NULL,
                        `devicePixelRatio` REAL NOT NULL,
                        `hardwareConcurrency` INTEGER NOT NULL,
                        `deviceMemoryGb` INTEGER NOT NULL,
                        `webglVendor` TEXT NOT NULL,
                        `webglRenderer` TEXT NOT NULL,
                        `defaultTimezone` TEXT NOT NULL,
                        `defaultLanguage` TEXT NOT NULL,
                        `touchPoints` INTEGER NOT NULL,
                        `isDesktop` INTEGER NOT NULL,
                        `realismScore` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        fun getInstance(context: Context): VeilDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): VeilDatabase {
            lateinit var db: VeilDatabase
            db = Room.databaseBuilder(
                context,
                VeilDatabase::class.java,
                "veil_browser.db",
            )
                .addMigrations(MIGRATION_1_2)
                .addCallback(object : Callback() {
                    override fun onCreate(sqliteDb: SupportSQLiteDatabase) {
                        super.onCreate(sqliteDb)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedInitialProfiles(db.profileDao())
                        }
                    }
                })
                .build()
            return db
        }

        private suspend fun seedInitialProfiles(profileDao: ProfileDao) {
            if (profileDao.countProfiles() > 0) return
            val iphone = FingerprintVault.findById("ios_16_pro_max")
            val macbook = FingerprintVault.findById("macos_mbp_m4_max")
            val s25 = FingerprintVault.findById("android_s25_ultra")

            profileDao.insertProfile(
                BrowserProfile.fromPreset(
                    name = "Main iOS Identity",
                    preset = iphone,
                    groupTag = "Work",
                    accentIndex = 0,
                    isPinned = true,
                    startUrl = VeilUrls.LAB_URL,
                    notes = "Primary mobile stealth profile tuned for high realism.",
                ),
            )
            profileDao.insertProfile(
                BrowserProfile.fromPreset(
                    name = "Studio macOS M4",
                    preset = macbook,
                    groupTag = "Research",
                    accentIndex = 1,
                    startUrl = VeilUrls.LAB_URL,
                    notes = "Desktop Safari/Chrome research workspace with WebGL spoofing.",
                ),
            )
            profileDao.insertProfile(
                BrowserProfile.fromPreset(
                    name = "Commerce Galaxy S25",
                    preset = s25,
                    groupTag = "E-Commerce",
                    accentIndex = 2,
                    startUrl = VeilUrls.LAB_URL,
                    notes = "Isolated shopping and QA session profile.",
                ),
            )
        }
    }
}
