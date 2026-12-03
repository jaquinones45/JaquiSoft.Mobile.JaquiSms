package com.jaquisoft.jaquisms.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jaquisoft.jaquisms.core.database.entity.GatewayCommandEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayConfigurationEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayConnectionEventEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayDiagnosticEntity
import com.jaquisoft.jaquisms.core.database.entity.GatewayRuntimeStateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GatewayRuntimeStateDao {

    @Query("SELECT * FROM gateway_runtime_state WHERE id = 1")
    suspend fun get(): GatewayRuntimeStateEntity?

    @Query("SELECT * FROM gateway_runtime_state WHERE id = 1")
    fun observe(): Flow<GatewayRuntimeStateEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GatewayRuntimeStateEntity)
}

@Dao
interface GatewayConfigurationDao {

    @Query("SELECT * FROM gateway_configuration WHERE id = 1")
    suspend fun get(): GatewayConfigurationEntity?

    @Query("SELECT * FROM gateway_configuration WHERE id = 1")
    fun observe(): Flow<GatewayConfigurationEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GatewayConfigurationEntity)
}

@Dao
interface GatewayConnectionEventDao {

    @Insert
    suspend fun insert(entity: GatewayConnectionEventEntity)

    @Query("SELECT * FROM gateway_connection_events ORDER BY at DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<GatewayConnectionEventEntity>>

    @Query("DELETE FROM gateway_connection_events WHERE at < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)
}

@Dao
interface GatewayCommandDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GatewayCommandEntity)

    @Query("SELECT * FROM gateway_commands ORDER BY receivedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<GatewayCommandEntity>>

    @Query("DELETE FROM gateway_commands WHERE receivedAt < :cutoff")
    suspend fun deleteOlderThan(cutoff: Long)
}

@Dao
interface GatewayDiagnosticDao {

    @Query("SELECT * FROM gateway_diagnostics WHERE id = 1")
    suspend fun get(): GatewayDiagnosticEntity?

    @Query("SELECT * FROM gateway_diagnostics WHERE id = 1")
    fun observe(): Flow<GatewayDiagnosticEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GatewayDiagnosticEntity)
}
