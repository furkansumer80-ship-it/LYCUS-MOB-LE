package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CommandHistoryEntity::class,
        NoteEntity::class,
        ShoppingItemEntity::class,
        ReminderEntity::class,
        RoutineEntity::class,
        CustomShortcutEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LycusDatabase : RoomDatabase() {
    abstract fun commandHistoryDao(): CommandHistoryDao
    abstract fun noteDao(): NoteDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun reminderDao(): ReminderDao
    abstract fun routineDao(): RoutineDao
    abstract fun shortcutDao(): ShortcutDao

    companion object {
        @Volatile
        private var INSTANCE: LycusDatabase? = null

        fun getInstance(context: Context): LycusDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LycusDatabase::class.java,
                    "lycus_local.db"
                ).build().also { INSTANCE = it }
            }
        }

        suspend fun seedBuiltInRoutinesIfEmpty(db: LycusDatabase) {
            if (db.routineDao().count() == 0) {
                db.routineDao().insertAll(
                    listOf(
                        RoutineEntity(
                            routineKey = "morning",
                            name = "Sabah Rutini",
                            triggerPhrase = "Günaydın",
                            description = "Saat, pil durumu, takvim özeti ve canlı hava durumunu okur.",
                            commandsCsv = "saat kaç|pil durumu|hava durumu",
                            isBuiltIn = true,
                            isEnabled = true
                        ),
                        RoutineEntity(
                            routineKey = "study",
                            name = "Ders Çalışma Modu",
                            triggerPhrase = "Ders çalışma modunu başlat",
                            description = "25 dakikalık Pomodoro sayacını başlatır ve mümkünse Rahatsız Etmeyin modunu açar.",
                            commandsCsv = "25 dakikalık pomodoro zamanlayıcısı başlat|rahatsız etmeyin aç",
                            isBuiltIn = true,
                            isEnabled = true
                        ),
                        RoutineEntity(
                            routineKey = "night",
                            name = "Gece Rutini",
                            triggerPhrase = "İyi geceler",
                            description = "Müziği duraklatır, feneri kapatır ve sesi kısar.",
                            commandsCsv = "müziği durdur|feneri kapat|sesi yüzde 20 yap",
                            isBuiltIn = true,
                            isEnabled = true
                        )
                    )
                )
            }
        }
    }
}
