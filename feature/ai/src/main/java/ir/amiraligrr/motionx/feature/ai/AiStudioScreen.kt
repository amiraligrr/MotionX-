package ir.amiraligrr.motionx.feature.ai

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.amiraligrr.motionx.core.designsystem.components.MotionXChip
import ir.amiraligrr.motionx.core.designsystem.components.MotionXBackdrop
import ir.amiraligrr.motionx.core.designsystem.components.MotionXPrimaryButton
import ir.amiraligrr.motionx.core.designsystem.components.PremiumBadge
import ir.amiraligrr.motionx.core.designsystem.components.SectionHeader

private data class AiToolCard(
    val tool: AiTool,
    val titleRes: Int,
    val descriptionRes: Int,
    val icon: ImageVector,
    val accent: Color,
)

@Composable
fun AiStudioRoute(viewModel: AiStudioViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingTool by remember { mutableStateOf<AiTool?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        val tool = pendingTool
        if (uri != null && tool != null) viewModel.run(tool, uri)
        pendingTool = null
    }

    val tools = listOf(
        AiToolCard(
            AiTool.ENHANCE,
            R.string.ai_enhance_title,
            R.string.ai_enhance_desc,
            Icons.Rounded.AutoFixHigh,
            MaterialTheme.colorScheme.primary,
        ),
        AiToolCard(
            AiTool.BACKGROUND_REMOVAL,
            R.string.ai_bg_title,
            R.string.ai_bg_desc,
            Icons.Rounded.ContentCut,
            MaterialTheme.colorScheme.secondary,
        ),
        AiToolCard(
            AiTool.REFRAME,
            R.string.ai_reframe_title,
            R.string.ai_reframe_desc,
            Icons.Rounded.Face,
            MaterialTheme.colorScheme.tertiary,
        ),
    )

    MotionXBackdrop(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.ai_title), style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.width(6.dp))
                        PremiumBadge(label = stringResource(R.string.ai_privacy_badge))
                    }
                    Text(
                        stringResource(R.string.ai_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.07f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.ai_privacy_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            SectionHeader(title = stringResource(R.string.ai_tools), modifier = Modifier.padding(top = 6.dp))
        }
        items(tools.size) { index ->
            val tool = tools[index]
            AiToolTile(
                tool = tool,
                enabled = !state.processing,
                onClick = {
                    pendingTool = tool.tool
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            )
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(stringResource(R.string.ai_result), style = MaterialTheme.typography.titleSmall)
                    if (state.processing) {
                        Row(
                            modifier = Modifier.padding(vertical = 24.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.ai_processing), style = MaterialTheme.typography.bodySmall)
                        }
                    } else if (state.result != null) {
                        ResultPreview(
                            bitmap = state.result!!,
                            transparent = state.activeTool == AiTool.BACKGROUND_REMOVAL,
                            savedUri = state.savedUri,
                            onShare = { state.savedUri?.let { shareImage(context, it) } },
                            onOpen = { state.savedUri?.let { openImage(context, it) } },
                            onAgain = viewModel::reset,
                        )
                    } else if (state.error != null) {
                        Text(stringResource(R.string.ai_error), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                        Text(state.error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        MotionXChip(text = stringResource(R.string.ai_close), onClick = viewModel::clearError)
                    } else {
                        Text(
                            stringResource(R.string.ai_engine_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
                }
            }
        }
        item {
            Text(
                stringResource(R.string.ai_save_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
    }
}

@Composable
private fun AiToolTile(tool: AiToolCard, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tool.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(tool.icon, contentDescription = null, tint = tool.accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(tool.titleRes), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(tool.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Rounded.ImageSearch, contentDescription = stringResource(R.string.ai_choose_image), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ResultPreview(
    bitmap: Bitmap,
    transparent: Boolean,
    savedUri: Uri?,
    onShare: () -> Unit,
    onOpen: () -> Unit,
    onAgain: () -> Unit,
) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(if (transparent) Color(0xFF2A2D35) else Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            if (transparent) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cell = 18.dp.toPx()
                    var row = 0
                    var x = 0f
                    while (x < size.width) {
                        var y = 0f
                        var col = row
                        while (y < size.height) {
                            if (col % 2 == 0) {
                                drawRect(Color(0xFF343943), Offset(x, y), androidx.compose.ui.geometry.Size(cell, cell))
                            }
                            y += cell
                            col++
                        }
                        x += cell
                        row++
                    }
                }
            }
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.ai_result),
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(8.dp))
        if (savedUri != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary))
                Spacer(Modifier.width(5.dp))
                Text(stringResource(R.string.ai_saved), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MotionXChip(text = stringResource(R.string.ai_open), leadingIcon = Icons.Rounded.OpenInNew, onClick = onOpen)
                MotionXChip(text = stringResource(R.string.ai_share), leadingIcon = Icons.Rounded.Share, onClick = onShare)
                MotionXChip(text = stringResource(R.string.ai_again), onClick = onAgain)
            }
        }
    }
}

private fun shareImage(context: Context, uri: Uri) {
    runCatching {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("image/*")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.ai_share_chooser)))
    }
}

private fun openImage(context: Context, uri: Uri) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "image/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }
}
