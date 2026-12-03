package com.jaquisoft.jaquisms.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jaquisoft.jaquisms.core.database.entity.GatewaySettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GatewaySettingsDao {

    @Query("SELECT * FROM gateway_settings WHERE id = ${GatewaySettingsEntity.SINGLETON_ID} LIMIT 1")
    fun observe(): Flow<GatewaySettingsEntity?>

    @Query("SELECT * FROM gateway_settings WHERE id = ${GatewaySettingsEntity.SINGLETON_ID} LIMIT 1")
    suspend fun get(): GatewaySettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GatewaySettingsEntity)
}