package com.walletz.app.data.entity

import androidx.compose.runtime.Immutable
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.walletz.app.data.CategoryCatalog

@Immutable
@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["need_id"]),
        Index(value = ["transfer_group_id"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val amount: Long,
    val type: String,
    val category: String,
    val note: String = "",
    val timestamp: Long,
    @ColumnInfo(name = "need_id")
    val needId: Long? = null,
    @ColumnInfo(defaultValue = "Cash")
    val walletSource: String = CategoryCatalog.WALLET_TUNAI,
    @ColumnInfo(name = "transfer_group_id")
    val transferGroupId: String? = null,
    @ColumnInfo(name = "transfer_peer_wallet")
    val transferPeerWallet: String? = null,
    @ColumnInfo(name = "is_transfer_out", defaultValue = "0")
    val isTransferOut: Boolean = false
)
