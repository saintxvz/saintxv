package com.walletz.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.walletz.app.data.dao.WalletzDao
import com.walletz.app.data.entity.NeedEntity
import com.walletz.app.data.entity.PocketEntity
import com.walletz.app.data.entity.TransactionEntity

@Database(
    entities = [
        TransactionEntity::class,
        NeedEntity::class,
        PocketEntity::class
    ],
    version = WalletzDatabase.DB_VERSION,
    exportSchema = true
)
abstract class WalletzDatabase : RoomDatabase() {

    abstract fun walletzDao(): WalletzDao

    companion object {
        const val DB_NAME = "walletz.db"
        const val DB_VERSION = 7

        private fun escapeSqlString(raw: String): String = raw.replace("'", "''")

        fun seedDefaultPockets(db: SupportSQLiteDatabase) {
            CategoryCatalog.DEFAULT_POCKET_PRESETS.forEachIndexed { index, preset ->
                val escapedName = escapeSqlString(preset.name)
                val escapedIcon = escapeSqlString(preset.iconKey)
                val escapedColor = escapeSqlString(preset.colorHex)
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO pockets (name, sort_order, icon_key, color_hex)
                    VALUES ('$escapedName', $index, '$escapedIcon', '$escapedColor')
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN need_id INTEGER DEFAULT NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_timestamp ON transactions(timestamp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_need_id ON transactions(need_id)")
                db.execSQL("ALTER TABLE needs ADD COLUMN linked_tx_id INTEGER DEFAULT NULL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recurring_rules (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        amount INTEGER NOT NULL,
                        type TEXT NOT NULL,
                        category TEXT NOT NULL,
                        cycle TEXT NOT NULL,
                        next_due_millis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN walletSource TEXT NOT NULL DEFAULT 'Tunai'")
                db.execSQL("ALTER TABLE recurring_rules ADD COLUMN walletSource TEXT NOT NULL DEFAULT 'Tunai'")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN transfer_group_id TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE transactions ADD COLUMN transfer_peer_wallet TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE transactions ADD COLUMN is_transfer_out INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_transfer_group_id ON transactions(transfer_group_id)")
                db.execSQL("ALTER TABLE recurring_rules ADD COLUMN anchor_day INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS pockets (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        sort_order INTEGER NOT NULL DEFAULT 0,
                        icon_key TEXT NOT NULL DEFAULT 'cash',
                        color_hex TEXT NOT NULL DEFAULT '#D8C9A3'
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_pockets_name ON pockets(name)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_pockets_sort_order ON pockets(sort_order)")

                seedDefaultPockets(db)

                val knownLower = CategoryCatalog.DEFAULT_POCKET_PRESETS
                    .map { it.name.lowercase() }
                    .toMutableSet()
                var nextOrder = CategoryCatalog.DEFAULT_POCKET_PRESETS.size

                fun discoverFromQuery(sql: String) {
                    db.query(sql).use { cursor ->
                        while (cursor.moveToNext()) {
                            if (cursor.isNull(0)) continue
                            val raw = cursor.getString(0)?.trim().orEmpty()
                            if (raw.isEmpty()) continue
                            val normalized = CategoryCatalog.normalizeWalletSource(raw)
                            val key = normalized.lowercase()
                            if (knownLower.add(key)) {
                                val preset = CategoryCatalog.inferPresetForName(normalized)
                                db.execSQL(
                                    """
                                    INSERT OR IGNORE INTO pockets (name, sort_order, icon_key, color_hex)
                                    VALUES ('${escapeSqlString(normalized)}', $nextOrder, '${escapeSqlString(preset.iconKey)}', '${escapeSqlString(preset.colorHex)}')
                                    """.trimIndent()
                                )
                                nextOrder++
                            }
                        }
                    }
                }

                discoverFromQuery("SELECT DISTINCT walletSource FROM transactions")
                discoverFromQuery("SELECT DISTINCT transfer_peer_wallet FROM transactions WHERE transfer_peer_wallet IS NOT NULL")
                discoverFromQuery("SELECT DISTINCT walletSource FROM recurring_rules")
            }
        }

        /**
         * Migrates legacy Indonesian default pockets ("Tunai", "Tabungan", "Darurat"),
         * category names, adjustment titles, and column defaults to Full English ("Cash").
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                fun renamePocketIfTargetMissing(oldName: String, newName: String) {
                    var hasNew = false
                    db.query("SELECT COUNT(*) FROM pockets WHERE LOWER(TRIM(name)) = LOWER(?)", arrayOf(newName)).use { c ->
                        if (c.moveToFirst()) hasNew = c.getInt(0) > 0
                    }
                    if (!hasNew) {
                        db.execSQL(
                            "UPDATE pockets SET name = ? WHERE LOWER(TRIM(name)) = LOWER(?)",
                            arrayOf(newName, oldName)
                        )
                    } else {
                        db.execSQL("DELETE FROM pockets WHERE LOWER(TRIM(name)) = LOWER(?)", arrayOf(oldName))
                    }
                }

                renamePocketIfTargetMissing("Tunai", CategoryCatalog.WALLET_TUNAI)
                renamePocketIfTargetMissing("Tabungan", "Savings")
                renamePocketIfTargetMissing("Darurat", "Emergency")

                val categoryCases = """
                    CASE LOWER(TRIM(category))
                        WHEN 'makan & minum' THEN 'Food & Drinks'
                        WHEN 'transportasi' THEN 'Transportation'
                        WHEN 'kuliah & tugas' THEN 'Study & Tasks'
                        WHEN 'kos & tagihan' THEN 'Rent & Bills'
                        WHEN 'hiburan & hobi' THEN 'Leisure & Hobbies'
                        WHEN 'kesehatan' THEN 'Health'
                        WHEN 'uang saku' THEN 'Allowance'
                        WHEN 'gaji / freelance' THEN 'Salary / Freelance'
                        WHEN 'beasiswa' THEN 'Scholarship'
                        WHEN 'hadiah / bonus' THEN 'Gift / Bonus'
                        WHEN 'lainnya' THEN 'Other'
                        WHEN 'penyesuaian' THEN 'Adjustment'
                        WHEN 'transfer' THEN 'Transfer'
                        ELSE category
                    END
                """.trimIndent()

                val walletCases = """
                    CASE LOWER(TRIM(walletSource))
                        WHEN 'tunai' THEN 'Cash'
                        WHEN 'cash' THEN 'Cash'
                        WHEN 'tabungan' THEN 'Savings'
                        WHEN 'darurat' THEN 'Emergency'
                        ELSE walletSource
                    END
                """.trimIndent()

                val peerWalletCases = """
                    CASE
                        WHEN transfer_peer_wallet IS NULL THEN NULL
                        WHEN LOWER(TRIM(transfer_peer_wallet)) IN ('tunai', 'cash') THEN 'Cash'
                        WHEN LOWER(TRIM(transfer_peer_wallet)) = 'tabungan' THEN 'Savings'
                        WHEN LOWER(TRIM(transfer_peer_wallet)) = 'darurat' THEN 'Emergency'
                        ELSE transfer_peer_wallet
                    END
                """.trimIndent()

                val titleExpr = """
                    CASE
                        WHEN LOWER(TRIM(category)) IN ('penyesuaian', 'adjustment') THEN
                            REPLACE(
                                REPLACE(
                                    REPLACE(
                                        REPLACE(title, 'Penyesuaian Saldo', 'Balance Adjustment'),
                                        '(Tunai)', '(Cash)'
                                    ),
                                    '(Tabungan)', '(Savings)'
                                ),
                                '(Darurat)', '(Emergency)'
                            )
                        ELSE title
                    END
                """.trimIndent()

                val noteExpr = """
                    CASE LOWER(TRIM(note))
                        WHEN 'penyesuaian saldo manual' THEN 'Manual balance adjustment'
                        WHEN 'dari daftar kebutuhan' THEN 'From needs list'
                        WHEN 'transaksi rutin otomatis' THEN 'Automatic recurring transaction'
                        ELSE note
                    END
                """.trimIndent()

                // Recreate transactions table so column default matches @ColumnInfo(defaultValue = "Cash")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS transactions_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        amount INTEGER NOT NULL,
                        type TEXT NOT NULL,
                        category TEXT NOT NULL,
                        note TEXT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        need_id INTEGER,
                        walletSource TEXT NOT NULL DEFAULT 'Cash',
                        transfer_group_id TEXT,
                        transfer_peer_wallet TEXT,
                        is_transfer_out INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO transactions_new (
                        id, title, amount, type, category, note, timestamp,
                        need_id, walletSource, transfer_group_id, transfer_peer_wallet, is_transfer_out
                    )
                    SELECT
                        id,
                        $titleExpr,
                        amount,
                        type,
                        $categoryCases,
                        $noteExpr,
                        timestamp,
                        need_id,
                        $walletCases,
                        transfer_group_id,
                        $peerWalletCases,
                        is_transfer_out
                    FROM transactions
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE transactions")
                db.execSQL("ALTER TABLE transactions_new RENAME TO transactions")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_timestamp ON transactions(timestamp)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_need_id ON transactions(need_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_transfer_group_id ON transactions(transfer_group_id)")

                // Update needs categories
                db.execSQL("UPDATE needs SET category = $categoryCases")

                // Recreate recurring_rules table so column default matches @ColumnInfo(defaultValue = "Cash")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recurring_rules_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        amount INTEGER NOT NULL,
                        type TEXT NOT NULL,
                        category TEXT NOT NULL,
                        cycle TEXT NOT NULL,
                        next_due_millis INTEGER NOT NULL,
                        walletSource TEXT NOT NULL DEFAULT 'Cash',
                        anchor_day INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO recurring_rules_new (
                        id, title, amount, type, category, cycle, next_due_millis, walletSource, anchor_day
                    )
                    SELECT
                        id,
                        title,
                        amount,
                        type,
                        $categoryCases,
                        cycle,
                        next_due_millis,
                        $walletCases,
                        anchor_day
                    FROM recurring_rules
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE recurring_rules")
                db.execSQL("ALTER TABLE recurring_rules_new RENAME TO recurring_rules")
            }
        }

        /**
         * Recurring feature was removed. The entity is no longer part of the schema, so the
         * version must be bumped (Room identity hash changes). Existing `recurring_rules` rows
         * are intentionally left untouched (orphan table, ignored by Room).
         * To also reclaim the space: db.execSQL("DROP TABLE IF EXISTS recurring_rules")
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // no-op
            }
        }

        private val SEED_CALLBACK = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                seedDefaultPockets(db)
            }
        }

        @Volatile
        private var INSTANCE: WalletzDatabase? = null

        fun getInstance(context: Context): WalletzDatabase {
            return INSTANCE ?: synchronized(this) {
                // Cek ulang di dalam lock: thread lain mungkin sudah membuat instance saat kita menunggu.
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WalletzDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .addCallback(SEED_CALLBACK)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
