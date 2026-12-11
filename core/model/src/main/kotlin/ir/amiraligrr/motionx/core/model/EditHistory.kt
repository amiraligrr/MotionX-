package ir.amiraligrr.motionx.core.model

/**
 * Bounded undo/redo history for an immutable project. Bounding is intentional:
 * long editing sessions must not retain every intermediate document in memory.
 */
class EditHistory<T>(
    initialState: T,
    private val limit: Int = 40,
) {
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()

    var current: T = initialState
        private set

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun push(next: T): T {
        if (next == current) return current
        undoStack.addLast(current)
        while (undoStack.size > limit) undoStack.removeFirst()
        redoStack.clear()
        current = next
        return current
    }

    fun undo(): T {
        if (undoStack.isEmpty()) return current
        redoStack.addLast(current)
        while (redoStack.size > limit) redoStack.removeFirst()
        current = undoStack.removeLast()
        return current
    }

    fun redo(): T {
        if (redoStack.isEmpty()) return current
        undoStack.addLast(current)
        current = redoStack.removeLast()
        return current
    }

    fun reset(value: T) {
        undoStack.clear()
        redoStack.clear()
        current = value
    }
}
