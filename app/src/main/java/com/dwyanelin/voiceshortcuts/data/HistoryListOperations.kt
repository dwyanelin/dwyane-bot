package com.dwyanelin.voiceshortcuts.data

import com.dwyanelin.voiceshortcuts.domain.model.CommandHistoryEntry

data class DeletedHistoryItem(
    val entry: CommandHistoryEntry,
    val originalIndex: Int
)

/**
 * Pure list transformations for individual command history deletion and index-preserving undo.
 */
object HistoryListOperations {

    const val MAX_HISTORY_ENTRIES = 60

    fun removeEntry(history: List<CommandHistoryEntry>, entryId: String): Pair<List<CommandHistoryEntry>, DeletedHistoryItem?> {
        val index = history.indexOfFirst { it.id == entryId }
        if (index < 0) return history to null
        val removed = DeletedHistoryItem(entry = history[index], originalIndex = index)
        val remaining = history.filterIndexed { i, _ -> i != index }
        return remaining to removed
    }

    fun restoreEntry(
        history: List<CommandHistoryEntry>,
        deleted: DeletedHistoryItem,
        maxEntries: Int = MAX_HISTORY_ENTRIES
    ): List<CommandHistoryEntry> {
        if (history.any { it.id == deleted.entry.id }) {
            return history
        }
        val insertIndex = deleted.originalIndex.coerceIn(0, history.size)
        return buildList(history.size + 1) {
            addAll(history.subList(0, insertIndex))
            add(deleted.entry)
            addAll(history.subList(insertIndex, history.size))
        }.take(maxEntries)
    }
}
