package com.mindy.app.ui.files

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindy.app.MindyApp
import com.mindy.app.data.db.FileEntryEntity
import com.mindy.app.data.db.FileSourceEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.mindy.app.ui.i18n.tr

class FilesViewModel(app: Application) : AndroidViewModel(app) {

    private val container = (app as MindyApp).container
    private val repo = container.fileRepo
    private val context = app.applicationContext

    val sources: StateFlow<List<FileSourceEntity>> = repo.observeSources()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val entries: StateFlow<List<FileEntryEntity>> = repo.observeEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _category = MutableStateFlow(tr("الكل"))
    val category: StateFlow<String> = _category.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val visibleFiles: StateFlow<List<FileEntryEntity>> = combine(entries, _query, _category) { list, q, cat ->
        list.filter { file ->
            val matchesQuery = q.isBlank() || file.name.contains(q, ignoreCase = true)
            val matchesCategory = cat == "الكل" || file.category == cat
            matchesQuery && matchesCategory
        }.sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setQuery(value: String) { _query.value = value }
    fun setCategory(value: String) { _category.value = value }
    fun clearMessage() { _message.value = null }

    fun addFolder(uri: Uri) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
                val document = DocumentFile.fromTreeUri(context, uri)
                val name = document?.name ?: tr("مجلد")
                repo.addSource(FileSourceEntity(treeUri = uri.toString(), displayName = name))
                scanFolder(uri)
                _message.value = "تمت إضافة المجلد: $name"
            } catch (e: Exception) {
                _message.value = "تعذر إضافة المجلد: ${e.message}"
            } finally {
                _busy.value = false
            }
        }
    }

    fun scanAll() {
        viewModelScope.launch {
            _busy.value = true
            try {
                sources.value.forEach { source ->
                    runCatching { scanFolder(Uri.parse(source.treeUri)) }
                }
                _message.value = tr("تم تحديث قائمة الملفات")
            } finally {
                _busy.value = false
            }
        }
    }

    private suspend fun scanFolder(treeUri: Uri) = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext
        val existing = repo.entries().associateBy { it.uri }
        val files = mutableListOf<FileEntryEntity>()
        collectFiles(root, files, existing, 0)
        files.forEach { entry -> repo.addEntry(entry) }
    }

    private fun collectFiles(
        dir: DocumentFile,
        out: MutableList<FileEntryEntity>,
        existing: Map<String, FileEntryEntity>,
        depth: Int
    ) {
        if (depth > 6) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        for (child in children) {
            if (child.isDirectory) {
                collectFiles(child, out, existing, depth + 1)
            } else {
                val uri = child.uri.toString()
                val known = existing[uri]
                val mime = child.type ?: ""
                if (isSupported(mime, child.name ?: "")) {
                    out.add(
                        FileEntryEntity(
                            id = known?.id ?: 0L,
                            uri = uri,
                            name = child.name ?: tr("ملف"),
                            mimeType = mime,
                            size = child.length(),
                            category = known?.category ?: tr("عام"),
                            isFavorite = known?.isFavorite ?: false,
                            addedAt = known?.addedAt ?: System.currentTimeMillis(),
                            lastOpenedAt = known?.lastOpenedAt
                        )
                    )
                }
            }
        }
    }

    private fun isSupported(mime: String, name: String): Boolean {
        val lower = name.lowercase()
        return mime == "application/pdf" ||
            mime.startsWith("text/") ||
            mime.contains("wordprocessingml") ||
            mime.contains("spreadsheetml") ||
            mime == "application/msword" ||
            mime == "application/vnd.ms-excel" ||
            lower.endsWith(".pdf") || lower.endsWith(".txt") || lower.endsWith(".docx") ||
            lower.endsWith(".xlsx") || lower.endsWith(".doc") || lower.endsWith(".xls")
    }

    fun setCategory(entry: FileEntryEntity, category: String) {
        viewModelScope.launch { repo.updateEntry(entry.copy(category = category)) }
    }

    fun toggleFavorite(entry: FileEntryEntity) {
        viewModelScope.launch { repo.updateEntry(entry.copy(isFavorite = !entry.isFavorite)) }
    }

    fun removeSource(source: FileSourceEntity) {
        viewModelScope.launch {
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    Uri.parse(source.treeUri),
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            repo.removeSource(source.id)
        }
    }

    fun openFile(entry: FileEntryEntity): String? {
        val uri = Uri.parse(entry.uri)
        val mime = entry.mimeType.ifBlank { "*/*" }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            viewModelScope.launch {
                repo.updateEntry(entry.copy(lastOpenedAt = System.currentTimeMillis()))
            }
            null
        } catch (e: Exception) {
            tr("لا يوجد تطبيق مثبت يمكنه فتح هذا النوع من الملفات.")
        }
    }
}
