package com.deadzone.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "route_plans")
data class RoutePlanEntity(@PrimaryKey val tripId: String, val stopsJson: String)

@Entity(tableName = "saved_routes", primaryKeys = ["tripId", "itineraryKey"])
data class SavedRouteEntity(val tripId: String, val itineraryKey: String, val routeJson: String)

@Dao
interface RouteDao {
    @Query("SELECT * FROM route_plans WHERE tripId = :tripId")
    fun observePlan(tripId: String): Flow<RoutePlanEntity?>

    @Query("SELECT * FROM route_plans WHERE tripId = :tripId")
    suspend fun plan(tripId: String): RoutePlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePlan(plan: RoutePlanEntity)

    @Query("SELECT * FROM saved_routes WHERE tripId = :tripId AND itineraryKey = :key")
    suspend fun savedRoute(tripId: String, key: String): SavedRouteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveRoute(route: SavedRouteEntity)
}
