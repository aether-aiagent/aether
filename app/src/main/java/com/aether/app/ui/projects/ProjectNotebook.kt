package com.aether.app.ui.projects

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException

internal const val NOTE_MAX = 4_096
private const val NOTEBOOK_LIMIT = 60
private const val STORAGE_LIMIT = 2_048_000

internal data class NotebookNote(val project: String, val source: String, val title: String, val body: String)

internal object ProjectNotebook {
    private fun storage(context: Context) = AtomicFile(File(context.noBackupFilesDir, "project-notebook-v1.json"))

    @Synchronized
    fun list(context: Context, projectId: String): List<NotebookNote> =
        read(context).filter { it.project == projectId }.reversed()

    @Synchronized
    fun save(context: Context, note: NotebookNote): Boolean {
        require(note.valid())
        val notes = read(context)
        if (notes.any { it.project == note.project && it.source == note.source }) return false
        check(notes.size < NOTEBOOK_LIMIT)
        write(context, notes + note)
        return true
    }

    @Synchronized
    fun delete(context: Context, projectId: String, source: String) {
        val notes = read(context)
        val kept = notes.filterNot { it.project == projectId && it.source == source }
        if (kept.size != notes.size) write(context, kept)
    }

    private fun NotebookNote.valid() = project.length in 1..200 && source.length in 1..200 &&
        title.length in 1..120 && body.length in 1..NOTE_MAX && body.isNotBlank()

    private fun read(context: Context): List<NotebookNote> {
        val bytes = try {
            storage(context).openRead().use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    check(out.size() + count <= STORAGE_LIMIT)
                    out.write(buffer, 0, count)
                }
                out.toByteArray()
            }
        }
        catch (_: FileNotFoundException) { return emptyList() }
        check(bytes.size <= STORAGE_LIMIT)
        val array = JSONArray(bytes.toString(Charsets.UTF_8))
        check(array.length() <= NOTEBOOK_LIMIT)
        return List(array.length()) { index ->
            val row = array.getJSONObject(index)
            NotebookNote(row.getString("project"), row.getString("source"), row.getString("title"), row.getString("body"))
                .also { check(it.valid()) }
        }
    }

    private fun write(context: Context, notes: List<NotebookNote>) {
        val array = JSONArray()
        notes.forEach {
            array.put(JSONObject().put("project", it.project).put("source", it.source).put("title", it.title).put("body", it.body))
        }
        val payload = array.toString().toByteArray(Charsets.UTF_8)
        check(payload.size <= STORAGE_LIMIT)
        val atomic = storage(context)
        val output = atomic.startWrite()
        try {
            output.write(payload)
            output.fd.sync()
            atomic.finishWrite(output)
        } catch (e: Exception) {
            atomic.failWrite(output)
            throw e
        }
    }
}
