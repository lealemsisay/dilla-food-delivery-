package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CartItemEntity::class,
        DeliveryOrderEntity::class,
        SavedAddressEntity::class,
        FavoriteVendorEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class SwiftDropDatabase : RoomDatabase() {
    abstract fun swiftDropDao(): SwiftDropDao

    companion object {
        @Volatile
        private var instance: SwiftDropDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE delivery_orders ADD COLUMN ownerUid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE delivery_orders ADD COLUMN remoteId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE delivery_orders ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING'")
                db.execSQL("ALTER TABLE delivery_orders ADD COLUMN updatedAtRemote INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE saved_addresses ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE saved_addresses ADD COLUMN ownerUid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_addresses ADD COLUMN remoteId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE saved_addresses ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING'")
                db.execSQL("ALTER TABLE saved_addresses ADD COLUMN updatedAtRemote INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE favorite_vendors ADD COLUMN ownerUid TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE favorite_vendors ADD COLUMN remoteId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE favorite_vendors ADD COLUMN syncStatus TEXT NOT NULL DEFAULT 'PENDING'")
            }
        }

        fun getInstance(context: Context): SwiftDropDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SwiftDropDatabase::class.java,
                    "swiftdrop_delivery.db",
                ).addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
