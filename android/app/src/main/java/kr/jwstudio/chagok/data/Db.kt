package kr.jwstudio.chagok.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "vehicles")
data class VehicleEntity(
    @PrimaryKey val id: String,
    val plate: String,
    val model: String,
    val ownership: String, // corporate | personal
    val odometerKm: Double,
    val active: Boolean = true,
)

@Entity(tableName = "trips", indices = [Index("startedAt"), Index("synced")])
data class TripEntity(
    @PrimaryKey val id: String,
    val vehicleId: String,
    val driverId: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val distanceM: Long = 0,
    val odoStartKm: Double? = null,
    val odoEndKm: Double? = null,
    val purpose: String = Purpose.UNSET.code,
    val memo: String = "",
    val startAddr: String = "",
    val endAddr: String = "",
    val startLat: Double? = null,
    val startLng: Double? = null,
    val endLat: Double? = null,
    val endLng: Double? = null,
    val pausedMs: Long = 0,
    /** 일시정지 중이면 시작 시각, 아니면 null */
    val pausedAt: Long? = null,
    val flags: String = "",
    val source: String = "manual",
    /** Google polyline(precision 5). 종료 때 단순화해서 채운다 */
    val route: String? = null,
    val synced: Boolean = false,
    /** 종료 후 확인 시트를 저장(또는 나중에)했는지 */
    val reviewed: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val isRecording get() = endedAt == null
    val isPaused get() = endedAt == null && pausedAt != null
    val flagList get() = flags.split(',').filter { it.isNotBlank() }
    val purposeEnum get() = Purpose.of(purpose)
}

enum class Purpose(val code: String, val label: String) {
    BUSINESS("business", "일반 업무"),
    COMMUTE("commute", "출·퇴근"),
    PERSONAL("personal", "비업무"),
    UNSET("unset", "미선택");

    companion object {
        fun of(code: String) = entries.firstOrNull { it.code == code } ?: UNSET
    }
}

@Entity(tableName = "points", indices = [Index("tripId")])
data class PointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: String,
    val lat: Double,
    val lng: Double,
    val timeMs: Long,
    val accuracyM: Float,
    val speedMps: Float?,
    /** 일시정지 뒤 새 구간 시작이면 true (지도에서 선을 잇지 않음) */
    @ColumnInfo(defaultValue = "0") val segmentStart: Boolean = false,
)

@Entity(tableName = "consents")
data class ConsentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String, // location
    val termsVersion: String,
    val agreedAt: Long,
    val withdrawnAt: Long? = null,
    val serverId: String? = null,
    /** 서버 모드에서 서버에 기록했는지 */
    val serverRecorded: Boolean = false,
)

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles WHERE active = 1 ORDER BY plate")
    fun observeActive(): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles WHERE id = :id")
    suspend fun get(id: String): VehicleEntity?

    @Upsert suspend fun upsert(v: VehicleEntity)
    @Upsert suspend fun upsertAll(v: List<VehicleEntity>)

    @Query("UPDATE vehicles SET active = 0 WHERE id NOT IN (:keep)")
    suspend fun deactivateOthers(keep: List<String>)

    @Query("UPDATE vehicles SET odometerKm = :km WHERE id = :id")
    suspend fun setOdometer(id: String, km: Double)

    @Query("DELETE FROM vehicles")
    suspend fun clear()
}

@Dao
interface TripDao {
    @Query("SELECT * FROM trips ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips WHERE id = :id")
    fun observe(id: String): Flow<TripEntity?>

    @Query("SELECT * FROM trips WHERE id = :id")
    suspend fun get(id: String): TripEntity?

    @Query("SELECT * FROM trips WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeActive(): Flow<TripEntity?>

    @Query("SELECT * FROM trips WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun active(): TripEntity?

    /** 종료했지만 확인 시트를 아직 안 본 가장 최근 운행 */
    @Query("SELECT * FROM trips WHERE endedAt IS NOT NULL AND reviewed = 0 ORDER BY endedAt DESC LIMIT 1")
    fun observePendingReview(): Flow<TripEntity?>

    @Query("SELECT * FROM trips WHERE endedAt IS NOT NULL AND synced = 0 ORDER BY startedAt")
    suspend fun unsynced(): List<TripEntity>

    @Query("SELECT COUNT(*) FROM trips WHERE endedAt IS NOT NULL AND synced = 0")
    fun observeUnsyncedCount(): Flow<Int>

    @Query("SELECT * FROM trips WHERE vehicleId = :vehicleId AND endedAt IS NOT NULL ORDER BY endedAt DESC LIMIT 1")
    suspend fun lastEnded(vehicleId: String): TripEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insert(t: TripEntity)
    @Upsert suspend fun upsert(t: TripEntity)

    @Query("UPDATE trips SET distanceM = :m, updatedAt = :now WHERE id = :id")
    suspend fun setDistance(id: String, m: Long, now: Long = System.currentTimeMillis())

    @Query("UPDATE trips SET synced = 1, flags = :flags WHERE id = :id AND updatedAt = :updatedAt")
    suspend fun markSynced(id: String, flags: String, updatedAt: Long)

    @Query("DELETE FROM trips")
    suspend fun clear()

    @Query("DELETE FROM trips WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface PointDao {
    @Insert suspend fun insert(p: PointEntity): Long

    @Query("SELECT * FROM points WHERE tripId = :tripId ORDER BY timeMs, id")
    suspend fun forTrip(tripId: String): List<PointEntity>

    @Query("SELECT * FROM points WHERE tripId = :tripId ORDER BY timeMs DESC, id DESC LIMIT 1")
    suspend fun last(tripId: String): PointEntity?

    @Query("SELECT * FROM points WHERE tripId = :tripId ORDER BY timeMs, id LIMIT 1")
    suspend fun first(tripId: String): PointEntity?

    @Query("SELECT COUNT(*) FROM points WHERE tripId = :tripId")
    suspend fun count(tripId: String): Int

    @Query("DELETE FROM points WHERE tripId = :tripId")
    suspend fun deleteFor(tripId: String)

    @Query("DELETE FROM points")
    suspend fun clear()
}

@Dao
interface ConsentDao {
    @Query("SELECT * FROM consents ORDER BY agreedAt DESC")
    fun observeAll(): Flow<List<ConsentEntity>>

    @Query("SELECT * FROM consents WHERE kind = 'location' AND withdrawnAt IS NULL ORDER BY agreedAt DESC LIMIT 1")
    fun observeActiveLocation(): Flow<ConsentEntity?>

    @Query("SELECT * FROM consents WHERE kind = 'location' AND withdrawnAt IS NULL ORDER BY agreedAt DESC LIMIT 1")
    suspend fun activeLocation(): ConsentEntity?

    @Insert suspend fun insert(c: ConsentEntity): Long
    @Upsert suspend fun upsert(c: ConsentEntity)

    @Query("DELETE FROM consents")
    suspend fun clear()
}

@Database(
    entities = [VehicleEntity::class, TripEntity::class, PointEntity::class, ConsentEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDb : RoomDatabase() {
    abstract fun vehicles(): VehicleDao
    abstract fun trips(): TripDao
    abstract fun points(): PointDao
    abstract fun consents(): ConsentDao

    companion object {
        fun build(ctx: Context): AppDb =
            Room.databaseBuilder(ctx, AppDb::class.java, "chagok.db").build()
    }
}
