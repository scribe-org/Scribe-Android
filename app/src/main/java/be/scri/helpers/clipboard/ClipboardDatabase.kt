package be.scri.helpers.clipboard

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [ClipboardItem::class], version = 2, exportSchema = false)
abstract class ClipboardDatabase : RoomDatabase() {
    abstract fun clipboardDao(): ClipboardDao

    companion object {
        internal val MIGRATION_1_2 =
            object : Migration(1, 2) {
                override fun migrate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        "ALTER TABLE clipboard_items ADD COLUMN tipKey TEXT",
                    )
                }
            }

        @Volatile
        private var instance: ClipboardDatabase? = null

        fun getDatabase(context: Context): ClipboardDatabase =
            instance ?: synchronized(this) {
                val newInstance =
                    Room
                        .databaseBuilder(
                            context.applicationContext,
                            ClipboardDatabase::class.java,
                            "scribe_clipboard_db",
                        ).addMigrations(MIGRATION_1_2)
                        .build()
                instance = newInstance
                newInstance
            }
    }
}
