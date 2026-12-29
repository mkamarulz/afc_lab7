package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.model.JourneyLogEntity
import com.example.model.MockCardEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MockCardDao {
    @Query("SELECT * FROM mock_cards ORDER BY createdAtMs ASC, cardNumber ASC")
    fun observeAllCards(): Flow<List<MockCardEntity>>

    @Query("SELECT * FROM mock_cards WHERE cardNumber = :cardNumber LIMIT 1")
    suspend fun getCardByNumber(cardNumber: String): MockCardEntity?

    @Query("SELECT * FROM mock_cards WHERE UPPER(nfcUid) = UPPER(:nfcUid) LIMIT 1")
    suspend fun getCardByNfcUid(nfcUid: String): MockCardEntity?

    @Query("SELECT COUNT(*) FROM mock_cards")
    suspend fun countCards(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCard(card: MockCardEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCardsIgnore(cards: List<MockCardEntity>)

    @Update
    suspend fun updateCard(card: MockCardEntity)

    @Query("DELETE FROM mock_cards WHERE cardNumber = :cardNumber")
    suspend fun deleteCardByNumber(cardNumber: String)
}

@Dao
interface JourneyLogDao {
    @Query("SELECT * FROM journey_logs ORDER BY timestampMs DESC, id DESC")
    fun observeAllLogs(): Flow<List<JourneyLogEntity>>

    @Insert
    suspend fun insertLog(log: JourneyLogEntity)

    @Query("DELETE FROM journey_logs")
    suspend fun clearAllLogs()
}
