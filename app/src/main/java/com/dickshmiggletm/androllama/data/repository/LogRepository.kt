package com.dickshmiggletm.androllama.data.repository

import com.dickshmiggletm.androllama.data.db.dao.LogDao
import com.dickshmiggletm.androllama.data.db.entities.AppLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LogRepository @Inject constructor(
    private val logDao: LogDao
) {
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun getRecentLogs(limit: Int = 500): Flow<List<AppLogEntity>> =
        logDao.getRecentLogs(limit)

    fun getLogsByLevel(level: String): Flow<List<AppLogEntity>> =
        logDao.getLogsByLevel(level)

    fun log(level: String, tag: String, message: String, throwable: Throwable? = null) {
        scope.launch {
            logDao.insertLog(
                AppLogEntity(
                    level = level,
                    tag = tag,
                    message = message,
                    throwable = throwable?.stackTraceToString()
                )
            )
        }
    }

    fun d(tag: String, message: String) = log("DEBUG", tag, message)
    fun i(tag: String, message: String) = log("INFO", tag, message)
    fun w(tag: String, message: String) = log("WARN", tag, message)
    fun e(tag: String, message: String, throwable: Throwable? = null) =
        log("ERROR", tag, message, throwable)

    suspend fun clearLogs() = logDao.clearAllLogs()

    suspend fun pruneOldLogs(keepDays: Int = 7) {
        val cutoff = System.currentTimeMillis() - (keepDays * 24 * 60 * 60 * 1000L)
        logDao.pruneOldLogs(cutoff)
    }
}
