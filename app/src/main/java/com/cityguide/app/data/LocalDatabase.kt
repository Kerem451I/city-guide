package com.cityguide.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import kotlinx.coroutines.flow.Flow

/** The SQL for the favourites table on the phone. Room writes the code behind it. */
@Dao
interface FavoriteDao {
    /** A Flow sends a new list by itself every time the table changes. */
    @Query("SELECT * FROM favorites ORDER BY name")
    fun all(): Flow<List<Place>>

    @Query("SELECT * FROM favorites WHERE id = :id")
    suspend fun find(id: Int): Place?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(places: List<Place>)

    @Query("DELETE FROM favorites WHERE id = :id")
    suspend fun delete(id: Int)

    @Query("DELETE FROM favorites")
    suspend fun deleteAll()

    /** Transaction: both steps happen together, so the list is never seen half empty. */
    @Transaction
    suspend fun replaceAll(places: List<Place>) {
        deleteAll()
        insert(places)
    }
}

/** A table column can't hold a list, so the photo names are joined into one text. */
class Converters {
    @TypeConverter fun listToText(list: List<String>): String = list.joinToString(",")
    @TypeConverter fun textToList(text: String): List<String> = text.split(",").filter { it.isNotEmpty() }
}

@Database(entities = [Place::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class LocalDatabase : RoomDatabase() {
    abstract fun favorites(): FavoriteDao
}
