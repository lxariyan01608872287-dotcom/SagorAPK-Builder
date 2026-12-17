package com.rajiya.ai.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.widget.Toast
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.rajiya.ai.data.PdfExporter
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rajiya.ai.audio.ChatTtsManager
import com.rajiya.ai.data.ChatMessage
import com.rajiya.ai.data.ImageUtils
import com.rajiya.ai.state.RajiyaUiState
import com.rajiya.ai.ui.components.BackdropTheme
import com.rajiya.ai.ui.components.JarvisBackdrop
import com.rajiya.ai.ui.components.premierGlow
import com.rajiya.ai.ui.components.premierGlowCircle
import com.rajiya.ai.ui.components.MarkdownMessageView
import com.rajiya.ai.ui.theme.AmberAlert
import com.rajiya.ai.ui.theme.ArcCyan
import com.rajiya.ai.ui.theme.EmeraldReady
import com.rajiya.ai.ui.theme.HudBorder
import com.rajiya.ai.ui.theme.HudSurface
import com.rajiya.ai.ui.theme.InkPrimary
import com.rajiya.ai.ui.theme.InkSecondary
import com.rajiya.ai.ui.theme.ReactorBlue
import com.rajiya.ai.ui.theme.VoidBlack

@Composable
fun ChatScreen(
    uiState: RajiyaUiState,
    onSendMessage: (String, Uri?, Bitmap?) -> Unit,
    onRetryMessage: (String, String) -> Unit,
    onToggleWebSearch: () -> Unit,
    onClearChat: () -> Unit,
    onConsumeSharedUri: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenAppPreview: (String, String) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var copiedMessageId by remember { mutableStateOf<String?>(null) }
    var savedImageMessageId by remember { mutableStateOf<String?>(null) }
    var savedVideoMessageId by remember { mutableStateOf<String?>(null) }
    var speakingMessageId by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    val ttsManager = remember(context) {
        ChatTtsManager(context) { activeId ->
            speakingMessageId = activeId
        }
    }

    DisposableEffect(ttsManager) {
        onDispose {
            ttsManager.release()
        }
    }

    val voiceInputLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
            }
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            capturedBitmap = null
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            capturedBitmap = bitmap
            selectedImageUri = null
        }
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            capturedBitmap = null
        }
    }

    LaunchedEffect(uiState.chatMessages.size, uiState.isChatLoading) {
        val total = uiState.chatMessages.size + if (uiState.isChatLoading) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    LaunchedEffect(uiState.pendingSharedUri) {
        val shared = uiState.pendingSharedUri
        if (shared != null) {
            selectedImageUri = shared
            capturedBitmap = null
            onConsumeSharedUri()
        }
    }

    val isAttachedVideo = selectedImageUri?.let {
        context.contentResolver.getType(it)?.startsWith("video/") == true
    } == true
    val isAttachedDoc = selectedImageUri?.let {
        val t = context.contentResolver.getType(it).orEmpty()
        t == "application/pdf" || t.startsWith("text/")
    } == true
    val hasAttachedImage = selectedImageUri != null || capturedBitmap != null
    val canSend = (inputText.isNotBlank() || hasAttachedImage) && !uiState.isChatLoading

    JarvisBackdrop(theme = BackdropTheme.OCEAN_NEON) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // Top Chat Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        ttsManager.stop()
                        onBack()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = ArcCyan
                        )
                    }
                    Column {
                        Text(
                            text = "SAGOR CHAT",
                            style = MaterialTheme.typography.titleMedium,
                            color = ArcCyan
                        )
                        Text(
                            text = uiState.selectedModel,
                            fontSize = 11.sp,
                            color = InkSecondary
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (uiState.isWebSearchEnabled) {
                            EmeraldReady.copy(alpha = 0.16f)
                        } else {
                            HudSurface.copy(alpha = 0.8f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (uiState.isWebSearchEnabled) EmeraldReady.copy(alpha = 0.7f) else HudBorder
                        ),
                        modifier = Modifier
                            .premierGlow(if (uiState.isWebSearchEnabled) EmeraldReady else ArcCyan, cornerRadius = 50.dp)
                            .clickable(onClick = onToggleWebSearch)
                    ) {
                        Text(
                            text = if (uiState.isWebSearchEnabled) "Web ON" else "Web OFF",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (uiState.isWebSearchEnabled) EmeraldReady else InkSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }

                    IconButton(onClick = {
                        showSearchBar = !showSearchBar
                        if (!showSearchBar) searchQuery = ""
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search Chat",
                            tint = if (showSearchBar) EmeraldReady else ArcCyan
                        )
                    }
                    IconButton(onClick = {
                        if (uiState.chatMessages.isNotEmpty()) {
                            val transcript = uiState.chatMessages.joinToString("\n\n") { m ->
                                val sender = if (m.isUser) "You" else "SAGOR AI"
                                "$sender: ${m.text}"
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, transcript)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Export SAGOR Chat"))
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Export Chat",
                            tint = InkSecondary
                        )
                    }
                    IconButton(onClick = {
                        ttsManager.stop()
                        onClearChat()
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Clear Chat",
                            tint = InkSecondary
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Settings",
                            tint = ArcCyan
                        )
                    }
                }
            }

            if (showSearchBar) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    placeholder = { Text("মেসেজ খুঁজুন...", fontSize = 12.sp, color = InkSecondary) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ArcCyan,
                        unfocusedBorderColor = HudBorder,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary
                    )
                )
            }
            if (uiState.lastExecutedAction.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldReady.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, EmeraldReady.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "⚡ ${uiState.lastExecutedAction}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldReady,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            if (uiState.savedApiKey.isBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable(onClick = onOpenSettings),
                    shape = RoundedCornerShape(14.dp),
                    color = HudSurface.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, Color(0xFFFFB74D).copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "Gemini API key not configured. Tap here to open Settings & add your key.",
                        fontSize = 12.sp,
                        color = Color(0xFFFFB74D),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Messages Area
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (uiState.chatMessages.isEmpty() && !uiState.isChatLoading) {
                    item {
                        EmptyChatWelcome(
                            onQuickPrompt = { prompt ->
                                if (uiState.savedApiKey.isNotBlank()) {
                                    onSendMessage(prompt, null, null)
                                } else {
                                    inputText = prompt
                                }
                            }
                        )
                    }
                }

                val displayedMessages = if (searchQuery.isBlank()) {
                    uiState.chatMessages
                } else {
                    uiState.chatMessages.filter { it.text.contains(searchQuery.trim(), ignoreCase = true) }
                }
                items(displayedMessages, key = { it.id }) { msg ->
                    ChatBubble(
                        message = msg,
                        isCopied = copiedMessageId == msg.id,
                        isImageSaved = savedImageMessageId == msg.id,
                        isVideoSaved = savedVideoMessageId == msg.id,
                        isSpeaking = speakingMessageId == msg.id,
                        onCopy = {
                            clipboard.setText(AnnotatedString(msg.text))
                            copiedMessageId = msg.id
                        },
                        onSaveImage = {
                            msg.imagePath?.let { path ->
                                if (ImageUtils.saveImageToGallery(context, path)) {
                                    savedImageMessageId = msg.id
                                }
                            }
                        },
                        onPlayVideo = {
                            msg.videoPath?.let { path ->
                                val uri = ImageUtils.saveVideoToGallery(context, path)
                                if (uri != null) {
                                    savedVideoMessageId = msg.id
                                    val playIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, "video/mp4")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(playIntent) }
                                }
                            }
                        },
                        onSaveVideo = {
                            msg.videoPath?.let { path ->
                                if (ImageUtils.saveVideoToGallery(context, path) != null) {
                                    savedVideoMessageId = msg.id
                                }
                            }
                        },
                        onCopyCode = { code ->
                            clipboard.setText(AnnotatedString(code))
                        },
                        onToggleSpeak = {
                            if (speakingMessageId == msg.id) {
                                ttsManager.stop()
                            } else {
                                ttsManager.speak(msg.id, msg.text)
                            }
                        },
                        onRetry = {
                            msg.failedPrompt?.let { onRetryMessage(msg.id, it) }
                        },
                        onOpenAppPreview = onOpenAppPreview,
                        onOpenUrl = { url ->
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        }
                    )
                }

                if (uiState.isChatLoading) {
                    item(key = "typing_indicator") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = HudSurface,
                                border = BorderStroke(1.dp, HudBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = ArcCyan
                                    )
                                    Text("SAGOR is thinking...", fontSize = 12.sp, color = InkSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // Attached Image Preview Strip
            if (hasAttachedImage) {
                val previewBmp = remember(selectedImageUri, capturedBitmap, isAttachedVideo, isAttachedDoc) {
                    if (isAttachedVideo || isAttachedDoc) null
                    else capturedBitmap ?: selectedImageUri?.let { uri ->
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.use {
                                BitmapFactory.decodeStream(it)
                            }
                        }.getOrNull()
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HudSurface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (previewBmp != null) {
                                    Image(
                                        bitmap = previewBmp.asImageBitmap(),
                                        contentDescription = "Selected image",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                }
                                Text(
                                    text = if (isAttachedVideo) "🎬 Video ready • Describe how to edit it" else "Image ready • Tap an edit or ask",
                                    fontSize = 12.sp,
                                    color = ArcCyan
                                )
                            }
                            IconButton(
                                onClick = {
                                    selectedImageUri = null
                                    capturedBitmap = null
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Remove image",
                                    tint = InkSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        val editPresets = listOf(
                            "✨ অটো এডিট" to "এটা সুন্দর করে এডিট করে দাও",
                            "🌿 পার্ক লুক" to "ছবিটি সুন্দর গোল্ডেন আওয়ার পার্কের ব্যাকগ্রাউন্ডে এডিট করে দাও",
                            "🎨 3D কার্টুন" to "এই ছবিটি সুন্দর 3D Pixar কার্টুন স্টাইলে এডিট করে দাও",
                            "👔 স্টাইলিশ পোশাক" to "পোশাক পরিবর্তন করে স্টাইলিশ জ্যাকেট পরিয়ে সুন্দর করে এডিট করে দাও",
                            "🧹 ব্যাকগ্রাউন্ড ব্লার" to "ব্যাকগ্রাউন্ড সুন্দর স্টুডিও ব্লার করে এবং আলো ঠিক করে এডিট করে দাও"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            editPresets.forEach { (label, editPrompt) ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = VoidBlack.copy(alpha = 0.72f),
                                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.5f)),
                                    modifier = Modifier.clickable(enabled = !uiState.isChatLoading) {
                                        val uri = selectedImageUri
                                        val bmp = capturedBitmap
                                        inputText = ""
                                        selectedImageUri = null
                                        capturedBitmap = null
                                        onSendMessage(editPrompt, uri, bmp)
                                    }
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        color = InkPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Input Bar
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = HudSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Camera Button
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(VoidBlack.copy(alpha = 0.7f))
                            .border(1.dp, ArcCyan.copy(alpha = 0.45f), CircleShape)
                            .clickable {
                                runCatching { cameraLauncher.launch(null) }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        CameraCanvasIcon()
                    }

                    // Gallery Button
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(VoidBlack.copy(alpha = 0.7f))
                            .border(1.dp, ArcCyan.copy(alpha = 0.45f), CircleShape)
                            .clickable {
                                runCatching {
                                    galleryPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        GalleryCanvasIcon()
                    }

                    // PDF / Document Button
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(VoidBlack.copy(alpha = 0.7f))
                            .border(1.dp, ArcCyan.copy(alpha = 0.45f), CircleShape)
                            .clickable {
                                runCatching {
                                    docPickerLauncher.launch(
                                        arrayOf("application/pdf", "text/plain", "text/csv", "text/markdown")
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "PDF",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = ArcCyan
                        )
                    }

                    // Mic-to-Text Button
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(VoidBlack.copy(alpha = 0.7f))
                            .border(1.dp, ArcCyan.copy(alpha = 0.45f), CircleShape)
                            .clickable {
                                runCatching {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(
                                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                        )
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to SAGOR...")
                                    }
                                    voiceInputLauncher.launch(intent)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        MicCanvasIcon()
                    }

                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text("Ask SAGOR...", fontSize = 13.sp, color = InkSecondary)
                        },
                        maxLines = 4,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ArcCyan,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = InkPrimary,
                            unfocusedTextColor = InkPrimary,
                            focusedContainerColor = VoidBlack.copy(alpha = 0.65f),
                            unfocusedContainerColor = VoidBlack.copy(alpha = 0.65f)
                        )
                    )

                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .premierGlowCircle(ArcCyan, enabled = canSend)
                            .clip(CircleShape)
                            .background(
                                if (canSend) {
                                    Brush.linearGradient(listOf(ArcCyan, ReactorBlue))
                                } else {
                                    Brush.linearGradient(listOf(HudBorder, HudBorder))
                                }
                            )
                            .clickable(enabled = canSend) {
                                val text = inputText
                                val uri = selectedImageUri
                                val bmp = capturedBitmap
                                inputText = ""
                                selectedImageUri = null
                                capturedBitmap = null
                                onSendMessage(text, uri, bmp)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = if (canSend) VoidBlack else InkSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChatWelcome(onQuickPrompt: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 30.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "SAGOR AI READY",
            style = MaterialTheme.typography.titleMedium,
            color = ArcCyan
        )
        Text(
            text = "Ask anything in Bangla, English, or Banglish—attach a photo, check live internet info, or run phone commands.",
            style = MaterialTheme.typography.bodyMedium,
            color = InkSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        listOf(
            "আজকের ঢাকার আবহাওয়া ও ডলারের রেট কত?",
            "হ্যালো রাজিয়া, কেমন আছো?",
            "একটি সুন্দর 3D কার্টুন বিড়ালের ছবি বানাও",
            "ফ্ল্যাশলাইট অন করো বা YouTube খোলো"
        ).forEach { prompt ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = HudSurface.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onQuickPrompt(prompt) }
            ) {
                Text(
                    text = prompt,
                    fontSize = 12.sp,
                    color = InkPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    isCopied: Boolean,
    isImageSaved: Boolean,
    isVideoSaved: Boolean,
    isSpeaking: Boolean,
    onCopy: () -> Unit,
    onSaveImage: () -> Unit,
    onPlayVideo: () -> Unit,
    onSaveVideo: () -> Unit,
    onCopyCode: (String) -> Unit,
    onToggleSpeak: () -> Unit,
    onRetry: () -> Unit,
    onOpenAppPreview: (String, String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        val bubbleShape = RoundedCornerShape(
            topStart = 18.dp,
            topEnd = 18.dp,
            bottomStart = if (message.isUser) 18.dp else 4.dp,
            bottomEnd = if (message.isUser) 4.dp else 18.dp
        )

        val bgBrush = when {
            message.isUser -> Brush.linearGradient(listOf(ArcCyan, ReactorBlue))
            message.isError -> Brush.linearGradient(listOf(Color(0xFF3A1218), Color(0xFF280D12)))
            else -> Brush.linearGradient(listOf(HudSurface, HudSurface))
        }

        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(bubbleShape)
                .background(bgBrush)
                .border(
                    width = 1.dp,
                    color = when {
                        message.isUser -> Color.Transparent
                        message.isError -> Color(0xFFFF6E6E).copy(alpha = 0.55f)
                        else -> HudBorder
                    },
                    shape = bubbleShape
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (!message.imagePath.isNullOrBlank()) {
                val msgBmp = remember(message.imagePath) {
                    runCatching { BitmapFactory.decodeFile(message.imagePath) }.getOrNull()
                }
                if (msgBmp != null) {
                    Image(
                        bitmap = msgBmp.asImageBitmap(),
                        contentDescription = "Attached image",
                        contentScale = if (message.isUser) ContentScale.Crop else ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (message.isUser) Modifier.height(150.dp)
                                else Modifier.heightIn(max = 320.dp)
                            )
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }


            if (!message.videoPath.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VoidBlack.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onPlayVideo)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🎬 AI Video Ready (MP4)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = ArcCyan
                            )
                            Text(
                                text = "Tap to play video",
                                fontSize = 11.sp,
                                color = InkSecondary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ArcCyan
                        ) {
                            Text(
                                text = "▶ Play",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = VoidBlack,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            if (!message.isUser && !message.isError) {
                MarkdownMessageView(
                    text = message.text,
                    textColor = InkPrimary,
                    onCopyCode = onCopyCode
                )
            } else {
                Text(
                    text = message.text,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = if (message.isUser) VoidBlack else Color(0xFFFFB4B4),
                    fontWeight = if (message.isUser) FontWeight.Medium else FontWeight.Normal
                )
            }

            if (!message.appHtmlPath.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0A2436),
                    border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(ArcCyan, EmeraldReady))),
                    modifier = Modifier
                        .fillMaxWidth()
                        .premierGlow(ArcCyan, cornerRadius = 12.dp)
                        .clickable {
                            onOpenAppPreview(message.appHtmlPath, message.appTitle ?: "SAGOR App")
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🚀 ${message.appTitle ?: "App / Platform Ready"}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = ArcCyan
                            )
                            Text(
                                text = "Tap to launch live interactive preview",
                                fontSize = 11.sp,
                                color = EmeraldReady
                            )
                        }
                        Text(
                            text = "▶ Open",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = EmeraldReady
                        )
                    }
                }
            }

            if (message.sources.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Sources:",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = ArcCyan
                    )
                    message.sources.forEach { src ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = VoidBlack.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenUrl(src.url) }
                        ) {
                            Text(
                                text = "↗ ${src.title}",
                                fontSize = 11.sp,
                                color = ArcCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message.timestamp,
                    fontSize = 10.sp,
                    color = if (message.isUser) VoidBlack.copy(alpha = 0.65f) else InkSecondary
                )

    
            if (!message.videoPath.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = VoidBlack.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onPlayVideo)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🎬 AI Video Ready (MP4)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = ArcCyan
                            )
                            Text(
                                text = "Tap to play video",
                                fontSize = 11.sp,
                                color = InkSecondary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ArcCyan
                        ) {
                            Text(
                                text = "▶ Play",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = VoidBlack,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            if (!message.isUser && !message.isError) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!message.imagePath.isNullOrBlank()) {
                            Text(
                                text = if (isImageSaved) "Saved" else "Save",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isImageSaved) EmeraldReady else ArcCyan,
                                modifier = Modifier.clickable(onClick = onSaveImage)
                            )
                        }
                        if (!message.videoPath.isNullOrBlank()) {
                            Text(
                                text = if (isVideoSaved) "Saved" else "Save Video",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isVideoSaved) EmeraldReady else ArcCyan,
                                modifier = Modifier.clickable(onClick = onSaveVideo)
                            )
                        }
                        Text(
                            text = if (isSpeaking) "Stop" else "Speak",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSpeaking) AmberAlert else ArcCyan,
                            modifier = Modifier.clickable(onClick = onToggleSpeak)
                        )
                        Text(
                            text = if (isCopied) "Copied" else "Copy",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isCopied) EmeraldReady else ArcCyan,
                            modifier = Modifier.clickable(onClick = onCopy)
                        )
                        val bubbleCtx = LocalContext.current
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = ArcCyan.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .premierGlow(ArcCyan, cornerRadius = 50.dp)
                                .clickable {
                                    val (_, statusMsg) = PdfExporter.saveToDownloads(bubbleCtx, message.text)
                                    Toast.makeText(bubbleCtx, statusMsg, Toast.LENGTH_SHORT).show()
                                }
                        ) {
                            Text(
                                text = "📄 PDF",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = ArcCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = EmeraldReady.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, EmeraldReady.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .premierGlow(EmeraldReady, cornerRadius = 50.dp)
                                .clickable {
                                    PdfExporter.shareAsPdf(bubbleCtx, message.text)
                                }
                        ) {
                            Text(
                                text = "↗ Share",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldReady,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                if (message.isError && message.failedPrompt != null) {
                    TextButton(onClick = onRetry) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Retry",
                            tint = ArcCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Retry", fontSize = 11.sp, color = ArcCyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun MicCanvasIcon() {
    Canvas(modifier = Modifier.size(17.dp)) {
        val cx = size.width / 2f
        drawRoundRect(
            color = ArcCyan,
            topLeft = Offset(cx - 3.2f, 1.5f),
            size = Size(6.4f, size.height * 0.52f),
            cornerRadius = CornerRadius(3.2f, 3.2f)
        )
        drawArc(
            color = ArcCyan,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - 6f, size.height * 0.28f),
            size = Size(12f, size.height * 0.48f),
            style = Stroke(width = 2f)
        )
        drawLine(
            color = ArcCyan,
            start = Offset(cx, size.height * 0.76f),
            end = Offset(cx, size.height - 1.5f),
            strokeWidth = 2f
        )
    }
}

@Composable
private fun CameraCanvasIcon() {
    Canvas(modifier = Modifier.size(17.dp)) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = ArcCyan,
            topLeft = Offset(1.5f, h * 0.26f),
            size = Size(w - 3f, h * 0.62f),
            cornerRadius = CornerRadius(3.5f, 3.5f),
            style = Stroke(width = 2f)
        )
        drawRoundRect(
            color = ArcCyan,
            topLeft = Offset(w * 0.34f, h * 0.14f),
            size = Size(w * 0.32f, h * 0.14f),
            cornerRadius = CornerRadius(2f, 2f)
        )
        drawCircle(
            color = ArcCyan,
            radius = w * 0.17f,
            center = Offset(w / 2f, h * 0.57f),
            style = Stroke(width = 2f)
        )
    }
}

@Composable
private fun GalleryCanvasIcon() {
    Canvas(modifier = Modifier.size(17.dp)) {
        val w = size.width
        val h = size.height
        drawRoundRect(
            color = ArcCyan,
            topLeft = Offset(1.5f, 2f),
            size = Size(w - 3f, h - 4f),
            cornerRadius = CornerRadius(3.5f, 3.5f),
            style = Stroke(width = 2f)
        )
        drawCircle(
            color = ArcCyan,
            radius = w * 0.11f,
            center = Offset(w * 0.34f, h * 0.35f)
        )
        drawLine(
            color = ArcCyan,
            start = Offset(3f, h * 0.78f),
            end = Offset(w * 0.45f, h * 0.52f),
            strokeWidth = 2f
        )
        drawLine(
            color = ArcCyan,
            start = Offset(w * 0.45f, h * 0.52f),
            end = Offset(w * 0.65f, h * 0.68f),
            strokeWidth = 2f
        )
        drawLine(
            color = ArcCyan,
            start = Offset(w * 0.65f, h * 0.68f),
            end = Offset(w - 3f, h * 0.46f),
            strokeWidth = 2f
        )
    }
}
