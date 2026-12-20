package com.groovycow.misionessecundarias.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File
import java.io.IOException
import java.security.SecureRandom

@Entity(tableName = "mission_catalog")
internal data class MissionCatalogRow(
    @PrimaryKey val accountId: String,
    val updatedAtMillis: Long,
    val payload: String,
)

@Dao
internal interface MissionCatalogDao {
    @Query("SELECT * FROM mission_catalog WHERE accountId = :accountId")
    fun observe(accountId: String): Flow<MissionCatalogRow?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun replace(row: MissionCatalogRow)
}

@Database(entities = [MissionCatalogRow::class], version = 1, exportSchema = false)
internal abstract class MissionCatalogDatabase : RoomDatabase() {
    abstract fun catalog(): MissionCatalogDao

    companion object {
        fun open(context: Context): MissionCatalogDatabase {
            val directory = context.noBackupFilesDir
            val databaseFile = File(directory, "offline-missions.db")
            val keyFile = EncryptedLocalFile(File(directory, "offline-missions-key"), "misiones.catalog.key.v1")
            val passphrase = keyFile.read() ?: createPassphrase(databaseFile, keyFile)
            System.loadLibrary("sqlcipher")
            return Room.databaseBuilder(context, MissionCatalogDatabase::class.java, databaseFile.absolutePath)
                .openHelperFactory(SupportOpenHelperFactory(passphrase))
                .build()
        }

        private fun createPassphrase(
            databaseFile: File,
            keyFile: EncryptedLocalFile,
        ): ByteArray {
            if (databaseFile.exists()) throw IOException("Missing key for cached missions")
            val passphrase = ByteArray(32).also(SecureRandom()::nextBytes)
            keyFile.write(passphrase)
            if (keyFile.read()?.contentEquals(passphrase) != true) throw IOException("Unable to verify catalog key")
            return passphrase
        }
    }
}
