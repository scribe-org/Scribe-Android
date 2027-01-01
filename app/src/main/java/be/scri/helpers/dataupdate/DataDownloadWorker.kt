// SPDX-License-Identifier: GPL-3.0-or-later

package be.scri.helpers.dataupdate

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf

/**
 * WorkManager worker that downloads one language or verb data pack in the background
 * using a dataSync foreground notification when allowed by the OS.
 */
class DataDownloadWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val target = DataDownloadTarget.fromName(inputData.getString(KEY_TARGET)) ?: return Result.failure()
        val languageKey = inputData.getString(KEY_LANGUAGE_KEY)?.takeIf { it.isNotBlank() } ?: return Result.failure()
        val langCode = inputData.getString(KEY_LANG_CODE)?.takeIf { it.isNotBlank() } ?: return Result.failure()
        val forceDownload = inputData.getBoolean(KEY_FORCE_DOWNLOAD, false)
        val fallbackStateName = inputData.getString(KEY_FALLBACK_STATE).orEmpty()

        promoteToForeground(target, langCode)

        val app = applicationContext as? Application ?: return Result.failure()
        val outcome = DataDownloadExecutor(app, target).execute(languageKey, langCode, forceDownload)
        DataDownloadNotifier.showResult(applicationContext, target, langCode, outcome.message)

        val output =
            workDataOf(
                KEY_LANGUAGE_KEY to languageKey,
                KEY_LANG_CODE to langCode,
                KEY_MESSAGE to outcome.message,
                KEY_FALLBACK_STATE to fallbackStateName,
            )
        return if (outcome.succeeded) Result.success(output) else Result.failure(output)
    }

    private suspend fun promoteToForeground(
        target: DataDownloadTarget,
        langCode: String,
    ) {
        try {
            setForeground(DataDownloadNotifier.createForegroundInfo(applicationContext, target, langCode))
        } catch (e: IllegalStateException) {
            // Includes ForegroundServiceStartNotAllowedException on API 31+ when launched from background.
            Log.w(TAG, "Unable to promote download for $langCode to foreground", e)
        }
    }

    companion object {
        const val KEY_TARGET = "target"
        const val KEY_LANGUAGE_KEY = "language_key"
        const val KEY_LANG_CODE = "lang_code"
        const val KEY_FORCE_DOWNLOAD = "force_download"
        const val KEY_FALLBACK_STATE = "fallback_state"
        const val KEY_MESSAGE = "message"

        private const val TAG = "DataDownloadWorker"
    }
}
