package com.example.data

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

@Entity(tableName = "driver_profiles")
data class DriverProfileEntity(
  @PrimaryKey val id: String,
  val nameAr: String,
  val nameEn: String,
  val phone: String,
  val vehicleMakeModel: String,
  val vehicleYear: Int,
  val vehicleColorAr: String,
  val vehicleColorEn: String,
  val plateAr: String,
  val plateEn: String,
  val insurerAr: String,
  val insurerEn: String,
  val policyNumber: String,
  val policyType: String,
  val policyValidUntil: String,
  val truthLevel: String,
)

@Entity(tableName = "vehicles")
data class VehicleEntity(
  @PrimaryKey val id: String,
  val makeAr: String,
  val makeEn: String,
  val modelAr: String,
  val modelEn: String,
  val year: Int,
  val colorKey: String,
  val plateAr: String,
  val plateEn: String,
  val vin: String?,
  val isSelected: Boolean,
  val truthLevel: String,
)

@Entity(tableName = "cases")
data class CaseEntity(
  @PrimaryKey val id: String,
  val referenceCode: String,
  val titleAr: String,
  val titleEn: String,
  val locationAr: String,
  val locationEn: String,
  val incidentDate: String,
  val updatedAt: String,
  val truthLevel: String,
)

@Entity(tableName = "case_events")
data class CaseEventEntity(
  @PrimaryKey val id: String,
  val caseId: String,
  val sequenceIndex: Int,
  val eventName: String,
  val approved: Boolean?,
  val role: String,
  val timestamp: String,
  val truthLevel: String,
  val noteKey: String,
)

@Entity(tableName = "evidence_items")
data class EvidenceEntity(
  @PrimaryKey val id: String,
  val caseId: String,
  val kind: String,
  val sha256: String,
  val capturedAt: String,
  val byteCount: Long,
  val labelAr: String,
  val labelEn: String,
  val truthLevel: String,
)

@Entity(tableName = "capture_slots", primaryKeys = ["caseId", "slotId"])
data class CaptureSlotEntity(
  val caseId: String,
  val slotId: String,
  val status: String, // pending | captured | skipped
  val evidenceId: String?,
  val damage: Boolean,
  val skipReason: String?,
  val localFilePath: String?,
  val updatedAt: String,
)

@Entity(tableName = "report_details")
data class ReportDetailsEntity(
  @PrimaryKey val caseId: String,
  val currentStep: Int,
  val payloadJson: String,
  val sha256: String,
  val updatedAt: String,
)

@Entity(tableName = "case_messages")
data class CaseMessageEntity(
  @PrimaryKey val id: String,
  val caseId: String,
  val fromAssessor: Boolean,
  val body: String,
  val attachmentLabel: String?,
  val timestamp: String,
  val isRead: Boolean,
)

@Entity(tableName = "notifications")
data class NotificationEntity(
  @PrimaryKey val id: String,
  val caseId: String?,
  val titleAr: String,
  val titleEn: String,
  val bodyAr: String,
  val bodyEn: String,
  val timestamp: String,
  val isUnread: Boolean,
  val truthLevel: String,
)

@Entity(tableName = "case_workshops")
data class CaseWorkshopEntity(
  @PrimaryKey val caseId: String,
  val workshopId: String,
  val repairStage: String,
  val rejectionNote: String,
  val rejectionPhotoCount: Int,
  val updatedAt: String,
)

@Dao
interface TammatDao {
  @Query("SELECT * FROM driver_profiles LIMIT 1")
  fun observeDriverProfile(): Flow<DriverProfileEntity?>

  @Query("SELECT * FROM driver_profiles LIMIT 1")
  suspend fun getDriverProfileOnce(): DriverProfileEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDriverProfile(profile: DriverProfileEntity)

  @Query("SELECT * FROM vehicles ORDER BY isSelected DESC, year DESC, id ASC")
  fun observeVehicles(): Flow<List<VehicleEntity>>

  @Query("SELECT COUNT(*) FROM vehicles")
  suspend fun countVehicles(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertVehicles(vehicles: List<VehicleEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertVehicle(vehicle: VehicleEntity)

  @Query("UPDATE vehicles SET isSelected = CASE WHEN id = :vehicleId THEN 1 ELSE 0 END")
  suspend fun selectVehicle(vehicleId: String)

  @Query("SELECT * FROM cases ORDER BY updatedAt DESC")
  fun observeCases(): Flow<List<CaseEntity>>

  @Query("SELECT COUNT(*) FROM cases")
  suspend fun countCases(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCase(caseEntity: CaseEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCases(cases: List<CaseEntity>)

  @Query("SELECT * FROM case_events ORDER BY caseId, sequenceIndex ASC")
  fun observeAllEvents(): Flow<List<CaseEventEntity>>

  @Query("SELECT * FROM case_events WHERE caseId = :caseId ORDER BY sequenceIndex ASC")
  suspend fun getEventsForCase(caseId: String): List<CaseEventEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertEvents(events: List<CaseEventEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertEvent(event: CaseEventEntity)

  @Query("SELECT * FROM evidence_items ORDER BY id ASC")
  fun observeAllEvidence(): Flow<List<EvidenceEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertEvidence(items: List<EvidenceEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertEvidenceItem(item: EvidenceEntity)

  @Query("SELECT * FROM capture_slots WHERE caseId = :caseId")
  fun observeCaptureSlots(caseId: String): Flow<List<CaptureSlotEntity>>

  @Query("SELECT * FROM capture_slots WHERE caseId = :caseId")
  suspend fun getCaptureSlotsOnce(caseId: String): List<CaptureSlotEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCaptureSlot(slot: CaptureSlotEntity)

  @Query("DELETE FROM capture_slots WHERE caseId = :caseId AND slotId = :slotId")
  suspend fun deleteCaptureSlot(caseId: String, slotId: String)

  @Query("DELETE FROM capture_slots")
  suspend fun clearCaptureSlots()

  @Query("SELECT * FROM report_details WHERE caseId = :caseId LIMIT 1")
  fun observeReportDetails(caseId: String): Flow<ReportDetailsEntity?>

  @Query("SELECT * FROM report_details WHERE caseId = :caseId LIMIT 1")
  suspend fun getReportDetailsOnce(caseId: String): ReportDetailsEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertReportDetails(entity: ReportDetailsEntity)

  @Query("DELETE FROM report_details")
  suspend fun clearReportDetails()

  @Query("SELECT * FROM evidence_items WHERE caseId = :caseId AND kind = 'photo' ORDER BY capturedAt ASC LIMIT 1")
  suspend fun getFirstPhotoEvidence(caseId: String): EvidenceEntity?

  @Query("SELECT localFilePath FROM capture_slots WHERE caseId = :caseId AND slotId = 'otherPlate' AND localFilePath IS NOT NULL LIMIT 1")
  suspend fun getOtherPlatePhotoPath(caseId: String): String?

  @Query("DELETE FROM driver_profiles")
  suspend fun clearProfiles()

  @Query("DELETE FROM vehicles")
  suspend fun clearVehicles()

  @Query("DELETE FROM cases")
  suspend fun clearCases()

  @Query("DELETE FROM case_events WHERE caseId = :caseId")
  suspend fun deleteEventsForCase(caseId: String)

  @Query("SELECT * FROM case_messages WHERE caseId = :caseId ORDER BY timestamp ASC, id ASC")
  fun observeMessagesForCase(caseId: String): Flow<List<CaseMessageEntity>>

  @Query("SELECT COUNT(*) FROM case_messages WHERE caseId = :caseId")
  suspend fun countMessagesForCase(caseId: String): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertMessage(message: CaseMessageEntity)

  @Query("DELETE FROM case_messages")
  suspend fun clearMessages()

  @Query("SELECT * FROM notifications ORDER BY timestamp DESC, id DESC")
  fun observeNotifications(): Flow<List<NotificationEntity>>

  @Query("SELECT COUNT(*) FROM notifications")
  suspend fun countNotifications(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertNotification(notification: NotificationEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertNotifications(notifications: List<NotificationEntity>)

  @Query("UPDATE notifications SET isUnread = 0")
  suspend fun markAllNotificationsRead()

  @Query("UPDATE notifications SET isUnread = 0 WHERE id = :id")
  suspend fun markNotificationRead(id: String)

  @Query("DELETE FROM notifications")
  suspend fun clearNotifications()

  @Query("SELECT * FROM case_workshops WHERE caseId = :caseId LIMIT 1")
  fun observeWorkshopSelection(caseId: String): Flow<CaseWorkshopEntity?>

  @Query("SELECT * FROM case_workshops WHERE caseId = :caseId LIMIT 1")
  suspend fun getWorkshopSelectionOnce(caseId: String): CaseWorkshopEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertWorkshopSelection(entity: CaseWorkshopEntity)

  @Query("DELETE FROM case_workshops")
  suspend fun clearWorkshops()

  @Query("DELETE FROM case_events")
  suspend fun clearEvents()

  @Query("DELETE FROM evidence_items")
  suspend fun clearEvidence()
}

@Database(
  entities = [
    DriverProfileEntity::class,
    VehicleEntity::class,
    CaseEntity::class,
    CaseEventEntity::class,
    EvidenceEntity::class,
    CaptureSlotEntity::class,
    ReportDetailsEntity::class,
    CaseMessageEntity::class,
    NotificationEntity::class,
    CaseWorkshopEntity::class,
  ],
  version = 5,
  exportSchema = false,
)
abstract class TammatDatabase : RoomDatabase() {
  abstract fun tammatDao(): TammatDao

  companion object {
    @Volatile private var instance: TammatDatabase? = null

    fun getInstance(context: Context): TammatDatabase =
      instance ?: synchronized(this) {
        instance
          ?: Room.databaseBuilder(
              context.applicationContext,
              TammatDatabase::class.java,
              "tammat_local.db",
            )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
            .also { instance = it }
      }
  }
}
