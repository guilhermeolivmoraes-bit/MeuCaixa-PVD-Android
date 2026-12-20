package com.oliveira.meucaixa.model.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.oliveira.meucaixa.model.entity.User
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {

    @Insert
    suspend fun insert(user: User): Long

    @Query("SELECT * FROM users WHERE full_name = :fullName AND birth_date = :birthDate LIMIT 1")
    suspend fun findUser(fullName: String?, birthDate: String?): User?

    @Query("SELECT * FROM users ORDER BY id DESC LIMIT 1")
    fun getLastUser(): Flow<User?>
}
