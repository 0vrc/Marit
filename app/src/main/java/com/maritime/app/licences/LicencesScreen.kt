package com.maritime.app.licences

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.maritime.app.R
import com.maritime.app.ui.ScreenTitle
import com.maritime.app.ui.listWidth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val LICENCE_ASSET = "licenses/libraries.txt"

private sealed interface Loaded {
    data object Loading : Loaded
    data object Failed : Loaded
    data class Ready(val book: LicenceBook) : Loaded
}

private suspend fun load(context: Context): Loaded = withContext(Dispatchers.IO) {
    runCatching { context.assets.open(LICENCE_ASSET).bufferedReader().use(LicenceBook::parse) }
        .fold({ Loaded.Ready(it) }, { Loaded.Failed })
}

@Composable
fun LicencesScreen(onClose: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val loaded by produceState<Loaded>(Loaded.Loading) { value = load(context) }
    // "name version" is unique, and survives a rotation.
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    val book = (loaded as? Loaded.Ready)?.book
    val open = book?.libraries?.firstOrNull { "${it.name} ${it.version}" == openKey }
    BackHandler { if (open != null) openKey = null else onClose() }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding().listWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ if (open != null) openKey = null else onClose() }, Modifier.padding(start = 8.dp)) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.licences_close))
                }
                ScreenTitle(if (open != null) R.string.licences_text_title else R.string.licences_title, Modifier.weight(1f))
            }
            when {
                book != null && open != null -> LicenceDetail(book, open, Modifier.weight(1f))
                book != null -> LicenceList(book.libraries, { openKey = "${it.name} ${it.version}" }, Modifier.weight(1f))
                loaded is Loaded.Failed -> Message(R.string.licences_error)
                else -> Message(R.string.licences_loading)
            }
        }
    }
}

@Composable
private fun Message(@StringRes text: Int) {
    Text(stringResource(text), Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun LicenceList(libraries: List<LicenceLibrary>, onOpen: (LicenceLibrary) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text(
                stringResource(R.string.licences_detail),
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        items(libraries, key = { "${it.name} ${it.version}" }) { lib ->
            Column(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(lib) }
                    .heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(lib.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.licences_row_detail, lib.version, lib.licence),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun LicenceDetail(book: LicenceBook, lib: LicenceLibrary, modifier: Modifier = Modifier) {
    // Splitting a 75 KB text is cheap, but it still stays off the main thread.
    val blocks by produceState<List<Pair<Boolean, String>>>(emptyList(), lib) {
        value = withContext(Dispatchers.Default) {
            book.textsOf(lib).flatMap { text ->
                listOf(true to text.title) + licenceParagraphs(text.body).map { false to it }
            }
        }
    }
    LazyColumn(modifier.fillMaxWidth().padding(horizontal = 20.dp), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(lib.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.licences_row_detail, lib.version, lib.licence), style = MaterialTheme.typography.bodyMedium)
                Text(lib.copyright, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
        items(blocks.size) { i ->
            val (isTitle, text) = blocks[i]
            if (isTitle) {
                Text(text, Modifier.padding(top = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall)
            } else {
                Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
