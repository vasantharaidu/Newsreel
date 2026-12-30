package com.example.data

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.Keep
import com.example.BuildConfig
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "CrashReporter"
private const val CRASH_DIR = "crash_logs"
private const val PENDING_FILE = "pending_crashes.json"
private const val HISTORY_FILE = "local_crash_history.json"
private const val MAX_STACK_TRACE_LEN = 10_000
private const val MAX_PENDING_LOCAL = 12

@Keep
@IgnoreExtraProperties
data class CrashLogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val exceptionType: String = "",
    val message: String = "",
    val stackTrace: String = "",
    val threadName: String = "",
    @get:PropertyName("isFatal") @field:PropertyName("isFatal") val isFatal: Boolean = true,
    val appVersionName: String = "",
    val appVersionCode: Long = 0L,
    val deviceManufacturer: String = "",
    val deviceModel: String = "",
    val androidRelease: String = "",
    val sdkInt: Long = 0L,
    val supportedAbis: String = "",
    val lastScreen: String = "",
    val lastAction: String = "",
    val occurredAtMs: Long = 0L,
    val diagnosisCategory: String = "",
    val diagnosisSummary: String = "",
    val rectificationAction: String = "",
    val rectificationStatus: String = "PENDING",
    val autoTriggerSource: String = "",
    val rectifiedAtMs: Long = 0L,
    val autoRectified: Boolean = false,
    val uploadedToCloud: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formattedTimestamp(): String {
        if (occurredAtMs <= 0L) return "Unknown time"
        return runCatching {
            SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale.US).format(Date(occurredAtMs))
        }.getOrDefault("Unknown time")
    }

    fun toShareableReport(): String = buildString {
        appendLine("=== NewsReel Studio Crash Report ===")
        appendLine("Time: ${formattedTimestamp()}")
        appendLine("Type: ${if (isFatal) "FATAL CRASH" else "NON-FATAL ERROR"}")
        appendLine("Status: $rectificationStatus (${autoTriggerSource.ifBlank { "LOCAL" }})")
        if (diagnosisCategory.isNotBlank()) appendLine("Category: $diagnosisCategory")
        if (diagnosisSummary.isNotBlank()) appendLine("Diagnosis: $diagnosisSummary")
        if (rectificationAction.isNotBlank()) appendLine("Auto-Fix: $rectificationAction")
        appendLine("App: v$appVersionName (code $appVersionCode)")
        appendLine("Device: $deviceManufacturer $deviceModel (Android $androidRelease, API $sdkInt)")
        if (supportedAbis.isNotBlank()) appendLine("ABIs: $supportedAbis")
        appendLine("Thread: $threadName")
        appendLine("Last Screen: ${lastScreen.ifBlank { "Unknown" }}")
        if (lastAction.isNotBlank()) appendLine("Last Action: $lastAction")
        appendLine("Exception: $exceptionType")
        appendLine("Message: $message")
        appendLine("--- Stack Trace ---")
        appendLine(stackTrace)
    }
}

/**
 * Captures uncaught crashes and non-fatal errors with full device/version/stack details,
 * writes them synchronously to internal storage before termination, runs automatic
 * self-healing diagnosis/rectification, and uploads ONLY crash diagnostics to Firestore
 * under users/{userId}/crash_logs/{crashId}.
 */
object CrashReporter {

    @Volatile
    private var installed = false

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var lastScreenName: String = "Launch"

    @Volatile
    private var lastActionLabel: String = "App Started"

    fun install(context: Context) {
        appContext = context.applicationContext
        if (installed) return
        installed = true
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                persistCrashSync(
                    context = appContext ?: context.applicationContext,
                    threadName = thread.name,
                    throwable = throwable,
                    isFatal = true
                )
            } catch (err: Exception) {
                Log.e(TAG, "Failed writing crash log", err)
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun setLastScreen(screenName: String) {
        lastScreenName = screenName.take(80)
    }

    fun setLastAction(action: String) {
        lastActionLabel = action.take(120)
    }

    fun recordNonFatal(throwable: Throwable, action: String = lastActionLabel) {
        val ctx = appContext ?: return
        runCatching {
            lastActionLabel = action.take(120)
            persistCrashSync(
                context = ctx,
                threadName = Thread.currentThread().name,
                throwable = throwable,
                isFatal = false
            )
        }
    }

    fun loadLocalHistory(context: Context? = appContext): List<CrashLogEntry> {
        val ctx = context ?: return emptyList()
        return readEntryList(File(crashDir(ctx), HISTORY_FILE))
            .sortedByDescending { it.occurredAtMs }
    }

    fun loadPendingCount(context: Context): Int =
        readEntryList(File(crashDir(context), PENDING_FILE)).size

    fun clearLocalHistory(context: Context) {
        runCatching { File(crashDir(context), HISTORY_FILE).delete() }
        runCatching { File(crashDir(context), PENDING_FILE).delete() }
    }

    /**
     * Runs an automatic diagnosis + rectification pass over any unrectified local crash
     * records (e.g., fatal crashes captured right before termination).
     */
    fun runAutoRectificationPass(
        context: Context,
        triggerSource: String = CrashAutoRectifier.TRIGGER_STARTUP
    ): Int {
        val dir = crashDir(context)
        val pendingFile = File(dir, PENDING_FILE)
        val historyFile = File(dir, HISTORY_FILE)
        val pending = readEntryList(pendingFile)
        val history = readEntryList(historyFile)

        var fixedCount = 0
        val updatedById = mutableMapOf<String, CrashLogEntry>()

        val updatedPending = pending.map { entry ->
            if (!entry.autoRectified) {
                fixedCount++
                CrashAutoRectifier.diagnoseAndRectify(context, entry, triggerSource).also {
                    updatedById[it.id] = it
                }
            } else {
                entry
            }
        }
        if (pending.isNotEmpty()) {
            writeEntryList(pendingFile, updatedPending)
        }

        val updatedHistory = history.map { entry ->
            val fromPending = updatedById[entry.id]
            when {
                fromPending != null -> fromPending.copy(uploadedToCloud = entry.uploadedToCloud)
                !entry.autoRectified -> {
                    fixedCount++
                    CrashAutoRectifier.diagnoseAndRectify(context, entry, triggerSource)
                        .copy(uploadedToCloud = entry.uploadedToCloud)
                }
                else -> entry
            }
        }
        if (history.isNotEmpty()) {
            writeEntryList(historyFile, updatedHistory)
        }
        return fixedCount
    }

    fun observeCloudCrashLogs(db: FirebaseFirestore, userId: String): Flow<List<CrashLogEntry>> {
        return db.collection("users").document(userId).collection("crash_logs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(20)
            .snapshotsCompat()
            .catch { emit(emptyList()) }
    }

    private fun Query.snapshotsCompat(): Flow<List<CrashLogEntry>> = callbackFlow {
        val reg = addSnapshotListener { snap, err ->
            if (err != null) {
                close(err)
                return@addSnapshotListener
            }
            val list = snap?.toObjects(CrashLogEntry::class.java).orEmpty()
                .map { it.copy(uploadedToCloud = true) }
            trySend(list)
        }
        awaitClose { reg.remove() }
    }

    suspend fun uploadPendingCrashes(
        context: Context,
        db: FirebaseFirestore,
        userId: String,
        triggerSource: String = CrashAutoRectifier.TRIGGER_STARTUP
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (userId.isBlank()) return@withContext Result.success(0)
        runAutoRectificationPass(context, triggerSource)

        val pendingFile = File(crashDir(context), PENDING_FILE)
        val pending = readEntryList(pendingFile)
        if (pending.isEmpty()) return@withContext Result.success(0)

        var uploadedCount = 0
        val remaining = mutableListOf<CrashLogEntry>()
        val rectifiedMap = mutableMapOf<String, CrashLogEntry>()

        for (rawEntry in pending) {
            val entry = if (rawEntry.autoRectified) {
                rawEntry
            } else {
                CrashAutoRectifier.diagnoseAndRectify(context, rawEntry, triggerSource)
            }
            rectifiedMap[entry.id] = entry

            try {
                val docId = entry.id.ifBlank { UUID.randomUUID().toString() }
                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                    .take(120)
                val payload = mapOf(
                    "userId" to userId,
                    "exceptionType" to entry.exceptionType.take(180).ifBlank { "Exception" },
                    "message" to entry.message.take(1000),
                    "stackTrace" to entry.stackTrace.take(MAX_STACK_TRACE_LEN),
                    "threadName" to entry.threadName.take(100).ifBlank { "unknown" },
                    "isFatal" to entry.isFatal,
                    "appVersionName" to entry.appVersionName.take(40).ifBlank { BuildConfig.VERSION_NAME },
                    "appVersionCode" to entry.appVersionCode.coerceAtLeast(0L),
                    "deviceManufacturer" to entry.deviceManufacturer.take(80),
                    "deviceModel" to entry.deviceModel.take(100),
                    "androidRelease" to entry.androidRelease.take(40),
                    "sdkInt" to entry.sdkInt.coerceIn(1L, 100L),
                    "supportedAbis" to entry.supportedAbis.take(160),
                    "lastScreen" to entry.lastScreen.take(80),
                    "lastAction" to entry.lastAction.take(120),
                    "occurredAtMs" to entry.occurredAtMs.coerceAtLeast(0L),
                    "diagnosisCategory" to entry.diagnosisCategory.take(60).ifBlank { "GENERAL" },
                    "diagnosisSummary" to entry.diagnosisSummary.take(400),
                    "rectificationAction" to entry.rectificationAction.take(400),
                    "rectificationStatus" to entry.rectificationStatus.take(40).ifBlank { "AUTO_RECTIFIED" },
                    "autoTriggerSource" to entry.autoTriggerSource.take(60).ifBlank { triggerSource },
                    "rectifiedAtMs" to entry.rectifiedAtMs.coerceAtLeast(0L),
                    "autoRectified" to entry.autoRectified,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("users").document(userId)
                    .collection("crash_logs").document(docId)
                    .set(payload)
                    .await()
                uploadedCount++
            } catch (e: Exception) {
                Log.w(TAG, "Failed uploading crash log ${entry.id}: ${e.message}")
                remaining.add(entry)
            }
        }

        writeEntryList(pendingFile, remaining)
        if (uploadedCount > 0) {
            val historyFile = File(crashDir(context), HISTORY_FILE)
            val uploadedIds = pending.map { it.id }.toSet() - remaining.map { it.id }.toSet()
            val updatedHistory = readEntryList(historyFile).map { h ->
                val resolved = rectifiedMap[h.id] ?: h
                if (h.id in uploadedIds) resolved.copy(uploadedToCloud = true) else resolved
            }
            writeEntryList(historyFile, updatedHistory)
        }
        Result.success(uploadedCount)
    }

    /**
     * Reconciles an existing Firestore crash log that has not yet been auto-rectified,
     * executing self-healing locally and updating only the diagnosis/rectification fields.
     */
    suspend fun reconcileCloudCrashLog(
        context: Context,
        db: FirebaseFirestore,
        userId: String,
        entry: CrashLogEntry,
        triggerSource: String = CrashAutoRectifier.TRIGGER_CLOUD_RECONCILE
    ): Result<CrashLogEntry> = withContext(Dispatchers.IO) {
        if (userId.isBlank() || entry.id.isBlank()) {
            return@withContext Result.success(entry)
        }
        val rectified = if (entry.autoRectified) {
            entry
        } else {
            CrashAutoRectifier.diagnoseAndRectify(context, entry, triggerSource)
        }
        return@withContext runCatching {
            val docId = rectified.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(120)
            val updates = mapOf(
                "diagnosisCategory" to rectified.diagnosisCategory.take(60).ifBlank { "GENERAL" },
                "diagnosisSummary" to rectified.diagnosisSummary.take(400),
                "rectificationAction" to rectified.rectificationAction.take(400),
                "rectificationStatus" to rectified.rectificationStatus.take(40).ifBlank { "AUTO_RECTIFIED" },
                "autoTriggerSource" to rectified.autoTriggerSource.take(60).ifBlank { triggerSource },
                "rectifiedAtMs" to rectified.rectifiedAtMs.coerceAtLeast(0L),
                "autoRectified" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(userId)
                .collection("crash_logs").document(docId)
                .update(updates)
                .await()
            rectified.copy(uploadedToCloud = true)
        }
    }

    suspend fun clearCloudCrashLogs(db: FirebaseFirestore, userId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val col = db.collection("users").document(userId).collection("crash_logs")
            val snap = col.get().await()
            for (doc in snap.documents) {
                doc.reference.delete().await()
            }
        }
    }

    private fun persistCrashSync(
        context: Context,
        threadName: String,
        throwable: Throwable,
        isFatal: Boolean
    ) {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val stack = sw.toString().take(MAX_STACK_TRACE_LEN)
        val id = "crash_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"

        val baseEntry = CrashLogEntry(
            id = id,
            exceptionType = throwable::class.java.name,
            message = throwable.message.orEmpty().ifBlank { throwable.toString() }.take(1000),
            stackTrace = stack,
            threadName = threadName.take(100),
            isFatal = isFatal,
            appVersionName = runCatching { BuildConfig.VERSION_NAME }.getOrDefault("1.0"),
            appVersionCode = runCatching { BuildConfig.VERSION_CODE.toLong() }.getOrDefault(1L),
            deviceManufacturer = Build.MANUFACTURER.orEmpty(),
            deviceModel = Build.MODEL.orEmpty(),
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT.toLong(),
            supportedAbis = runCatching { Build.SUPPORTED_ABIS.joinToString(",") }.getOrDefault(""),
            lastScreen = lastScreenName,
            lastAction = lastActionLabel,
            occurredAtMs = System.currentTimeMillis(),
            uploadedToCloud = false
        )

        val entry = if (!isFatal) {
            CrashAutoRectifier.diagnoseAndRectify(
                context = context,
                entry = baseEntry,
                triggerSource = CrashAutoRectifier.TRIGGER_NON_FATAL
            )
        } else {
            baseEntry
        }

        val dir = crashDir(context)
        val pendingFile = File(dir, PENDING_FILE)
        val pending = (listOf(entry) + readEntryList(pendingFile)).take(MAX_PENDING_LOCAL)
        writeEntryList(pendingFile, pending)

        val historyFile = File(dir, HISTORY_FILE)
        val history = (listOf(entry) + readEntryList(historyFile)).take(MAX_PENDING_LOCAL)
        writeEntryList(historyFile, history)
    }

    private fun crashDir(context: Context): File =
        File(context.filesDir, CRASH_DIR).apply { mkdirs() }

    private fun readEntryList(file: File): List<CrashLogEntry> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        CrashLogEntry(
                            id = o.optString("id"),
                            exceptionType = o.optString("exceptionType"),
                            message = o.optString("message"),
                            stackTrace = o.optString("stackTrace"),
                            threadName = o.optString("threadName"),
                            isFatal = o.optBoolean("isFatal", true),
                            appVersionName = o.optString("appVersionName"),
                            appVersionCode = o.optLong("appVersionCode", 0L),
                            deviceManufacturer = o.optString("deviceManufacturer"),
                            deviceModel = o.optString("deviceModel"),
                            androidRelease = o.optString("androidRelease"),
                            sdkInt = o.optLong("sdkInt", 0L),
                            supportedAbis = o.optString("supportedAbis"),
                            lastScreen = o.optString("lastScreen"),
                            lastAction = o.optString("lastAction"),
                            occurredAtMs = o.optLong("occurredAtMs", 0L),
                            diagnosisCategory = o.optString("diagnosisCategory"),
                            diagnosisSummary = o.optString("diagnosisSummary"),
                            rectificationAction = o.optString("rectificationAction"),
                            rectificationStatus = o.optString("rectificationStatus", "PENDING").ifBlank { "PENDING" },
                            autoTriggerSource = o.optString("autoTriggerSource"),
                            rectifiedAtMs = o.optLong("rectifiedAtMs", 0L),
                            autoRectified = o.optBoolean("autoRectified", false),
                            uploadedToCloud = o.optBoolean("uploadedToCloud", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeEntryList(file: File, entries: List<CrashLogEntry>) {
        runCatching {
            val arr = JSONArray()
            entries.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("exceptionType", e.exceptionType)
                        put("message", e.message)
                        put("stackTrace", e.stackTrace)
                        put("threadName", e.threadName)
                        put("isFatal", e.isFatal)
                        put("appVersionName", e.appVersionName)
                        put("appVersionCode", e.appVersionCode)
                        put("deviceManufacturer", e.deviceManufacturer)
                        put("deviceModel", e.deviceModel)
                        put("androidRelease", e.androidRelease)
                        put("sdkInt", e.sdkInt)
                        put("supportedAbis", e.supportedAbis)
                        put("lastScreen", e.lastScreen)
                        put("lastAction", e.lastAction)
                        put("occurredAtMs", e.occurredAtMs)
                        put("diagnosisCategory", e.diagnosisCategory)
                        put("diagnosisSummary", e.diagnosisSummary)
                        put("rectificationAction", e.rectificationAction)
                        put("rectificationStatus", e.rectificationStatus)
                        put("autoTriggerSource", e.autoTriggerSource)
                        put("rectifiedAtMs", e.rectifiedAtMs)
                        put("autoRectified", e.autoRectified)
                        put("uploadedToCloud", e.uploadedToCloud)
                    }
                )
            }
            file.writeText(arr.toString())
        }
    }
}
