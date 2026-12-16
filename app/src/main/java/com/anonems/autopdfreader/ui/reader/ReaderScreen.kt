package com.anonems.autopdfreader.ui.reader

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()

    // État de visibilité de la bulle flottante
    var isBubbleVisible by remember { mutableStateOf(true) }

    // États pour le zoom à deux doigts
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.DarkGray)
            // Clic simple sur l'écran pour afficher ou masquer la bulle
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                isBubbleVisible = !isBubbleVisible
            },
        contentAlignment = Alignment.Center
    ) {
        when (val state = uiState) {
            is ReaderUiState.Loading -> CircularProgressIndicator()

            is ReaderUiState.Error -> {
                Text(
                    text = state.message,
                    color = MaterialTheme.colorScheme.error
                )
            }

            is ReaderUiState.Success -> {
                val listState = rememberLazyListState(
                    initialFirstVisibleItemIndex = state.initialPage
                )
                val focusRequester = remember { FocusRequester() }

                // Demande le focus UNIQUEMENT une fois que la liste est affichée
                LaunchedEffect(Unit) {
                    focusRequester.requestFocus()
                }

                // Masque automatiquement la bulle dès que l'utilisateur commence à défiler
                LaunchedEffect(listState.isScrollInProgress) {
                    if (listState.isScrollInProgress && isBubbleVisible) {
                        isBubbleVisible = false
                    }
                }

                // Sauvegarde automatique de la page visible dans Room
                val currentVisiblePage by remember {
                    derivedStateOf { listState.firstVisibleItemIndex }
                }
                LaunchedEffect(currentVisiblePage) {
                    viewModel.updateLastReadPage(currentVisiblePage)
                }

                // Zone de lecture plein écran avec focus et molette directement attachés
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRequester(focusRequester)
                        .focusable()
                        // 1. Gestion des molettes analogiques / encodeurs rotatifs
                        .onRotaryScrollEvent { event ->
                            isBubbleVisible = false
                            coroutineScope.launch {
                                listState.scrollBy(event.verticalScrollPixels)
                            }
                            true
                        }
                        // 2. Gestion des molettes crantées envoyant Haut / Bas (émulateur + certains volants)
                        .onKeyEvent { keyEvent ->
                            if (keyEvent.type == KeyEventType.KeyDown) {
                                when (keyEvent.key) {
                                    Key.DirectionDown -> {
                                        isBubbleVisible = false
                                        coroutineScope.launch { listState.animateScrollBy(250f) }
                                        true
                                    }
                                    Key.DirectionUp -> {
                                        isBubbleVisible = false
                                        coroutineScope.launch { listState.animateScrollBy(-250f) }
                                        true
                                    }
                                    else -> false
                                }
                            } else {
                                false
                            }
                        }
                        // 3. Zoom à deux doigts
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 3f)
                                offset = if (scale > 1f) offset + pan else Offset.Zero
                            }
                        }
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                ) {
                    items(
                        count = state.totalPages,
                        key = { pageIndex -> pageIndex }
                    ) { pageIndex ->
                        PdfPageItem(
                            pageIndex = pageIndex,
                            viewModel = viewModel
                        )
                    }
                }

                // Tronque le titre à 10 caractères maximum
                val shortTitle = remember(state.title) {
                    if (state.title.length > 10) {
                        state.title.take(10) + "…"
                    } else {
                        state.title
                    }
                }

                // Bulle flottante semi-transparente rétractable en haut à gauche
                AnimatedVisibility(
                    visible = isBubbleVisible,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { -it }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { -it }),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(16.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.70f),
                        shadowElevation = 6.dp,
                        modifier = Modifier.clickable { onBack() }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "←",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = shortTitle,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageItem(
    pageIndex: Int,
    viewModel: ReaderViewModel
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = pageIndex) {
        value = viewModel.renderPageBitmap(pageIndex)
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = "Page ${pageIndex + 1}",
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth()
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(600.dp)
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    }
}
