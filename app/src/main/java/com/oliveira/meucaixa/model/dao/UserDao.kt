package com.oliveira.meucaixa.model.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.oliveira.meucaixa.model.entity.User

@Dao
interface UserDao {

    @Insert
    fun insert(user: User): Long

    @Query("SELECT * FROM users WHERE full_name = :fullName AND birth_date = :birthDate LIMIT 1")
    fun findUser(fullName: String?, birthDate: String?): User?

    @Query("SELECT * FROM users ORDER BY id DESC LIMIT 1")
    fun getLastUser(): LiveData<User?>
}
