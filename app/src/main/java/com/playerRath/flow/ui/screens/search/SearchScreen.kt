package com.playerRath.flow.ui.screens.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.playerRath.flow.data.model.LocalMediaItem
import com.playerRath.flow.data.model.MediaType
import com.playerRath.flow.ui.components.FlowCompactVideoRow
import com.playerRath.flow.ui.components.RathFilterChipRow
import com.playerRath.flow.ui.components.RathTopBar
import com.playerRath.flow.ui.screens.music.MusicTrackRow

enum class SearchScope(val label: String) {
    ALL("All"),
    VIDEOS("Videos"),
    MUSIC("Music"),
}

@Composable
fun SearchScreen(
    videos: List<LocalMediaItem>,
    audios: List<LocalMediaItem>,
    currentlyPlayingUri: String?,
    onBack: () -> Unit,
    onVideoClick: (LocalMediaItem, List<LocalMediaItem>) -> Unit,
    onAudioClick: (LocalMediaItem, List<LocalMediaItem>) -> Unit,
    onToggleLike: (LocalMediaItem) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var scope by rememberSaveable { mutableStateOf(SearchScope.ALL) }

    val matchingVideos = remember(query, scope, videos) {
        if (scope == SearchScope.MUSIC) emptyList()
        else {
            val q = query.trim().lowercase()
            if (q.isEmpty()) videos.take(20)
            else videos.filter {
                it.title.lowercase().contains(q) ||
                    it.folderName.lowercase().contains(q) ||
                    it.codec.lowercase().contains(q)
            }
        }
    }

    val matchingAudios = remember(query, scope, audios) {
        if (scope == SearchScope.VIDEOS) emptyList()
        else {
            val q = query.trim().lowercase()
            if (q.isEmpty()) audios.take(20)
            else audios.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q) ||
                    it.folderName.lowercase().contains(q)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        RathTopBar(title = "Search Local Library", onBack = onBack)

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search videos, folders, songs, artists...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )

        RathFilterChipRow(
            items = SearchScope.entries,
            selectedItem = scope,
            labelOf = { it.label },
            onSelect = { scope = it },
        )

        if (matchingVideos.isEmpty() && matchingAudios.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No matching local media found.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                if (matchingVideos.isNotEmpty()) {
                    item {
                        Text(
                            text = "Videos (${matchingVideos.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                    items(matchingVideos, key = { "sv_${it.contentUri}" }) { video ->
                        FlowCompactVideoRow(
                            video = video,
                            onClick = { onVideoClick(video, matchingVideos) },
                        )
                    }
                }

                if (matchingAudios.isNotEmpty()) {
                    item {
                        Text(
                            text = "Music (${matchingAudios.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                    items(matchingAudios, key = { "sa_${it.contentUri}" }) { audio ->
                        MusicTrackRow(
                            track = audio,
                            isCurrent = audio.contentUri == currentlyPlayingUri,
                            onClick = { onAudioClick(audio, matchingAudios) },
                            onToggleLike = { onToggleLike(audio) },
                        )
                    }
                }
            }
        }
    }
}
