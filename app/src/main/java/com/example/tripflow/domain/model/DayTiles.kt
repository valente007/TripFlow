package com.example.tripflow.domain.model

internal enum class TileDirection(val step: Int) { UP(-1), DOWN(1) }

internal fun List<ProgramEntry>.moveTile(
    id: String,
    direction: TileDirection,
): List<ActivityProgress>? {
    val parents = routeParents()
    val roots = filter { it.activity.id !in parents }.toMutableList()
    val children = filter { it.activity.id in parents }.groupBy { parents.getValue(it.activity.id) }
        .mapValues { (_, entries) -> entries.toMutableList() }.toMutableMap()
    val parentId = parents[id]
    if (parentId != null) {
        val siblings = children.getValue(parentId)
        val index = siblings.indexOfFirst { it.activity.id == id }
        val destination = index + direction.step
        val tile = siblings.removeAt(index)
        if (destination in 0..siblings.lastIndex) {
            siblings.add(destination, tile)
        } else {
            // Leaving a group inserts the tile at its boundary, even beside another route.
            val parentIndex = roots.indexOfFirst { it.activity.id == parentId }
            roots.add(parentIndex + if (direction == TileDirection.DOWN) 1 else 0, tile.withRoute(null))
        }
    } else {
        val index = roots.indexOfFirst { it.activity.id == id }
        if (index < 0) return null
        val destination = index + direction.step
        val neighbor = roots.getOrNull(destination) ?: return null
        val tile = roots.removeAt(index)
        if (tile.type != EntryType.ROUTE && neighbor.type == EntryType.ROUTE) {
            val routeId = neighbor.activity.id
            val stops = children.getOrPut(routeId) { mutableListOf() }
            val insertion = if (direction == TileDirection.UP) stops.size else 0
            stops.add(insertion, tile.withRoute(routeId))
        } else {
            roots.add(destination, tile)
        }
    }
    return roots.flatMap { listOf(it) + children[it.activity.id].orEmpty() }
        .mapIndexed { index, tile -> tile.progress.copy(position = index) }
}

private fun ProgramEntry.withRoute(routeId: String?): ProgramEntry {
    val details = activity.copy(type = type, routeId = routeId)
    val existing = progress.edit ?: ActivityEdit(
        activity.title, "", activity.startTime, activity.endTime, activity.location?.mapLabel().orEmpty(),
    )
    return ProgramEntry(details, progress.copy(edit = existing.copy(details = details, standalone = routeId == null)))
}
