package com.simon.harmonichackernews.settings

/** One parsed tag row. Usernames and tags are already trimmed and non-empty. */
data class ImportedUserTag(
    val username: String,
    val tag: String,
    val color: UserTagColor = UserTagColor.Theme,
)

/**
 * Portable CSV transfer for tagged users. The export always writes category and color; the import
 * also accepts plain `username,tag` files, where the missing category becomes [DEFAULT_CATEGORY].
 */
object UserTagsTransfer {
    const val DEFAULT_CATEGORY = "Imported"
    const val MAX_CHARS = 512 * 1024

    fun filename(year: Int, month: Int, day: Int): String =
        "HarmonicUserTags$year-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}.csv"

    fun csv(tags: Map<String, String>, colors: Map<String, UserTagColor>): String = buildString {
        append("username,category,color\r\n")
        for ((username, tag) in tags.entries
            .filter { it.value.isNotBlank() }
            .sortedWith(compareBy<Map.Entry<String, String>> { it.key.lowercase() }.thenBy { it.key })) {
            appendField(username.trim())
            append(',')
            appendField(tag.trim())
            append(',')
            appendField((colors[username] ?: UserTagColor.Theme).label)
            append("\r\n")
        }
    }

    /** Returns the valid rows in file order; malformed or blank rows are skipped. */
    fun parse(content: String): List<ImportedUserTag> {
        if (content.isEmpty() || content.length > MAX_CHARS) return emptyList()
        val rows = rows(content.removePrefix("\uFEFF"))
        val body = rows.filter { row -> row.any { it.isNotEmpty() } }
        val records = if (body.firstOrNull()?.firstOrNull()?.equals("username", ignoreCase = true) == true) {
            body.drop(1)
        } else {
            body
        }
        return records.mapNotNull { row ->
            val username = row.getOrNull(0)?.trim()?.takeIf(String::isNotEmpty) ?: return@mapNotNull null
            val category = row.getOrNull(1)?.trim()?.takeIf(String::isNotEmpty)
            val colorLabel = row.getOrNull(2)?.trim()
            ImportedUserTag(
                username = username,
                tag = category ?: DEFAULT_CATEGORY,
                color = UserTagColor.fromLabel(colorLabel) ?: UserTagColor.Theme,
            )
        }
    }

    /** Merges parsed rows into the repository. Imported rows win over existing tags. */
    fun applyTo(repository: UserTagsRepository, entries: List<ImportedUserTag>): Int {
        var applied = 0
        for (entry in entries) {
            if (repository.setTag(entry.username, entry.tag, entry.color)) applied++
        }
        return applied
    }

    private fun StringBuilder.appendField(value: String) {
        val quoted = value.any { it == ',' || it == '"' || it == '\r' || it == '\n' }
        if (!quoted) {
            append(value)
            return
        }
        append('"')
        for (char in value) {
            if (char == '"') append('"')
            append(char)
        }
        append('"')
    }

    private fun rows(content: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var index = 0
        var fieldStarted = false
        while (index < content.length) {
            val char = content[index]
            when {
                quoted && char == '"' && content.getOrNull(index + 1) == '"' -> {
                    field.append('"')
                    index += 2
                    continue
                }
                quoted && char == '"' -> quoted = false
                quoted -> field.append(char)
                char == '"' && !fieldStarted -> {
                    quoted = true
                    fieldStarted = true
                }
                char == ',' -> {
                    row += field.toString()
                    field.clear()
                    fieldStarted = false
                }
                char == '\n' || char == '\r' -> {
                    if (char == '\r' && content.getOrNull(index + 1) == '\n') index++
                    row += field.toString()
                    rows += row.toList()
                    row.clear()
                    field.clear()
                    fieldStarted = false
                }
                else -> {
                    field.append(char)
                    fieldStarted = true
                }
            }
            index++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row += field.toString()
            rows += row.toList()
        }
        return rows
    }
}
