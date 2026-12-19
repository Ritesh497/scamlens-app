package com.example.ui.modals

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.BottomToTopReveal
import com.example.ui.components.bouncyPress
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalScamLensColors

private enum class ShareTarget(
    val id: String,
    val label: String,
    val packageName: String?,
    val brandColor: Color
) {
    WHATSAPP("whatsapp", "WhatsApp", "com.whatsapp", Color(0xFF25D366)),
    FACEBOOK("facebook", "Facebook", "com.facebook.katana", Color(0xFF1877F2)),
    INSTAGRAM("instagram", "Instagram", "com.instagram.android", Color(0xFFE1306C)),
    SNAPCHAT("snapchat", "Snapchat", "com.snapchat.android", Color(0xFFFFFC00)),
    SMS("sms", "SMS", null, Color(0xFF10B981)),
    EMAIL("email", "Email", null, Color(0xFF38BDF8)),
    SYSTEM("system", "More Apps", null, Color(0xFF8B5CF6))
}

const val SCAMLENS_APP_INVITE_TEXT =
    "आप भी ScamLens (Latest Technology • by Ritesh Technology) ऐप डाउनलोड करें और इसका उपयोग करें! संदिग्ध SMS, लिंक, कॉल, UPI और QR फ्रॉड से तुरंत सुरक्षा पाएं।"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShareAppSheet(
    onDismiss: () -> Unit,
    onShareCompleted: (String) -> Unit = {}
) {
    BackHandler { onDismiss() }
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val ext = LocalScamLensColors.current
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        BottomToTopReveal {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 26.dp)
                    .testTag("share_app_sheet"),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.shareSheetTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.shareSheetSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.subtleText
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close share sheet")
                    }
                }

                // Invite Preview Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, ext.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "निमंत्रण संदेश (Invite Message)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = SCAMLENS_APP_INVITE_TEXT,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Text(
                    text = "शेयर करने का माध्यम चुनें",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    maxItemsInEachRow = 4
                ) {
                    ShareTarget.entries.forEach { target ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(76.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    launchShareIntent(context, target)
                                    onShareCompleted(target.label)
                                }
                                .bouncyPress(0.92f)
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .testTag("share_target_${target.id}")
                        ) {
                            ShareTargetBadge(target = target)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = target.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(SCAMLENS_APP_INVITE_TEXT))
                            Toast.makeText(context, "Invite संदेश कॉपी हो गया", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .bouncyPress(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.copyInviteBtn)
                    }
                    Button(
                        onClick = {
                            launchShareIntent(context, ShareTarget.SYSTEM)
                            onShareCompleted("System Share")
                        },
                        modifier = Modifier
                            .weight(1.2f)
                            .height(48.dp)
                            .bouncyPress()
                            .testTag("share_system_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.shareAnywhereBtn, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareTargetBadge(target: ShareTarget) {
    when (target) {
        ShareTarget.WHATSAPP -> {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF25D366)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Chat,
                    contentDescription = "WhatsApp",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        ShareTarget.FACEBOOK -> {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1877F2)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "f",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        ShareTarget.INSTAGRAM -> {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFFFEDA75),
                                Color(0xFFFA7E1E),
                                Color(0xFFD62976),
                                Color(0xFF962FBF),
                                Color(0xFF4F5BD5)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(28.dp)) {
                    drawRoundRect(
                        color = Color.White,
                        cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx()),
                        style = Stroke(width = 2.4.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White,
                        radius = size.minDimension * 0.24f,
                        style = Stroke(width = 2.4.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 2.dp.toPx(),
                        center = Offset(size.width * 0.74f, size.height * 0.26f)
                    )
                }
            }
        }
        ShareTarget.SNAPCHAT -> {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(Color(0xFFFFFC00)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(28.dp)) {
                    drawCircle(
                        color = Color.White,
                        radius = size.minDimension * 0.34f,
                        center = Offset(size.width / 2f, size.height * 0.44f)
                    )
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(size.width * 0.22f, size.height * 0.45f),
                        size = Size(size.width * 0.56f, size.height * 0.36f),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                    drawCircle(
                        color = Color(0xFF111111),
                        radius = size.minDimension * 0.34f,
                        center = Offset(size.width / 2f, size.height * 0.44f),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                }
            }
        }
        ShareTarget.SMS -> {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF10B981)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Sms, contentDescription = "SMS", tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
        ShareTarget.EMAIL -> {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0284C7)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AlternateEmail, contentDescription = "Email", tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
        ShareTarget.SYSTEM -> {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF6366F1)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Share, contentDescription = "More Apps", tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
    }
}

private fun launchShareIntent(context: Context, target: ShareTarget) {
    try {
        when (target) {
            ShareTarget.SMS -> {
                val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
                    putExtra("sms_body", SCAMLENS_APP_INVITE_TEXT)
                }
                if (smsIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(smsIntent)
                } else {
                    launchSystemChooser(context, "Share ScamLens via SMS")
                }
            }
            ShareTarget.EMAIL -> {
                val emailIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
                    putExtra(Intent.EXTRA_SUBJECT, "ScamLens — Digital Scam Protection by Ritesh Technology")
                    putExtra(Intent.EXTRA_TEXT, SCAMLENS_APP_INVITE_TEXT)
                }
                if (emailIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(emailIntent)
                } else {
                    launchSystemChooser(context, "Share ScamLens via Email")
                }
            }
            ShareTarget.SYSTEM -> launchSystemChooser(context, "Share ScamLens App")
            else -> {
                val pkg = target.packageName
                val targeted = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, SCAMLENS_APP_INVITE_TEXT)
                    if (pkg != null) setPackage(pkg)
                }
                if (pkg != null && targeted.resolveActivity(context.packageManager) != null) {
                    context.startActivity(targeted)
                } else {
                    launchSystemChooser(context, "Share on ${target.label}")
                }
            }
        }
    } catch (_: Exception) {
        launchSystemChooser(context, "Share ScamLens App")
    }
}

private fun launchSystemChooser(context: Context, title: String) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "ScamLens App by Ritesh Technology")
        putExtra(Intent.EXTRA_TEXT, SCAMLENS_APP_INVITE_TEXT)
    }
    try {
        context.startActivity(Intent.createChooser(shareIntent, title))
    } catch (_: Exception) {
        Toast.makeText(context, "Invite text ready to share", Toast.LENGTH_SHORT).show()
    }
}
