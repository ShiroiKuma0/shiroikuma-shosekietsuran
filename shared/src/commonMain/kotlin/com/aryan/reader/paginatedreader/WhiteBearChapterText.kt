package com.aryan.reader.paginatedreader

/**
 * shiroikuma fork: the text blocks of a chapter in the order [EpubChapterTextIndex] lays them out —
 * each block's text, then one separator. A place found in the text put together so is one the index
 * understands ([EpubChapterTextIndex.anchorForSelection]); the automation door's "add_highlight"
 * finds its passage that way.
 */
fun whiteBearChapterTextBlocks(blocks: List<SemanticBlock>): List<SemanticTextBlock> =
    blocks.flatMap { it.flattenToTextBlocks() }
