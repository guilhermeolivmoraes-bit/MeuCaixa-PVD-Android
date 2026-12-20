package com.oliveira.meucaixa.model.repository

import com.oliveira.meucaixa.model.dao.UserDao
import com.oliveira.meucaixa.model.entity.User
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class UserRepository(private val userDao: UserDao) {

    fun observeLastUser(): Flow<User?> = userDao.getLastUser()

    suspend fun insert(user: User): Long =
        withContext(NonCancellable) { userDao.insert(user) }

    suspend fun findUser(fullName: String, birthDate: String): User? =
        userDao.findUser(fullName, birthDate)
}
