package com.mindy.app.ui.projects

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.ProjectEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** مشروعات وقوائم مستقلة تُربط بها المهام. */
class ProjectsViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as MindyApp).container.projectRepo
    private val tasks = (app as MindyApp).container.taskRepo

    private val _projects = MutableStateFlow<List<ProjectEntity>>(emptyList())
    val projects: StateFlow<List<ProjectEntity>> = _projects.asStateFlow()

    private val _taskCounts = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val taskCounts: StateFlow<Map<Long, Int>> = _taskCounts.asStateFlow()

    private val _openCounts = MutableStateFlow<Map<Long, Int>>(emptyMap())
    val openCounts: StateFlow<Map<Long, Int>> = _openCounts.asStateFlow()

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            _projects.value = repo.all()
            val all = tasks.all()
            _taskCounts.value = all.mapNotNull { it.projectId }.groupingBy { it }.eachCount()
            _openCounts.value = all.filter { !it.isCompleted }.mapNotNull { it.projectId }
                .groupingBy { it }.eachCount()
        }
    }

    fun save(project: ProjectEntity) {
        viewModelScope.launch {
            repo.save(project)
            refresh()
        }
    }

    /**
     * حذف آمن: مهام المشروع تُفصل عنه (بدون مشروع) ولا تُحذف،
     * فلا تبقى مهمة مربوطة بمشروع غير موجود.
     */
    fun delete(project: ProjectEntity) {
        viewModelScope.launch {
            val linked = runCatching { tasks.all().filter { it.projectId == project.id } }.getOrDefault(emptyList())
            linked.forEach { task -> runCatching { tasks.save(task.copy(projectId = null)) } }
            repo.delete(project.id)
            refresh()
        }
    }
}
