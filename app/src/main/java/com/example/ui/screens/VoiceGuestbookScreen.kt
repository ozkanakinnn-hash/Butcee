package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.DavetimEvent
import com.example.data.model.UiState
import com.example.data.model.VoiceMemory
import com.example.ui.components.EditorialCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.DavetimThemeExtras
import com.example.ui.theme.GreatVibesFamily
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.categoryAtmosphereFor
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceGuestbookScreen(
    event: DavetimEvent?,
    voiceNotesState: UiState<List<VoiceMemory>>,
    onBack: () -> Unit,
    onSaveVoiceNote: (eventId: String, guestName: String, noteText: String?, localPath: String, durationSeconds: Long) -> Unit,
    onDeleteVoiceNote: (eventId: String, noteId: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val extras = DavetimThemeExtras.colors
    val atmosphere = remember(event?.eventType, extras.isDark) {
        categoryAtmosphereFor(event?.eventType, extras.isDark)
    }
    val notes = (voiceNotesState as? UiState.Success)?.data.orEmpty()

    var guestName by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableLongStateOf(0L) }
    var currentFilePath by remember { mutableStateOf<String?>(null) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }

    var playingId by remember { mutableStateOf<String?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        focusedBorderColor = extras.coralAccent,
        unfocusedBorderColor = extras.cardBorder,
        focusedLabelColor = extras.coralDeep,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        cursorColor = extras.coralAccent
    )

    fun startRecording() {
        if (event == null) return
        try {
            val dir = File(context.filesDir, "voice/${event.id}").apply { mkdirs() }
            val outFile = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            currentFilePath = outFile.absolutePath
            elapsedSec = 0L
            isRecording = true
        } catch (e: Exception) {
            onShowMessage("Mikrofon kaydı başlatılamadı: ${e.localizedMessage}")
        }
    }

    fun stopAndSaveRecording() {
        val path = currentFilePath
        try {
            recorder?.stop()
            recorder?.release()
        } catch (_: Exception) {
        } finally {
            recorder = null
            isRecording = false
        }
        if (event != null && !path.isNullOrBlank() && File(path).exists()) {
            onSaveVoiceNote(
                event.id,
                guestName.ifBlank { "Misafir" },
                noteText.ifBlank { null },
                path,
                elapsedSec.coerceAtLeast(1L)
            )
            guestName = ""
            noteText = ""
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRecording()
        else onShowMessage("Sesli mesaj kaydetmek için mikrofon izni gereklidir.")
    }

    LaunchedEffect(isRecording) {
        while (isRecording) {
            delay(1000L)
            elapsedSec++
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                recorder?.release()
                player?.release()
            } catch (_: Exception) {
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Sesli Anı Defteri",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (event != null) {
                            Text(
                                text = "${event.title} • ${atmosphere.moodLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = atmosphere.primaryAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Geri",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { padding ->
        if (event == null) {
            Box(Modifier.fillMaxSize().padding(padding).padding(20.dp), contentAlignment = Alignment.Center) {
                EmptyStateCard(Icons.Filled.Mic, "Aktif Organizasyon Yok", "Önce bir organizasyon oluşturun.")
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                EditorialCard(shape = RoundedCornerShape(24.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "sesli hatıra",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = GreatVibesFamily,
                                fontSize = 22.sp
                            ),
                            color = extras.coralAccent
                        )
                        Text(
                            text = "Çifte / Organizatöre Sesli Anı Bırak",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = guestName,
                            onValueChange = { guestName = it },
                            label = { Text("Adınız") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            label = { Text("Kısa Not (Opsiyonel)") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (isRecording) {
                                    stopAndSaveRecording()
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) startRecording()
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRecording) extras.crimsonText else extras.coralAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("voice_record_button")
                        ) {
                            Icon(
                                imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isRecording) "Kaydı Durdur ve Kaydet (${elapsedSec} sn)" else "Sesli Mesaj Kaydet")
                        }
                    }
                }
            }

            if (notes.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Mic,
                        title = "Henüz Sesli Anı Yok",
                        subtitle = "Misafirlerinizin tebrik ve dilek ses kayıtları burada toplanır."
                    )
                }
            } else {
                items(notes, key = { it.id }) { note ->
                    val isPlaying = playingId == note.id
                    EditorialCard(shape = RoundedCornerShape(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (isPlaying) {
                                        player?.stop()
                                        player?.release()
                                        player = null
                                        playingId = null
                                    } else {
                                        try {
                                            player?.release()
                                            val mp = MediaPlayer().apply {
                                                setDataSource(note.localAudioPath)
                                                prepare()
                                                setOnCompletionListener {
                                                    playingId = null
                                                }
                                                start()
                                            }
                                            player = mp
                                            playingId = note.id
                                        } catch (_: Exception) {
                                            onShowMessage("Ses dosyası cihazda oynatılamadı.")
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(extras.blushAccent.copy(alpha = 0.35f))
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Durdur" else "Oynat",
                                    tint = extras.coralAccent
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = note.guestName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = PlayfairDisplayFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (!note.noteText.isNullOrBlank()) {
                                    Text(
                                        text = note.noteText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${note.durationSeconds} saniye",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = extras.coralAccent
                                )
                            }
                            IconButton(onClick = { onDeleteVoiceNote(event.id, note.id) }) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Sil", tint = extras.crimsonText)
                            }
                        }
                    }
                }
            }
        }
    }
}
