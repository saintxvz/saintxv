package com.walletz.app.data.entity

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Immutable
@Entity(tableName = "needs")
data class NeedEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "estimated_cost")
    val estimatedCost: Long,
    val category: String,
    @ColumnInfo(name = "is_fulfilled")
    val isFulfilled: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "linked_tx_id")
    val linkedTxId: Long? = null
)
