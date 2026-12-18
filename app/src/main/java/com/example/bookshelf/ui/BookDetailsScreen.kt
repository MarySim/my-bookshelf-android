package com.example.bookshelf.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.example.bookshelf.R
import com.example.bookshelf.domain.Book
import com.example.bookshelf.domain.ReadingStatus
import com.example.bookshelf.domain.ShelfBook
import com.example.bookshelf.domain.catalogGenre
import com.example.bookshelf.domain.openLibraryWorkId
import com.example.bookshelf.label

@Composable
internal fun BookDetailsScreen(
    state: BookDetailsUiState,
    saved: ShelfBook?,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onAdd: (Book) -> Unit,
    onStatusChanged: (ReadingStatus) -> Unit,
) {
    val closeLabel = stringResource(R.string.details_close)
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.details_title),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
            )
            IconButton(
                onClick = onClose,
                modifier = Modifier.semantics { contentDescription = closeLabel },
            ) {
                Text("×", style = MaterialTheme.typography.headlineMedium)
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val details = state.details
            if (details != null) {
                val book = details.book
                Text(book.title, style = MaterialTheme.typography.headlineSmall)
                if (book.authors.isNotEmpty()) Text(book.authors.joinToString())
                book.firstPublishYear?.let { Text(stringResource(R.string.publication_year, it)) }
                Text(stringResource(R.string.category_select, stringResource(book.catalogGenre.label)))
                if (saved == null) {
                    Button(onClick = { onAdd(book) }) { Text(stringResource(R.string.shelf_add)) }
                } else {
                    ReadingStatusPicker(saved.status, onStatusChanged)
                }
                val uriHandler = LocalUriHandler.current
                book.id.openLibraryWorkId?.let { id ->
                    TextButton(onClick = { uriHandler.openUri("https://openlibrary.org/works/$id") }) {
                        Text(stringResource(R.string.details_open_library))
                    }
                }
                Text(stringResource(R.string.details_description), style = MaterialTheme.typography.titleMedium)
                if (details.description != null) {
                    DescriptionText(details.description)
                } else if (details.descriptionLoaded) {
                    Text(stringResource(R.string.details_no_description))
                }
            }
            if (state.loading) CircularProgressIndicator()
            if (state.error) {
                Text(stringResource(if (details?.descriptionLoaded == true) R.string.details_cached else R.string.details_error))
                TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
        }
    }
}

@Composable
private fun DescriptionText(description: String) {
    val linkColor = MaterialTheme.colorScheme.primary
    val formatted = remember(description, linkColor) {
        val text = description.replace(Regex("""(?m)^[ \t]*-{3,}[ \t]*$"""), "")
            .replace(Regex("""\n{3,}"""), "\n\n")
        val links = Regex("""\[([^\]]+)]\((https?://[^\s)]+)\)""")
        buildAnnotatedString {
            var start = 0
            for (match in links.findAll(text)) {
                append(text.substring(start, match.range.first))
                withLink(
                    LinkAnnotation.Url(
                        match.groupValues[2],
                        TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
                    )
                ) {
                    append(match.groupValues[1])
                }
                start = match.range.last + 1
            }
            append(text.substring(start))
        }
    }
    Text(formatted)
}
