package com.streamtv.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import coil.compose.AsyncImage
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.streamtv.app.data.M3uParser
import com.streamtv.app.model.Channel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.map
import java.net.HttpURLConnection
import java.net.URL

private val Bg = Color(0xFF101310)
private val Panel = Color(0xFF1B211B)
private val Accent = Color(0xFFB4C49A)
private val Context.dataStore by preferencesDataStore(name = "streamtv_settings")
private val FavoriteIds = stringSetPreferencesKey("favorite_channel_ids")

private data class PlaylistSource(val name: String, val url: String)
private val BuiltInSources = listOf(
    PlaylistSource("Catálogo geral", "https://iptv-org.github.io/iptv/index.m3u"),
    PlaylistSource("Brasil", "https://iptv-org.github.io/iptv/countries/br.m3u"),
    PlaylistSource("Português", "https://iptv-org.github.io/iptv/languages/por.m3u"),
    PlaylistSource("Notícias", "https://iptv-org.github.io/iptv/categories/news.m3u"),
    PlaylistSource("Esportes", "https://iptv-org.github.io/iptv/categories/sports.m3u"),
    PlaylistSource("Documentários", "https://iptv-org.github.io/iptv/categories/documentary.m3u")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Bg, surface = Panel)) {
                StreamHome()
            }
        }
    }
}

@Composable
private fun StreamHome() {
    var url by remember { mutableStateOf("") }
    var sourceName by remember { mutableStateOf("") }
    var channels by remember { mutableStateOf(emptyList<Channel>()) }
    var loadedSources by remember { mutableStateOf(emptySet<String>()) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val favorites by context.dataStore.data.map { it[FavoriteIds] ?: emptySet() }.collectAsState(initial = emptySet())
    var selectedGroup by remember { mutableStateOf("Todos") }
    var search by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Preparando sua biblioteca de canais...") }
    var showAdd by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Channel?>(null) }

    fun mergeChannels(current: List<Channel>, incoming: List<Channel>): List<Channel> {
        val merged = LinkedHashMap<String, Channel>()
        (current + incoming).forEach { item ->
            val old = merged[item.id]
            merged[item.id] = if (old == null) item else old.copy(
                logo = old.logo ?: item.logo,
                group = if (old.group == "Outros") item.group else old.group,
                tvgId = old.tvgId ?: item.tvgId,
                sourceNames = old.sourceNames + item.sourceNames,
                alternativeUrls = (old.alternativeUrls + item.url + item.alternativeUrls)
                    .filter { it != old.url }.distinct()
            )
        }
        return merged.values.toList()
    }

    suspend fun fetchPlaylist(source: PlaylistSource): List<Channel> = withContext(Dispatchers.IO) {
        val conn = (URL(source.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000
            readTimeout = 25000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "StreamTV-Android/0.2")
        }
        try {
            conn.inputStream.bufferedReader().use { M3uParser.parse(it.readText(), source.name) }
        } finally { conn.disconnect() }
    }

    suspend fun refreshSources(sources: List<PlaylistSource>) {
        busy = true
        message = "Atualizando ${sources.size} fontes..."
        try {
            val results = kotlinx.coroutines.coroutineScope {
                sources.map { source ->
                    async { runCatching { source to fetchPlaylist(source) } }
                }.awaitAll()
            }
            var updated = channels
            var success = 0
            var totalEntries = 0
            val failed = mutableListOf<String>()
            results.forEach { result ->
                result.onSuccess { (source, parsed) ->
                    updated = mergeChannels(updated, parsed)
                    loadedSources = loadedSources + source.name
                    success++
                    totalEntries += parsed.size
                }.onFailure { failed += it.localizedMessage ?: "falha de rede" }
            }
            channels = updated
            message = "$success/${sources.size} fontes atualizadas • ${channels.size} canais únicos • $totalEntries ocorrências" +
                if (failed.isNotEmpty()) " • ${failed.size} fontes indisponíveis" else ""
        } finally { busy = false }
    }

    LaunchedEffect(Unit) {
        if (channels.isEmpty()) refreshSources(BuiltInSources)
    }

    val groups = listOf("Todos", "Favoritos") + channels.map { it.group }.distinct().sorted()
    val visible = channels.filter {
        (selectedGroup == "Todos" || (selectedGroup == "Favoritos" && it.id in favorites) || it.group == selectedGroup) &&
            (search.isBlank() || it.name.contains(search, true))
    }.sortedBy { it.name.lowercase() }

    Column(Modifier.fillMaxSize().background(Bg).padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Column {
                Text("STREAMTV", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                Text("${channels.size} canais • ${loadedSources.size} fontes", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
            }
            Row {
                TextButton(enabled = !busy, onClick = { scope.launch { refreshSources(BuiltInSources) } }) { Text("ATUALIZAR", color = Accent) }
                TextButton(onClick = { showAdd = true }) { Text("+ LISTA", color = Accent) }
            }
        }
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Buscar canal") })
        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(groups) { group -> FilterChip(selected = selectedGroup == group, onClick = { selectedGroup = group }, label = { Text(group) }) }
        }
        Spacer(Modifier.height(10.dp))
        Text(message, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)) {
            items(visible, key = { it.id }) { channel ->
                Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(12.dp)).clickable { selected = channel }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).background(Color(0xFF30392F), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                        Text(channel.name.take(1).uppercase(), color = Accent, fontWeight = FontWeight.Bold)
                        if (!channel.logo.isNullOrBlank()) {
                            AsyncImage(model = channel.logo, contentDescription = "Logo ${channel.name}", modifier = Modifier.fillMaxSize())
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(channel.name, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(channel.group, color = Color.LightGray, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        Text("${channel.sourceCount} ${if (channel.sourceCount == 1) "fonte" else "fontes"}", color = Accent, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = {
                        val updated = if (channel.id in favorites) favorites - channel.id else favorites + channel.id
                        scope.launch { context.dataStore.edit { prefs -> prefs[FavoriteIds] = updated } }
                    }) { Text(if (channel.id in favorites) "★" else "☆", color = Accent) }
                }
            }
        }
    }

    if (showAdd) AlertDialog(
        onDismissRequest = { showAdd = false },
        title = { Text("Adicionar playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = sourceName, onValueChange = { sourceName = it }, label = { Text("Nome da lista") }, singleLine = true)
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL M3U / M3U8") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(enabled = url.startsWith("https://") && !busy, onClick = {
            showAdd = false
            val source = PlaylistSource(sourceName.ifBlank { "Lista personalizada" }, url)
            scope.launch {
                busy = true
                try {
                    val parsed = fetchPlaylist(source)
                    channels = mergeChannels(channels, parsed)
                    loadedSources = loadedSources + source.name
                    message = "${parsed.size} entradas importadas de ${source.name} • ${channels.size} canais únicos"
                } catch (e: Exception) { message = "Não foi possível carregar a lista: ${e.localizedMessage ?: "erro de rede"}" }
                finally { busy = false; url = ""; sourceName = "" }
            }
        }) { Text("Importar") } },
        dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancelar") } }
    )
    selected?.let { channel -> PlayerDialog(channel = channel, onClose = { selected = null }) }
}

@Composable
private fun PlayerDialog(channel: Channel, onClose: () -> Unit) {
    val context = LocalContext.current
    val player = remember(channel.url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(channel.url))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black)) {
            Row(Modifier.fillMaxWidth().background(Bg).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(channel.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Disponível em ${channel.sourceCount} fontes", color = Accent, style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = onClose) { Text("FECHAR", color = Accent) }
            }
            AndroidView(factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true } },
                modifier = Modifier.fillMaxWidth().weight(1f))
            Text("Se o canal não iniciar, a transmissão pode estar indisponível ou exigir autenticação.", color = Color.LightGray,
                modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
        }
    }
}
