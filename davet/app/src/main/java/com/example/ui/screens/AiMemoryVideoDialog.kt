package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.ai.AiVideoStoryboardResult
import com.example.data.model.DavetimEvent
import com.example.data.model.MemoryItem
import com.example.data.model.UiState
import com.example.ui.components.EditorialCard
import com.example.ui.components.EditorialPrimaryButton
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.GreatVibesFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.util.GalleryIntelligenceUtils
import com.example.util.Mp4MemoryVideoGenerator
import com.example.util.VideoAspectRatioPreset
import com.example.util.VideoExportResult
import com.example.util.VideoGenerationConfig
import com.example.util.VideoMotionStyle
import com.example.util.VideoSlideSpec
import com.example.util.VideoThemeStyle
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiMemoryVideoDialog(
    event: DavetimEvent,
    photos: List<MemoryItem>,
    preselectedIds: Set<String> = emptySet(),
    storyboardState: UiState<AiVideoStoryboardResult>?,
    onGenerateAiStoryboard: (selectedPhotos: List<MemoryItem>, styleHint: String) -> Unit,
    onSaveVideoToAlbum: (event: DavetimEvent, videoFile: File, title: String) -> Unit,
    onClearStoryboard: () -> Unit,
    onNotifyMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors
    val scope = rememberCoroutineScope()

    val initialSelected = remember(photos, preselectedIds) {
        val fromUser = photos.filter { it.id in preselectedIds }.map { it.id }
        if (fromUser.isNotEmpty()) fromUser.toSet()
        else GalleryIntelligenceUtils.selectDynamicVideoCandidates(photos, maxPhotos = 10).map { it.id }.toSet()
    }
    var selectedPhotoIds by remember(photos) { mutableStateOf(initialSelected) }
    val selectedPhotos = remember(photos, selectedPhotoIds) {
        photos.filter { it.id in selectedPhotoIds }
    }

    var selectedTheme by remember { mutableStateOf(VideoThemeStyle.ROMANTIC_EDITORIAL) }
    var selectedAspect by remember { mutableStateOf(VideoAspectRatioPreset.PORTRAIT_9_16) }
    var selectedMotion by remember { mutableStateOf(VideoMotionStyle.KEN_BURNS_MIX) }

    var movieTitle by remember(event.id) { mutableStateOf("${event.hostNames} • ${event.eventType} Anıları") }
    var openingSubtitle by remember(event.id) { mutableStateOf("Birlikte biriktirilen en güzel kareler") }
    var closingLine by remember(event.id) { mutableStateOf("Bu güzel günü paylaştığınız için teşekkürler") }
    var captionsByMemoryId by remember(photos) {
        mutableStateOf(Mp4MemoryVideoGenerator.buildDefaultCaptions(event, photos))
    }

    var encodingJob by remember { mutableStateOf<Job?>(null) }
    var isEncoding by remember { mutableStateOf(false) }
    var encodeProgress by remember { mutableFloatStateOf(0f) }
    var exportedResult by remember { mutableStateOf<VideoExportResult?>(null) }
    var addedToAlbum by remember { mutableStateOf(false) }

    LaunchedEffect(storyboardState) {
        if (storyboardState is UiState.Success) {
            val sb = storyboardState.data
            movieTitle = sb.movieTitle
            openingSubtitle = sb.openingSubtitle
            closingLine = sb.closingLine
            selectedTheme = VideoThemeStyle.fromKey(sb.suggestedThemeKey)
            captionsByMemoryId = captionsByMemoryId + sb.captionsByMemoryId
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            encodingJob?.cancel()
            onClearStoryboard()
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isEncoding) onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 18.dp)
                .testTag("ai_video_studio_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "dinamik anı filmi",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = GreatVibesFamily,
                                fontStyle = FontStyle.Italic,
                                fontSize = 21.sp
                            ),
                            color = extras.coralAccent
                        )
                        Text(
                            text = "AI Fotoğraftan Dinamik Video",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            if (isEncoding) {
                                encodingJob?.cancel()
                                isEncoding = false
                            } else {
                                onDismiss()
                            }
                        },
                        modifier = Modifier.testTag("ai_video_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Kapat", tint = MaterialTheme.colorScheme.onBackground)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Photo selector strip
                    EditorialCard(shape = RoundedCornerShape(20.dp)) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "1. Fotoğrafları Seç (${selectedPhotos.size}/${photos.size})",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(
                                        onClick = {
                                            selectedPhotoIds = GalleryIntelligenceUtils
                                                .selectDynamicVideoCandidates(photos, maxPhotos = 10)
                                                .map { it.id }
                                                .toSet()
                                        }
                                    ) {
                                        Text("En İyiler", color = extras.coralAccent)
                                    }
                                    TextButton(
                                        onClick = {
                                            selectedPhotoIds = if (selectedPhotoIds.size == photos.size) {
                                                photos.take(1).map { it.id }.toSet()
                                            } else {
                                                photos.take(16).map { it.id }.toSet()
                                            }
                                        }
                                    ) {
                                        Text(
                                            if (selectedPhotoIds.size == photos.size) "Azalt" else "Tümü",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 2.dp)
                            ) {
                                items(photos, key = { it.id }) { mem ->
                                    val selected = mem.id in selectedPhotoIds
                                    Box(
                                        modifier = Modifier
                                            .size(width = 82.dp, height = 98.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) extras.coralAccent else extras.cardBorder,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable {
                                                selectedPhotoIds = if (selected && selectedPhotoIds.size > 1) {
                                                    selectedPhotoIds - mem.id
                                                } else if (!selected && selectedPhotoIds.size < 16) {
                                                    selectedPhotoIds + mem.id
                                                } else {
                                                    if (!selected) onNotifyMessage("Tek seferde en fazla 16 fotoğraf seçebilirsiniz.")
                                                    selectedPhotoIds
                                                }
                                            }
                                    ) {
                                        AsyncImage(
                                            model = mem.localFileUri,
                                            contentDescription = mem.fileName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (selected) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(5.dp)
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(Color.White)
                                            ) {
                                                Icon(
                                                    Icons.Filled.CheckCircle,
                                                    contentDescription = "Seçili",
                                                    tint = extras.coralAccent,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Style, Aspect & Motion options
                    EditorialCard(shape = RoundedCornerShape(20.dp)) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "2. Görsel Tema, Oran & Hareket",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text("Tema", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                VideoThemeStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = selectedTheme == style,
                                        onClick = { selectedTheme = style },
                                        label = { Text(style.labelTr) },
                                        shape = RoundedCornerShape(999.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = extras.coralAccent,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }

                            Text("Ekran Oranı", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                VideoAspectRatioPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = selectedAspect == preset,
                                        onClick = { selectedAspect = preset },
                                        label = { Text(preset.labelTr) },
                                        shape = RoundedCornerShape(999.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = extras.coralAccent,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }

                            Text("Kamera Hareketi", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                VideoMotionStyle.entries.forEach { motion ->
                                    FilterChip(
                                        selected = selectedMotion == motion,
                                        onClick = { selectedMotion = motion },
                                        label = { Text(motion.labelTr) },
                                        shape = RoundedCornerShape(999.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = extras.coralAccent,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // 3. AI Storyboard & Captions
                    EditorialCard(shape = RoundedCornerShape(20.dp)) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "3. AI Senaryo & Altyazılar",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Açılış/kapanış başlıkları ve her kareye özel kısa altyazı",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        onGenerateAiStoryboard(
                                            selectedPhotos,
                                            "${selectedTheme.labelTr}, ${selectedAspect.labelTr}"
                                        )
                                    },
                                    enabled = selectedPhotos.isNotEmpty() && storyboardState !is UiState.Loading,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, extras.coralAccent),
                                    modifier = Modifier.testTag("ai_video_storyboard_button")
                                ) {
                                    if (storyboardState is UiState.Loading) {
                                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp, color = extras.coralAccent)
                                    } else {
                                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = extras.coralAccent, modifier = Modifier.size(15.dp))
                                    }
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("AI Yazdır", color = extras.coralDeep, maxLines = 1)
                                }
                            }

                            if (storyboardState is UiState.Error) {
                                Surface(
                                    color = extras.amberContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "${storyboardState.message} Varsayılan metinlerle video oluşturmaya devam edebilirsiniz.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extras.amberText,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = movieTitle,
                                onValueChange = { movieTitle = it },
                                label = { Text("Açılış Başlığı") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = openingSubtitle,
                                onValueChange = { openingSubtitle = it },
                                label = { Text("Açılış Alt Başlığı") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = closingLine,
                                onValueChange = { closingLine = it },
                                label = { Text("Kapanış Mesajı") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // 4. Progress or Generated Preview Player
                    if (isEncoding) {
                        EditorialCard(
                            shape = RoundedCornerShape(20.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Dinamik MP4 hazırlanıyor...",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "%${(encodeProgress * 100f).toInt().coerceIn(0, 100)}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = extras.coralAccent
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { encodeProgress.coerceIn(0f, 1f) },
                                    color = extras.coralAccent,
                                    trackColor = extras.cardBorder,
                                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                                )
                                TextButton(
                                    onClick = {
                                        encodingJob?.cancel()
                                        isEncoding = false
                                    },
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text("İptal Et", color = extras.crimsonText)
                                }
                            }
                        }
                    }

                    exportedResult?.let { result ->
                        EditorialCard(
                            shape = RoundedCornerShape(20.dp),
                            borderColor = extras.coralAccent
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Hazır Anı Videosu (${result.durationSeconds} sn)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = extras.sageText
                                    )
                                    Text(
                                        text = "${result.width}x${result.height} MP4",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                val previewAspect = (result.width.toFloat() / result.height.toFloat()).coerceIn(0.56f, 1.8f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(previewAspect)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.Black),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AndroidView(
                                        factory = { ctx ->
                                            VideoView(ctx).apply {
                                                val controller = MediaController(ctx)
                                                controller.setAnchorView(this)
                                                setMediaController(controller)
                                                tag = result.outputFile.absolutePath
                                                setVideoURI(Uri.fromFile(result.outputFile))
                                                setOnPreparedListener { mp ->
                                                    mp.isLooping = true
                                                    start()
                                                }
                                            }
                                        },
                                        update = { videoView ->
                                            val path = result.outputFile.absolutePath
                                            if (videoView.tag != path) {
                                                videoView.tag = path
                                                videoView.setVideoURI(Uri.fromFile(result.outputFile))
                                                videoView.start()
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                Mp4MemoryVideoGenerator.saveVideoToDeviceGallery(
                                                    context = context,
                                                    mp4File = result.outputFile,
                                                    displayTitle = movieTitle
                                                ).onSuccess {
                                                    onNotifyMessage("Video cihazınızın Filmler/Davetim klasörüne kaydedildi!")
                                                }.onFailure { err ->
                                                    onNotifyMessage(err.message ?: "Video cihaza kaydedilemedi.")
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(1.dp, extras.cardBorder),
                                        modifier = Modifier.weight(1f).testTag("ai_video_save_device_button")
                                    ) {
                                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Cihaza Kaydet", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            Mp4MemoryVideoGenerator.shareVideoFile(context, result.outputFile, event)
                                                .onFailure { onNotifyMessage(it.message ?: "Video paylaşılamadı.") }
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        border = BorderStroke(1.dp, extras.cardBorder),
                                        modifier = Modifier.weight(1f).testTag("ai_video_share_button")
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Paylaş", maxLines = 1)
                                    }
                                }

                                Button(
                                    onClick = {
                                        if (!addedToAlbum) {
                                            onSaveVideoToAlbum(event, result.outputFile, movieTitle)
                                            addedToAlbum = true
                                        }
                                    },
                                    enabled = !addedToAlbum,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = extras.sageText,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_video_save_album_button")
                                ) {
                                    Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (addedToAlbum) "Anı Albümüne Eklendi" else "Etkinlik Anı Albümüne Ekle")
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Bottom Generate Action Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.9.dp, extras.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    EditorialPrimaryButton(
                        onClick = {
                            if (selectedPhotos.isEmpty() || isEncoding) return@EditorialPrimaryButton
                            val slides = selectedPhotos.mapIndexed { idx, mem ->
                                VideoSlideSpec(
                                    memoryId = mem.id,
                                    localFileUri = mem.localFileUri,
                                    caption = captionsByMemoryId[mem.id].orEmpty(),
                                    motionVariant = idx
                                )
                            }
                            val config = VideoGenerationConfig(
                                event = event,
                                slides = slides,
                                openingTitle = movieTitle.trim().ifEmpty { "${event.hostNames} Anıları" },
                                openingSubtitle = openingSubtitle.trim(),
                                closingText = closingLine.trim().ifEmpty { "Teşekkürler" },
                                themeStyle = selectedTheme,
                                aspectRatio = selectedAspect,
                                motionStyle = selectedMotion
                            )
                            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                            val targetFile = File(exportDir, "davetim_video_${event.id}_${System.currentTimeMillis()}.mp4")
                            addedToAlbum = false
                            exportedResult = null
                            isEncoding = true
                            encodeProgress = 0.02f
                            encodingJob = scope.launch {
                                val res = Mp4MemoryVideoGenerator.generateDynamicMp4(
                                    context = context,
                                    config = config,
                                    outputFile = targetFile,
                                    onProgress = { encodeProgress = it }
                                )
                                isEncoding = false
                                res.onSuccess {
                                    exportedResult = it
                                    onNotifyMessage("Dinamik anı videonuz hazır!")
                                }.onFailure { err ->
                                    onNotifyMessage(err.message ?: "Video oluşturulamadı.")
                                }
                            }
                        },
                        enabled = selectedPhotos.isNotEmpty() && !isEncoding,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                            .testTag("ai_video_generate_button")
                    ) {
                        Icon(Icons.Filled.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isEncoding) "Oluşturuluyor..." else if (exportedResult != null) "Yeniden MP4 Oluştur" else "Dinamik MP4 Oluştur (${selectedPhotos.size} Fotoğraf)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
