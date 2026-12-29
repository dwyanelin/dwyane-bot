package com.dwyanelin.voiceshortcuts.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Renders the Voice Shortcuts Google 4-color Sonic Spark brand mark (Blue, Red, Yellow, Green capsules + AI spark).
 */
@Composable
fun VoiceShortcutsLogoMark(modifier: Modifier = Modifier, size: Dp = 28.dp) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val barWidth = w * 0.145f
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        // 1. Google Blue left voice capsule
        drawRoundRect(
            color = GoogleBrandColors.Blue,
            topLeft = Offset(x = w * 0.10f, y = h * 0.30f),
            size = Size(width = barWidth, height = h * 0.40f),
            cornerRadius = radius
        )

        // 2. Google Red peak vocal capsule
        drawRoundRect(
            color = GoogleBrandColors.Red,
            topLeft = Offset(x = w * 0.32f, y = h * 0.12f),
            size = Size(width = barWidth, height = h * 0.76f),
            cornerRadius = radius
        )

        // 3. Google Yellow harmonic capsule
        drawRoundRect(
            color = GoogleBrandColors.Yellow,
            topLeft = Offset(x = w * 0.54f, y = h * 0.23f),
            size = Size(width = barWidth, height = h * 0.54f),
            cornerRadius = radius
        )

        // 4. Google Green lower capsule + 4-point AI spark above
        val greenCenterX = w * 0.76f + barWidth / 2f
        drawRoundRect(
            color = GoogleBrandColors.Green,
            topLeft = Offset(x = w * 0.76f, y = h * 0.46f),
            size = Size(width = barWidth, height = h * 0.30f),
            cornerRadius = radius
        )

        val sparkCenterY = h * 0.24f
        val sparkRadius = w * 0.125f
        val waist = sparkRadius * 0.26f
        val sparkPath = Path().apply {
            moveTo(greenCenterX, sparkCenterY - sparkRadius)
            cubicTo(
                greenCenterX + waist * 0.45f,
                sparkCenterY - waist,
                greenCenterX + waist,
                sparkCenterY - waist * 0.45f,
                greenCenterX + sparkRadius,
                sparkCenterY
            )
            cubicTo(
                greenCenterX + waist,
                sparkCenterY + waist * 0.45f,
                greenCenterX + waist * 0.45f,
                sparkCenterY + waist,
                greenCenterX,
                sparkCenterY + sparkRadius
            )
            cubicTo(
                greenCenterX - waist * 0.45f,
                sparkCenterY + waist,
                greenCenterX - waist,
                sparkCenterY + waist * 0.45f,
                greenCenterX - sparkRadius,
                sparkCenterY
            )
            cubicTo(
                greenCenterX - waist,
                sparkCenterY - waist * 0.45f,
                greenCenterX - waist * 0.45f,
                sparkCenterY - waist,
                greenCenterX,
                sparkCenterY - sparkRadius
            )
            close()
        }
        drawPath(path = sparkPath, color = GoogleBrandColors.Green)
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VerifiedCredentialBanner(
    title: String,
    maskedValue: String,
    subtitle: String? = null,
    removeContentDescription: String,
    onRemove: () -> Unit
) {
    val brandColors = LocalVoiceShortcutsBrandColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = brandColors.greenContainer,
        border = BorderStroke(1.dp, brandColors.statusGreen.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 10.dp, end = 6.dp, bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = "已驗證",
                    tint = brandColors.statusGreen,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = brandColors.onGreenContainer,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    ) {
                        Text(
                            text = "已驗證",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = removeContentDescription,
                        tint = brandColors.onGreenContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = maskedValue,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = brandColors.statusGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = brandColors.onGreenContainer.copy(alpha = 0.82f)
                    )
                }
            }
        }
    }
}

@Composable
fun ConfirmDestructiveDialog(title: String, message: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(text = title, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "取消")
            }
        }
    )
}
