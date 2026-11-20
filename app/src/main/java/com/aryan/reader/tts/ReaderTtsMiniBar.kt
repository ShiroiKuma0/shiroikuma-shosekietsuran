package com.aryan.reader.tts

import com.aryan.reader.shared.SharedReaderTtsMiniBarState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import com.aryan.reader.shared.ui.whitebear.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.aryan.reader.R
import com.aryan.reader.tts.TtsPlaybackManager.TtsState

/**
 * Projects the playback state onto the shared mini-bar contract.
 *
 * The bar itself renders in shared (`SharedReaderTtsMiniBar`); only this
 * mapping stays platform-side because [TtsPlaybackManager.TtsState] is
 * Android's Media3-backed model.
 */
internal fun TtsPlaybackManager.TtsState.toSharedReaderTtsMiniBarState(): SharedReaderTtsMiniBarState =
    SharedReaderTtsMiniBarState(
        bookId = bookId,
        bookTitle = bookTitle,
        chapterTitle = chapterTitle,
        chunkIndex = currentChunkIndex,
        totalChunks = totalChunks,
        currentText = currentText,
        isLoading = isLoading,
        isPlaying = isPlaying,
        sessionEndedByStop = sessionEndedByStop,
        sessionFinished = sessionFinished,
        playbackSource = playbackSource.orEmpty()
    )
