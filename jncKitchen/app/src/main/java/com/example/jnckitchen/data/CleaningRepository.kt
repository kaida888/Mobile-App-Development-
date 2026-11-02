package com.example.jnckitchen.data

import com.example.jnckitchen.cleaning.CleaningSchedule
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

// This is the kitchen Cleaning Schedule.
// Tasks live at households/{householdId}/cleaningTasks/{taskId}.
// The chosen cleaning day lives at households/{householdId}.cleaningDay (like "SATURDAY").
// (the security rules already allow only household members, like the other subcollections)
class CleaningRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private fun tasks(householdId: String) =
        db.collection("households").document(householdId).collection("cleaningTasks")

    private fun uid(): String = auth.currentUser?.uid ?: error("Not signed in")

    // This is the live list of tasks, sorted by name. It updates on every phone when something changes.
    fun observeTasks(householdId: String): Flow<List<CleaningTask>> =
        tasks(householdId).orderBy("name").asFlow(CleaningTask::class.java)

    // This adds a task that a user typed, like "Wash dishes".
    // (assigneeIds empty = Unassigned, so anyone can take it)
    suspend fun addTask(householdId: String, name: String, assigneeIds: List<String> = emptyList()): String {
        val cleanName = CleaningSchedule.cleanName(name)
            ?: throw IllegalArgumentException("Task name is empty or too long")
        val ref = tasks(householdId).document()
        ref.set(CleaningTask(name = cleanName, assigneeIds = assigneeIds.distinct(), createdBy = uid())).await()
        return ref.id
    }

    // This deletes a task. The screen should keep the task, so the Undo button can give it to restoreTask.
    suspend fun deleteTask(householdId: String, taskId: String) {
        tasks(householdId).document(taskId).delete().await()
    }

    // This puts a deleted task back with the same ID. (for the Undo button)
    suspend fun restoreTask(householdId: String, task: CleaningTask) {
        require(task.id.isNotEmpty()) { "Task has no id" }
        tasks(householdId).document(task.id).set(task).await()
    }

    // This lets the signed-in user pick a task. (several people can pick the same task,
    // and one person can pick several tasks)
    suspend fun pickTask(householdId: String, taskId: String) {
        tasks(householdId).document(taskId).update("assigneeIds", FieldValue.arrayUnion(uid())).await()
    }

    // This takes the signed-in user off a task.
    suspend fun leaveTask(householdId: String, taskId: String) {
        tasks(householdId).document(taskId).update("assigneeIds", FieldValue.arrayRemove(uid())).await()
    }

    // This adds or removes one person on a task. (for tapping a person in "Who's doing this?",
    // so several people can be ticked, and tapping again un-ticks them)
    suspend fun setAssigned(householdId: String, taskId: String, userId: String, assigned: Boolean) {
        val change = if (assigned) FieldValue.arrayUnion(userId) else FieldValue.arrayRemove(userId)
        tasks(householdId).document(taskId).update("assigneeIds", change).await()
    }

    // This sets exactly who is doing a task, all at once. (an empty list = Unassigned)
    suspend fun setAssignees(householdId: String, taskId: String, userIds: List<String>) {
        tasks(householdId).document(taskId).update("assigneeIds", userIds.distinct()).await()
    }

    // This ticks a task done for this week, or un-ticks it.
    // (it saves the week code, so the task becomes "not done" again by itself next week)
    suspend fun setDone(householdId: String, taskId: String, done: Boolean) {
        val week = if (done) CleaningSchedule.weekKey(System.currentTimeMillis()) else ""
        tasks(householdId).document(taskId).update("doneWeek", week).await()
    }

    // This changes the household's cleaning day. Any member can do this.
    // (day is like "SATURDAY", see CleaningSchedule.DAYS)
    suspend fun setCleaningDay(householdId: String, day: String) {
        val cleanDay = day.trim().uppercase()
        require(cleanDay in CleaningSchedule.DAYS) { "Unknown day: $day" }
        db.collection("households").document(householdId).update("cleaningDay", cleanDay).await()
    }

    // This takes a person off every task. (call it when someone leaves or is removed,
    // so their tasks show as Unassigned if nobody else picked them)
    suspend fun unassignFromAllTasks(householdId: String, userId: String) {
        val theirTasks = tasks(householdId).whereArrayContains("assigneeIds", userId).get().await()
        if (theirTasks.isEmpty) return
        val batch = db.batch()
        theirTasks.documents.forEach { batch.update(it.reference, "assigneeIds", FieldValue.arrayRemove(userId)) }
        batch.commit().await()
    }
}