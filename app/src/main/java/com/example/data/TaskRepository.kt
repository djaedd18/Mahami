package com.example.data

import android.content.Context
import com.example.R
import com.example.model.NotificationSettings
import com.example.model.TaskItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TaskRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "يجب تسجيل الدخول بحساب Google قبل الوصول للبيانات." }
        return uid
    }

    private fun tasksCollection(uid: String) =
        db.collection("users").document(uid).collection("tasks")

    private fun settingsDocument(uid: String) =
        db.collection("users").document(uid).collection("settings").document(PREFERENCES_DOC_ID)

    fun observeTasks(userId: String): Flow<List<TaskItem>> = flow {
        require(userId.isNotBlank()) { "معرّف المستخدم غير صالح." }
        val path = "users/$userId/tasks"
        emitAll(
            tasksCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TaskItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSettings(userId: String): Flow<NotificationSettings> = flow {
        require(userId.isNotBlank()) { "معرّف المستخدم غير صالح." }
        val path = "users/$userId/settings/$PREFERENCES_DOC_ID"
        emitAll(
            settingsDocument(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            NotificationSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: NotificationSettings(userId = userId)
                    } else {
                        NotificationSettings(userId = userId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createTask(task: TaskItem): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks"
        return try {
            val uid = requireUserId()
            val trimmedTitle = task.title.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 120) {
                "عنوان المهمة يجب أن يكون بين 1 و 120 حرفاً."
            }
            val trimmedNotes = task.notes.trim().take(600)
            val docRef = tasksCollection(uid).document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to trimmedTitle,
                "notes" to trimmedNotes,
                "category" to task.category,
                "priority" to task.priority,
                "dueDateMillis" to task.dueDateMillis.coerceIn(0L, MAX_EPOCH_MILLIS),
                "reminderEnabled" to task.reminderEnabled,
                "reminderMinutesBefore" to task.reminderMinutesBefore.coerceIn(0L, 10080L),
                "repeatRule" to task.repeatRule,
                "completed" to false,
                "completedAtMillis" to 0L,
                "snoozeCount" to 0L,
                "smartNudge" to task.smartNudge,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTask(task: TaskItem): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.id.isNotBlank()) { "معرّف المهمة مطلوب للتحديث." }
            val trimmedTitle = task.title.trim()
            require(trimmedTitle.isNotEmpty() && trimmedTitle.length <= 120) {
                "عنوان المهمة يجب أن يكون بين 1 و 120 حرفاً."
            }
            val trimmedNotes = task.notes.trim().take(600)
            val docRef = tasksCollection(uid).document(task.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to trimmedTitle,
                    "notes" to trimmedNotes,
                    "category" to task.category,
                    "priority" to task.priority,
                    "dueDateMillis" to task.dueDateMillis.coerceIn(0L, MAX_EPOCH_MILLIS),
                    "reminderEnabled" to task.reminderEnabled,
                    "reminderMinutesBefore" to task.reminderMinutesBefore.coerceIn(0L, 10080L),
                    "repeatRule" to task.repeatRule,
                    "completed" to task.completed,
                    "completedAtMillis" to task.completedAtMillis.coerceIn(0L, MAX_EPOCH_MILLIS),
                    "snoozeCount" to task.snoozeCount.coerceIn(0L, 500L),
                    "smartNudge" to task.smartNudge,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setTaskCompleted(taskId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "معرّف المهمة مطلوب." }
            val docRef = tasksCollection(uid).document(taskId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
                    "completedAtMillis" to if (completed) System.currentTimeMillis() else 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun snoozeTask(
        taskId: String,
        newDueMillis: Long,
        currentSnoozeCount: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "معرّف المهمة مطلوب." }
            val docRef = tasksCollection(uid).document(taskId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "dueDateMillis" to newDueMillis.coerceIn(0L, MAX_EPOCH_MILLIS),
                    "reminderEnabled" to true,
                    "snoozeCount" to (currentSnoozeCount + 1L).coerceAtMost(500L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "معرّف المهمة مطلوب." }
            val docRef = tasksCollection(uid).document(taskId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSettings(settings: NotificationSettings): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/$PREFERENCES_DOC_ID"
        return try {
            val uid = requireUserId()
            val docRef = settingsDocument(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                docRef.update(
                    mapOf(
                        "morningDigestEnabled" to settings.morningDigestEnabled,
                        "morningDigestHour" to settings.morningDigestHour.coerceIn(0L, 23L),
                        "morningDigestMinute" to settings.morningDigestMinute.coerceIn(0L, 59L),
                        "eveningReviewEnabled" to settings.eveningReviewEnabled,
                        "eveningReviewHour" to settings.eveningReviewHour.coerceIn(0L, 23L),
                        "eveningReviewMinute" to settings.eveningReviewMinute.coerceIn(0L, 59L),
                        "quietHoursEnabled" to settings.quietHoursEnabled,
                        "quietStartHour" to settings.quietStartHour.coerceIn(0L, 23L),
                        "quietEndHour" to settings.quietEndHour.coerceIn(0L, 23L),
                        "smartOverdueEscalation" to settings.smartOverdueEscalation,
                        "autoSnoozeMinutes" to settings.autoSnoozeMinutes.coerceIn(5L, 180L),
                        "soundEnabled" to settings.soundEnabled,
                        "vibrationEnabled" to settings.vibrationEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "morningDigestEnabled" to settings.morningDigestEnabled,
                        "morningDigestHour" to settings.morningDigestHour.coerceIn(0L, 23L),
                        "morningDigestMinute" to settings.morningDigestMinute.coerceIn(0L, 59L),
                        "eveningReviewEnabled" to settings.eveningReviewEnabled,
                        "eveningReviewHour" to settings.eveningReviewHour.coerceIn(0L, 23L),
                        "eveningReviewMinute" to settings.eveningReviewMinute.coerceIn(0L, 59L),
                        "quietHoursEnabled" to settings.quietHoursEnabled,
                        "quietStartHour" to settings.quietStartHour.coerceIn(0L, 23L),
                        "quietEndHour" to settings.quietEndHour.coerceIn(0L, 23L),
                        "smartOverdueEscalation" to settings.smartOverdueEscalation,
                        "autoSnoozeMinutes" to settings.autoSnoozeMinutes.coerceIn(5L, 180L),
                        "soundEnabled" to settings.soundEnabled,
                        "vibrationEnabled" to settings.vibrationEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val PREFERENCES_DOC_ID = "preferences"
        private const val MAX_EPOCH_MILLIS = 4102444800000L
    }
}
