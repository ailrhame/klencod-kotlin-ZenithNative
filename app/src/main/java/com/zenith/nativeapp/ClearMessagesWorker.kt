package com.zenith.nativeapp

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.zenith.nativeapp.data.ZenithDatabase

class ClearMessagesWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = runCatching {
        val dao = ZenithDatabase.get(applicationContext).dao()
        dao.clearMessages()
        dao.insertMessage(com.zenith.nativeapp.data.MessageEntity(sender = "bot", text = "🗑️ تم حذف المحادثة تلقائياً"))
        Result.success()
    }.getOrElse { Result.retry() }
}
