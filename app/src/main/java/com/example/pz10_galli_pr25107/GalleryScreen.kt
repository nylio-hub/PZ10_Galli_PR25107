package com.example.pz10_galli_pr25107

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var mediaList by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedImage by remember { mutableStateOf<Uri?>(null) }
    var hasPermission by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var expandedKey by remember { mutableStateOf<String?>(null) }

    fun requiredPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )

        Build.VERSION.SDK_INT >= 33 -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO
        )

        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    fun checkPermission(): Boolean {
        return requiredPermissions().any { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    val reload: () -> Unit = {
        scope.launch {
            isLoading = true
            mediaList = withContext(Dispatchers.IO) { MediaRepository.loadMedia(context) }
            isLoading = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermission = checkPermission()
    }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            toast("Файл удалён")
            reload()
        }
    }

    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) toast("Фото сохранено в галерею")
        reload()
    }

    val videoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            toast("Видео сохранено в галерею")
            reload()
        }
    }

    LaunchedEffect(Unit) {
        hasPermission = checkPermission()
        if (!hasPermission) {
            permissionLauncher.launch(requiredPermissions())
        }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) reload()
    }

    DisposableEffect(lifecycleOwner, hasPermission) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && hasPermission) reload()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val filteredMedia = when (selectedTab) {
        1 -> mediaList.filter { !it.isVideo }
        2 -> mediaList.filter { it.isVideo }
        else -> mediaList
    }

    fun openItem(item: MediaEntry) {
        if (item.isVideo) {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(item.uri, "video/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                context.startActivity(intent)
            } catch (e: Exception) {
                toast("Не найдено приложение для просмотра видео")
            }
        } else {
            selectedImage = item.uri
        }
    }

    fun copyItem(item: MediaEntry) {
        scope.launch {
            val newUri = withContext(Dispatchers.IO) {
                MediaRepository.copyMedia(context, item)
            }
            if (newUri != null) {
                toast("Копия сохранена в галерею")
                reload()
            } else {
                toast("Не удалось скопировать файл")
            }
        }
    }

    fun deleteItem(item: MediaEntry) {
        val request = MediaRepository.createDeleteRequest(context, item.uri)
        if (request != null) {
            deleteLauncher.launch(request)
        } else {
            scope.launch {
                val deleted = withContext(Dispatchers.IO) {
                    MediaRepository.deleteDirectly(context, item.uri)
                }
                toast(if (deleted) "Файл удалён" else "Удаление недоступно")
                if (deleted) reload()
            }
        }
    }

    fun takePhoto() {
        val uri = MediaRepository.createImageUri(context)
        if (uri == null) {
            toast("Не удалось подготовить файл для камеры")
            return
        }
        photoLauncher.launch(uri)
    }

    fun takeVideo() {
        val uri = MediaRepository.createVideoUri(context)
        if (uri == null) {
            toast("Не удалось подготовить файл для камеры")
            return
        }
        val intent = Intent(MediaStore.ACTION_VIDEO_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, uri)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            if (intent.resolveActivity(context.packageManager) != null) {
                videoLauncher.launch(intent)
            } else {
                toast("Приложение камеры не найдено")
            }
        } catch (e: Exception) {
            toast("Не удалось запустить камеру")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(12.dp)
    ) {
        Text(
            text = "Моя галерея",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { takePhoto() }, modifier = Modifier.weight(1f)) {
                Text("Сделать фото")
            }
            Button(onClick = { takeVideo() }, modifier = Modifier.weight(1f)) {
                Text("Снять видео")
            }
        }

        Spacer(Modifier.height(10.dp))

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            listOf("Все", "Фото", "Видео").forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        when {
            !hasPermission -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Нет доступа к фотографиям и видео")
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { permissionLauncher.launch(requiredPermissions()) }) {
                        Text("Предоставить доступ")
                    }
                }
            }

            isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            filteredMedia.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Медиафайлы не найдены")
                }
            }

            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(items = filteredMedia, key = { it.key }) { item ->
                        MediaThumbnail(
                            entry = item,
                            expanded = expandedKey == item.key,
                            onExpandChange = {
                                expandedKey = if (expandedKey == item.key) null else item.key
                            },
                            onDismissMenu = { expandedKey = null },
                            onClick = { openItem(item) },
                            onOpen = {
                                expandedKey = null
                                openItem(item)
                            },
                            onCopy = {
                                expandedKey = null
                                copyItem(item)
                            },
                            onDelete = {
                                expandedKey = null
                                deleteItem(item)
                            }
                        )
                    }
                }
            }
        }
    }

    selectedImage?.let { uri ->
        FullImageDialog(uri = uri, onDismiss = { selectedImage = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediaThumbnail(
    entry: MediaEntry,
    expanded: Boolean,
    onExpandChange: () -> Unit,
    onDismissMenu: () -> Unit,
    onClick: () -> Unit,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        val thumbnail = entry.thumbnail
        if (thumbnail != null) {
            Image(
                bitmap = thumbnail.asImageBitmap(),
                contentDescription = entry.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(if (entry.isVideo) "🎬" else "🖼", fontSize = 30.sp)
            }
        }

        if (entry.isVideo) {
            Text(
                text = "▶",
                fontSize = 22.sp,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x99000000))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }

        Box(modifier = Modifier.align(Alignment.TopEnd)) {
            IconButton(onClick = onExpandChange, modifier = Modifier.size(30.dp)) {
                Text(
                    text = "⋮",
                    color = Color.White,
                    fontSize = 20.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xAA4A148C))
                        .padding(horizontal = 7.dp)
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = onDismissMenu) {
                DropdownMenuItem(
                    text = { Text(if (entry.isVideo) "Воспроизвести" else "Открыть") },
                    onClick = onOpen
                )
                DropdownMenuItem(
                    text = { Text("Копировать") },
                    onClick = onCopy
                )
                DropdownMenuItem(
                    text = { Text("Удалить") },
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
private fun FullImageDialog(uri: Uri, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var bitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(uri) {
        bitmap = withContext(Dispatchers.IO) {
            MediaRepository.loadFullBitmap(context, uri, 1600)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp),
                contentAlignment = Alignment.Center
            ) {
                val image = bitmap
                if (image != null) {
                    Image(
                        bitmap = image.asImageBitmap(),
                        contentDescription = "Фото",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    CircularProgressIndicator()
                }
            }
        }
    )
}
