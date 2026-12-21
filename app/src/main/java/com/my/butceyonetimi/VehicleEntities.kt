package com.my.butceyonetimi

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(
    tableName = "vehicles",
    indices = [androidx.room.Index(value = ["remoteId"], unique = true)]
)
data class Vehicle(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val plate: String,
    val brand: String? = null,
    val model: String? = null,
    val year: Int? = null,
    val fuelType: String? = null,
    val vehicleType: String? = null,
    val currentMileage: Int = 0,
    val remoteId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val createdBy: String? = null,
    val updatedBy: String? = null,
    val isDeleted: Boolean = false,
    val isShared: Boolean = false,
    val householdId: String? = null,
    val chassisNumber: String? = null,
    val engineNumber: String? = null,
    val registrationDate: Long? = null,
    val registrationSeriesNumber: String? = null,
    val installmentType: String? = null,
    val insuranceStartDate: Long? = null,
    val cascoStartDate: Long? = null,
    val inspectionDate: Long? = null,
    val exhaustEmissionDate: Long? = null,
    val purchasePrice: Double? = null,
    val insuranceCompany: String? = null,
    val insurancePolicyNo: String? = null,
    val cascoCompany: String? = null,
    val cascoPolicyNo: String? = null
)

@Entity(
    tableName = "vehicle_maintenances",
    indices = [androidx.room.Index(value = ["remoteId"], unique = true)]
)
data class VehicleMaintenance(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val vehicleId: Int,
    val description: String,
    val mileage: Int,
    val date: Long,
    val cost: Double,
    val type: String, // Periyodik, Ağır Bakım, vb.
    val location: String? = null,
    val replacedParts: String? = null,
    val nextMaintenanceMileage: Int? = null,
    val nextMaintenanceDate: Long? = null,
    val remoteId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val createdBy: String? = null,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "vehicle_expenses",
    indices = [androidx.room.Index(value = ["remoteId"], unique = true)]
)
data class VehicleExpense(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val vehicleId: Int,
    val description: String,
    val amount: Double,
    val date: Long,
    val mileage: Int? = null, // KM bilgisi eklendi
    val category: String? = null, // Opsiyonel hale getirildi
    val details: String? = null, // Yeni eklenen alan
    val paymentId: Int? = null,
    val maintenanceId: Int? = null,
    val remoteId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val createdBy: String? = null,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "vehicle_services",
    indices = [androidx.room.Index(value = ["remoteId"], unique = true)]
)
data class VehicleServiceReminder(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val vehicleId: Int,
    val serviceName: String, // Muayene, Kasko, Trafik Sigortası
    val expiryDate: Long,
    val reminderDays: Int = 0,
    val reminderDate: Long = 0L,
    val isCompleted: Boolean = false,
    val maintenanceId: Int? = null,
    val maintenanceRemoteId: String? = null,
    val remoteId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val createdBy: String? = null,
    val isDeleted: Boolean = false,
    val note: String? = null
)

@Entity(
    tableName = "driver_licenses",
    indices = [androidx.room.Index(value = ["remoteId"], unique = true)]
)
data class DriverLicense(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val licenseNumber: String, // Seri No
    val licenseClass: String, // Belge Sınıfı (B, A2, C, vb.)
    val expiryDate: Long, // Son Geçerlilik Tarihi
    val reminderDate: Long = 0L, // Önceden Hatırlatma Zamanı
    val note: String? = null,
    val remoteId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val createdBy: String? = null,
    val isDeleted: Boolean = false
)
