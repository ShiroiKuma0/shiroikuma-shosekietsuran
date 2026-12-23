package com.aryan.reader.shared.reader

/*
 * 白い熊: an EPUB may list its authors in several <dc:creator> tags. They are read together and
 * joined by an ampersand, “John Doe & Jane Doe” — the form a single tag with several authors has,
 * which the library splits again when it filters by author.
 */

/** One <dc:creator>: its text, its id and the role written on the tag itself (EPUB 2). */
data class EpubCreator(val name: String?, val id: String? = null, val role: String? = null)

/**
 * The authors of a package in document order. A creator marked with another role only — an
 * illustrator, a translator — is left out, unless nobody is marked as an author.
 */
fun epubAuthorLine(creators: List<EpubCreator>, metaElements: List<MobileEpubMetaElement>): String? {
    val named = creators.filter { !it.name.isNullOrBlank() }
    val authors = named.filter { creator ->
        val refined = metaElements
            .filter { meta ->
                creator.id != null && meta.property.equals("role", ignoreCase = true) &&
                    meta.refines?.trim()?.removePrefix("#") == creator.id
            }
            .mapNotNull { it.text }
        val roles = (refined + listOfNotNull(creator.role)).map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        roles.isEmpty() || "aut" in roles
    }
    return authors.ifEmpty { named }
        .map { it.name.orEmpty().replace(CreatorSpaceRegex, " ").trim() }
        .distinct()
        .joinToString(" & ")
        .takeIf { it.isNotEmpty() }
}

/** Every creator of a package document given as text. */
fun parseEpubCreators(opf: String): List<EpubCreator> =
    CreatorTagRegex.findAll(opf).map { match ->
        val attributes = match.groupValues[1]
        EpubCreator(
            name = match.groupValues[2].replace(CreatorInnerTagRegex, " ").decodeEpubEntities()
                .replace(CreatorSpaceRegex, " ").trim(),
            id = CreatorIdRegex.find(attributes)?.groupValues?.get(2),
            role = CreatorRoleRegex.find(attributes)?.groupValues?.get(2),
        )
    }.toList()

private val CreatorSpaceRegex = Regex("""\s+""")
private val CreatorInnerTagRegex = Regex("<[^>]+>")
private val CreatorTagRegex = Regex(
    """<(?:[\w.-]+:)?creator(\s(?:[^>"']|"[^"]*"|'[^']*')*)?(?<!/)>([\s\S]*?)</(?:[\w.-]+:)?creator\s*>""",
    RegexOption.IGNORE_CASE,
)
private val CreatorIdRegex = Regex("""\sid\s*=\s*(["'])(.*?)\1""", RegexOption.IGNORE_CASE)
private val CreatorRoleRegex = Regex("""\s(?:[\w.-]+:)?role\s*=\s*(["'])(.*?)\1""", RegexOption.IGNORE_CASE)
