package com.walletz.app.data.entity

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(
    tableName = "pockets",
    indices = [
        Index(value = ["name"], unique = true),
        Index(value = ["sort_order"])
    ]
)
data class PocketEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "sort_order", defaultValue = "0")
    val sortOrder: Int = 0,
    @ColumnInfo(name = "icon_key", defaultValue = "cash")
    val iconKey: String = "cash",
    @ColumnInfo(name = "color_hex", defaultValue = "#D8C9A3")
    val colorHex: String = "#D8C9A3"
)
