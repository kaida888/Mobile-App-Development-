package com.example.jnckitchen.data

import com.example.jnckitchen.cleaning.CleaningSchedule
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

// cleaning schedule: households/{householdId}/cleaningTasks
// cleaning day is saved in the household (ex: SATURDAY)
class CleaningRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun tasks(householdId: String) =
        db.collection("households").document(householdId).collection("cleaningTasks")

    private fun uid(): String = auth.currentUser?.uid ?: error("Not signed in")

    // all tasks sorted by name (live)
    fun observeTasks(householdId: String): Flow<List<CleaningTask>> =
        tasks(householdId).orderBy("name").asFlow(CleaningTask::class.java)

    // adds a task someone typed
    // no assignees = Unassigned
    suspend fun addTask(householdId: String, name: String, assigneeIds: List<String> = emptyList()): String {
        val cleanName = CleaningSchedule.cleanName(name)
            ?: throw IllegalArgumentException("Task name is empty or too long")
        val ref = tasks(householdId).document()
        ref.set(CleaningTask(name = cleanName, assigneeIds = assigneeIds.distinct(), createdBy = uid())).await()
        return ref.id
    }

    // deletes it (screen keeps a copy for undo)
    suspend fun deleteTask(householdId: String, taskId: String) {
        tasks(householdId).document(taskId).delete().await()
    }

    // undo, same id
    suspend fun restoreTask(householdId: String, task: CleaningTask) {
        require(task.id.isNotEmpty()) { "Task has no id" }
        tasks(householdId).document(task.id).set(task).await()
    }

    // I pick a task (more people can pick the same one)
    suspend fun pickTask(householdId: String, taskId: String) {
        tasks(householdId).document(taskId).update("assigneeIds", FieldValue.arrayUnion(uid())).await()
    }

    // takes me off a task
    suspend fun leaveTask(householdId: String, taskId: String) {
        tasks(householdId).document(taskId).update("assigneeIds", FieldValue.arrayRemove(uid())).await()
    }

    // adds/removes one person (who's doing this? sheet)
    suspend fun setAssigned(householdId: String, taskId: String, userId: String, assigned: Boolean) {
        val change = if (assigned) FieldValue.arrayUnion(userId) else FieldValue.arrayRemove(userId)
        tasks(householdId).document(taskId).update("assigneeIds", change).await()
    }

    // sets everyone at once (empty = Unassigned)
    suspend fun setAssignees(householdId: String, taskId: String, userIds: List<String>) {
        tasks(householdId).document(taskId).update("assigneeIds", userIds.distinct()).await()
    }

    // done for this week, or not
    // saves the week so it resets by itself next week
    suspend fun setDone(householdId: String, taskId: String, done: Boolean) {
        val week = if (done) CleaningSchedule.weekKey(System.currentTimeMillis()) else ""
        tasks(householdId).document(taskId).update("doneWeek", week).await()
    }

    // changes the cleaning day
    suspend fun setCleaningDay(householdId: String, day: String) {
        val cleanDay = day.trim().uppercase()
        require(cleanDay in CleaningSchedule.DAYS) { "Unknown day: $day" }
        db.collection("households").document(householdId).update("cleaningDay", cleanDay).await()
    }

    // takes someone off all tasks (when they leave)
    suspend fun unassignFromAllTasks(householdId: String, userId: String) {
        val theirTasks = tasks(householdId).whereArrayContains("assigneeIds", userId).get().await()
        if (theirTasks.isEmpty) return
        val batch = db.batch()
        theirTasks.documents.forEach { batch.update(it.reference, "assigneeIds", FieldValue.arrayRemove(userId)) }
        batch.commit().await()
    }
}