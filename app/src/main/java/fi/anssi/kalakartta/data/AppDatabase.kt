package fi.anssi.kalakartta.data

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import android.content.Context
import androidx.room.TypeConverters

@Database(
    entities = [FishCatch::class, FishSpecies::class, WeatherError::class, WeatherUpdateAttempt::class, PlaceOfInterest::class, PlaceOfInterestType::class, FishingSession::class, TrackPoint::class, Media::class, FishDiaryPage::class, ActiveFishingSession::class],
    version = 26,
    exportSchema = false
)
@TypeConverters(PressureConverter::class, SeaLevelConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun fishCatchDao(): FishCatchDao
    abstract fun fishSpeciesDao(): FishSpeciesDao
    abstract fun weatherErrorDao(): WeatherErrorDao
    abstract fun weatherUpdateAttemptDao(): WeatherUpdateAttemptDao
    abstract fun placeOfInterestDao(): PlaceOfInterestDao
    abstract fun placeOfInterestTypeDao(): PlaceOfInterestTypeDao
    abstract fun fishingSessionDao(): FishingSessionDao
    abstract fun activeFishingSessionDao(): ActiveFishingSessionDao
    abstract fun trackPointDao(): TrackPointDao
    abstract fun mediaDao(): MediaDao
    abstract fun fishDiaryPageDao(): FishDiaryPageDao
    
    fun initializeDefaults() {
        // Esitäyttö
        val speciesDao = fishSpeciesDao()
        val defaults = FishSpecies.getDefaultList()

        defaults.forEach { species ->
            val existing = speciesDao.getById(species.id)
            if (existing == null) {
                speciesDao.insert(species)
            } else {
                var updated = false
                var toUpdate = existing

                // Päivitetään oletusikonit jos ne puuttuvat
                if (existing.icon_default.isEmpty() && species.icon_default.isNotEmpty()) {
                    toUpdate = toUpdate.copy(icon_default = species.icon_default)
                    updated = true
                }

                // Päivitetään paino- ja pituusrajat jos ne ovat 0 (eli ei vielä asetettu)
                if (existing.small_weight == 0L && species.small_weight != 0L) {
                    toUpdate = toUpdate.copy(
                        small_weight = species.small_weight,
                        small_length = species.small_length,
                        large_weight = species.large_weight,
                        large_length = species.large_length,
                        giant_weight = species.giant_weight,
                        giant_length = species.giant_length
                    )
                    updated = true
                }

                // Päivitetään järjestys jos se on 0 (eli uusi kenttä tai ei asetettu)
                if (existing.sortOrder == 0 && species.sortOrder != 0) {
                    toUpdate = toUpdate.copy(sortOrder = species.sortOrder)
                    updated = true
                }

                if (updated) {
                    speciesDao.insert(toUpdate)
                }
            }
        }

        // Muut paikat (PlaceOfInterestType) esitäyttö
        val placeTypeDao = placeOfInterestTypeDao()
        val placeDefaults = PlaceOfInterestType.getDefaultList()

        placeDefaults.forEach { type ->
            val existing = placeTypeDao.getById(type.id)
            if (existing == null) {
                placeTypeDao.insert(type)
            } else {
                var updated = false
                var toUpdate = existing
                if (existing.icon.isEmpty() && type.icon.isNotEmpty()) {
                    toUpdate = toUpdate.copy(icon = type.icon)
                    updated = true
                }
                if (existing.sortOrder != type.sortOrder) {
                    toUpdate = toUpdate.copy(sortOrder = type.sortOrder)
                    updated = true
                }
                if (updated) {
                    placeTypeDao.insert(toUpdate)
                }
            }
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kalakartta-db"
                )
                .addMigrations(*ALL_MIGRATIONS)
                .build()
                INSTANCE = instance
                instance
            }
        }

        // Keep the same migration set available to the builder and upgrade tests.
        val ALL_MIGRATIONS: Array<Migration>
            get() = arrayOf(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26)

        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN pressureTrend REAL")
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN pressureSamples TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN moonPhase REAL")
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN moonAltitude REAL")
            }
        }

        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `WeatherUpdateAttempt` (`catchId` INTEGER NOT NULL, `attemptedAt` INTEGER NOT NULL, `succeeded` INTEGER NOT NULL, `errorMessage` TEXT, PRIMARY KEY(`catchId`))")
            }
        }

        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN pressureTurningTrend REAL")
            }
        }

        val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ActiveFishingSession` (" +
                        "`singletonId` INTEGER NOT NULL, " +
                        "`sessionId` INTEGER NOT NULL, " +
                        "`locationCheckIntervalSeconds` INTEGER NOT NULL, " +
                        "`minTrackPointIntervalSeconds` INTEGER NOT NULL, " +
                        "`maxTrackPointIntervalSeconds` INTEGER NOT NULL, " +
                        "`minTrackPointDistanceMeters` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`singletonId`))"
                )

                // Old releases could leave more than one open session after a
                // process restart. Preserve all route points, but close every
                // older orphan at its last recorded point. The newest open row
                // remains available for recovery by the service.
                db.execSQL(
                    "UPDATE FishingSession SET endedAt = COALESCE(" +
                        "(SELECT MAX(timestamp) FROM TrackPoint " +
                        "WHERE TrackPoint.fishingSessionId = FishingSession.id), startedAt) " +
                        "WHERE endedAt IS NULL AND id != (" +
                        "SELECT id FROM FishingSession WHERE endedAt IS NULL " +
                        "ORDER BY startedAt DESC, id DESC LIMIT 1)"
                )
            }
        }

        val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN seaLevel INTEGER")
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN seaLevelDataCompleteTime INTEGER")
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN seaLevelTrend REAL")
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN seaLevelTurningTrend REAL")
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN seaLevelSamples TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN seaLevelSource TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN seaLevelTime INTEGER")
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN seaLevelStation TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Historical pressure must remain pressure; seaLevel is added in 24 -> 25.
                // Poistetaan tripNotes-kenttä FishCatch-taulusta.
                // SQLite ei tue sarakkeen poistamista suoraan, joten luodaan uusi taulu ja kopioidaan tiedot.
                db.execSQL("CREATE TABLE `FishCatch_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `species` TEXT NOT NULL, `eventType` TEXT, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `caughtAt` INTEGER, `weight` INTEGER, `length` INTEGER, `method` TEXT NOT NULL, `strikeDepth` REAL, `waterDepth` REAL, `waterTemp` REAL, `airTemp` REAL, `cloudiness` INTEGER, `rain` INTEGER, `rainHourMm` REAL, `windSpeed` REAL, `windDirection` INTEGER, `pressure` REAL, `weatherSource` TEXT NOT NULL, `weatherTime` INTEGER, `weatherStation` TEXT NOT NULL, `additionalInfo` TEXT NOT NULL, `originalRef` TEXT NOT NULL, `fisherman` TEXT NOT NULL, `lure` TEXT, `lureColor` TEXT, `otherSpecies` TEXT, `weatherDataCompleteTime` INTEGER)")
                
                db.execSQL("INSERT INTO `FishCatch_new` (`id`, `species`, `eventType`, `latitude`, `longitude`, `caughtAt`, `weight`, `length`, `method`, `strikeDepth`, `waterDepth`, `waterTemp`, `airTemp`, `cloudiness`, `rain`, `rainHourMm`, `windSpeed`, `windDirection`, `pressure`, `weatherSource`, `weatherTime`, `weatherStation`, `additionalInfo`, `originalRef`, `fisherman`, `lure`, `lureColor`, `otherSpecies`, `weatherDataCompleteTime`) SELECT `id`, `species`, `eventType`, `latitude`, `longitude`, `caughtAt`, `weight`, `length`, `method`, `strikeDepth`, `waterDepth`, `waterTemp`, `airTemp`, `cloudiness`, `rain`, `rainHourMm`, `windSpeed`, `windDirection`, `pressure`, `weatherSource`, `weatherTime`, `weatherStation`, `additionalInfo`, `originalRef`, `fisherman`, `lure`, `lureColor`, `otherSpecies`, `weatherDataCompleteTime` FROM `FishCatch`")
                
                db.execSQL("DROP TABLE `FishCatch`")
                db.execSQL("ALTER TABLE `FishCatch_new` RENAME TO `FishCatch`")
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Varmistetaan, että Media-taulussa ei ole diaryPageId-saraketta (jos se jäi edellisestä kokeilusta)
                val cursor = db.query("PRAGMA table_info(Media)")
                var hasDiaryPageId = false
                while (cursor.moveToNext()) {
                    val nameIndex = cursor.getColumnIndex("name")
                    if (nameIndex != -1 && cursor.getString(nameIndex) == "diaryPageId") {
                        hasDiaryPageId = true
                        break
                    }
                }
                cursor.close()

                if (hasDiaryPageId) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `Media_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `latitude` REAL, `longitude` REAL, `pointTime` INTEGER, `mimeType` TEXT NOT NULL, `originalFileName` TEXT NOT NULL, `fileName` TEXT NOT NULL, `externalId` TEXT)")
                    db.execSQL("INSERT INTO Media_new (id, latitude, longitude, pointTime, mimeType, originalFileName, fileName, externalId) SELECT id, latitude, longitude, pointTime, mimeType, originalFileName, fileName, externalId FROM Media")
                    db.execSQL("DROP TABLE Media")
                    db.execSQL("ALTER TABLE Media_new RENAME TO Media")
                }
                
                // Varmistetaan myös FishDiaryPage-taulun olemassaolo, jos se jäi luomatta
                db.execSQL("CREATE TABLE IF NOT EXISTS `FishDiaryPage` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `startDate` INTEGER NOT NULL, `endDate` INTEGER, `location` TEXT NOT NULL, `fishingMethod` TEXT NOT NULL, `catch` TEXT NOT NULL, `story` TEXT NOT NULL)")
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Luodaan FishDiaryPage-taulu
                db.execSQL("CREATE TABLE IF NOT EXISTS `FishDiaryPage` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `startDate` INTEGER NOT NULL, `endDate` INTEGER, `location` TEXT NOT NULL, `fishingMethod` TEXT NOT NULL, `catch` TEXT NOT NULL, `story` TEXT NOT NULL)")
                
                // Muokataan Media-taulua: muutetaan latitude ja longitude valinnaisiksi
                // SQLite ei tue sarakkeen muuttamista NULLABLEksi suoraan, joten käytetään väliaikaista taulua
                db.execSQL("CREATE TABLE IF NOT EXISTS `Media_new` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `latitude` REAL, `longitude` REAL, `pointTime` INTEGER, `mimeType` TEXT NOT NULL, `originalFileName` TEXT NOT NULL, `fileName` TEXT NOT NULL, `externalId` TEXT)")
                
                db.execSQL("INSERT INTO Media_new (id, latitude, longitude, pointTime, mimeType, originalFileName, fileName, externalId) SELECT id, latitude, longitude, pointTime, mimeType, originalFileName, fileName, externalId FROM Media")
                
                db.execSQL("DROP TABLE Media")
                db.execSQL("ALTER TABLE Media_new RENAME TO Media")
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FishingSession ADD COLUMN fisherman TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `Media` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `pointTime` INTEGER, `mimeType` TEXT NOT NULL, `originalFileName` TEXT NOT NULL, `fileName` TEXT NOT NULL, `externalId` TEXT)")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN lure TEXT")
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN lureColor TEXT")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FishingSession ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `FishingSession` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `startedAt` INTEGER NOT NULL, `endedAt` INTEGER)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `TrackPoint` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fishingSessionId` INTEGER NOT NULL, `timestamp` INTEGER NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `speed` REAL NOT NULL, `accuracy` REAL NOT NULL, FOREIGN KEY(`fishingSessionId`) REFERENCES `FishingSession`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_TrackPoint_fishingSessionId` ON `TrackPoint` (`fishingSessionId`)")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FishSpecies ADD COLUMN favourite_fish INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE FishSpecies ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN otherSpecies TEXT")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN tripNotes TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `WeatherError` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `timestamp` INTEGER NOT NULL, `message` TEXT NOT NULL, `catchId` INTEGER)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN weatherDataCompleteTime INTEGER")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `PlaceOfInterestType` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `icon` TEXT NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `PlaceOfInterest` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `typeId` TEXT NOT NULL, `latitude` REAL NOT NULL, `longitude` REAL NOT NULL, `name` TEXT NOT NULL, `additionalInfo` TEXT NOT NULL, `originalRef` TEXT NOT NULL)")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE PlaceOfInterestType ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN eventType TEXT")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Lisätään mahdollisesti puuttuvat sarakkeet, jotka on voitu lisätä koodiin ilman migraatiota
                // aiemmissa kehitysversioissa.
                val missingColumns = listOf(
                    "strikeDepth REAL",
                    "waterDepth REAL",
                    "waterTemp REAL",
                    "airTemp REAL",
                    "cloudiness INTEGER",
                    "rain INTEGER",
                    "rainHourMm REAL",
                    "windSpeed REAL",
                    "windDirection INTEGER",
                    "pressure REAL",
                    "weatherSource TEXT NOT NULL DEFAULT ''",
                    "weatherTime INTEGER",
                    "weatherStation TEXT NOT NULL DEFAULT ''",
                    "additionalInfo TEXT NOT NULL DEFAULT ''",
                    "originalRef TEXT NOT NULL DEFAULT ''"
                )

                for (columnDef in missingColumns) {
                    val columnName = columnDef.split(" ")[0]
                    val cursor = db.query("PRAGMA table_info(FishCatch)")
                    var exists = false
                    while (cursor.moveToNext()) {
                        val nameIndex = cursor.getColumnIndex("name")
                        if (nameIndex != -1 && cursor.getString(nameIndex) == columnName) {
                            exists = true
                            break
                        }
                    }
                    cursor.close()
                    
                    if (!exists) {
                        db.execSQL("ALTER TABLE FishCatch ADD COLUMN $columnDef")
                    }
                }

                // caughtAt muutetaan pakollisesta valinnaiseksi
                db.execSQL("CREATE TABLE FishCatch_new (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "species TEXT NOT NULL, " +
                        "eventType TEXT, " +
                        "latitude REAL NOT NULL, " +
                        "longitude REAL NOT NULL, " +
                        "caughtAt INTEGER, " +
                        "weight INTEGER, " +
                        "length INTEGER, " +
                        "method TEXT NOT NULL, " +
                        "strikeDepth REAL, " +
                        "waterDepth REAL, " +
                        "waterTemp REAL, " +
                        "airTemp REAL, " +
                        "cloudiness INTEGER, " +
                        "rain INTEGER, " +
                        "rainHourMm REAL, " +
                        "windSpeed REAL, " +
                        "windDirection INTEGER, " +
                        "pressure REAL, " +
                        "weatherSource TEXT NOT NULL, " +
                        "weatherTime INTEGER, " +
                        "weatherStation TEXT NOT NULL, " +
                        "additionalInfo TEXT NOT NULL, " +
                        "originalRef TEXT NOT NULL, " +
                        "tripNotes TEXT NOT NULL, " +
                        "weatherDataCompleteTime INTEGER)")
                
                val columns = "id, species, eventType, latitude, longitude, caughtAt, weight, length, method, strikeDepth, waterDepth, waterTemp, airTemp, cloudiness, rain, rainHourMm, windSpeed, windDirection, pressure, weatherSource, weatherTime, weatherStation, additionalInfo, originalRef, tripNotes, weatherDataCompleteTime"
                db.execSQL("INSERT INTO FishCatch_new ($columns) SELECT $columns FROM FishCatch")
                db.execSQL("DROP TABLE FishCatch")
                db.execSQL("ALTER TABLE FishCatch_new RENAME TO FishCatch")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE FishCatch ADD COLUMN fisherman TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
