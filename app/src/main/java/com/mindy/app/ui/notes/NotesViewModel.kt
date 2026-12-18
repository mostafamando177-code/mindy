package com.mindy.app.ui.notes

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.NoteEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotesViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as MindyApp).container.noteRepo
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val notes: StateFlow<List<NoteEntity>> = combine(repo.observeAll(), _query) { all, query ->
        if (query.isBlank()) all
        else all.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.content.contains(query, ignoreCase = true) ||
                it.category.contains(query, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setQuery(value: String) { _query.value = value }

    fun save(note: NoteEntity, onSaved: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repo.save(note)
            (getApplication<com.mindy.app.MindyApp>()).container.sounds.play(com.mindy.app.util.SoundEvent.SAVE_OK)
            onSaved(id)
        }
    }

    fun delete(note: NoteEntity) {
        viewModelScope.launch { repo.delete(note) }
    }

    fun togglePin(note: NoteEntity) {
        viewModelScope.launch { repo.save(note.copy(isPinned = !note.isPinned, updatedAt = System.currentTimeMillis())) }
    }
}
