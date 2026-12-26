package com.muhammadamin.craft.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun TactileButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    loadingText: String = "Memproses...",
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    icon: (@Composable () -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isLoading) 0.975f else 1f,
        animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
        label = "btnPressScale"
    )

    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = contentColor
            )
            Spacer(Modifier.width(8.dp))
            Text(text = loadingText, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        } else {
            if (icon != null) {
                icon()
                Spacer(Modifier.width(8.dp))
            }
            Text(text = text, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun AnimatedCraftLogo(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "logoAnim")
    val shift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "blockSwap"
    )

    Canvas(modifier = modifier.size(88.dp)) {
        val gap = 6.dp.toPx()
        val halfW = (size.width - gap) / 2f
        val halfH = (size.height - gap) / 2f
        val r = CornerRadius(10.dp.toPx(), 10.dp.toPx())

        val leftX = shift * (halfW + gap)
        val rightX = (1f - shift) * (halfW + gap)

        drawRoundRect(
            color = Color(0xFF2563EB),
            topLeft = Offset(leftX, 0f),
            size = Size(halfW, halfH),
            cornerRadius = r
        )
        drawRoundRect(
            color = Color(0xFF14B8A6),
            topLeft = Offset(rightX, 0f),
            size = Size(halfW, halfH),
            cornerRadius = r
        )
        drawRoundRect(
            color = Color(0xFFEA580C),
            topLeft = Offset(0f, halfH + gap),
            size = Size(halfW, halfH),
            cornerRadius = r
        )
        drawRoundRect(
            color = Color(0xFF38BDF8),
            topLeft = Offset(halfW + gap, halfH + gap),
            size = Size(halfW, halfH),
            cornerRadius = r
        )
    }
}


/** Logo lama empat blok, versi statis kecil untuk header (sesuai Figma). */
@Composable
fun CraftLogoMark(modifier: Modifier = Modifier, sizeDp: Int = 34) {
    Canvas(modifier = modifier.size(sizeDp.dp)) {
        val gap = size.minDimension * 0.07f
        val hw = (size.width - gap) / 2f; val hh = (size.height - gap) / 2f
        val r = CornerRadius(size.minDimension * 0.11f, size.minDimension * 0.11f)
        drawRoundRect(Color(0xFF2563EB), Offset(0f, 0f), Size(hw, hh), r)
        drawRoundRect(Color(0xFF14B8A6), Offset(hw + gap, 0f), Size(hw, hh), r)
        drawRoundRect(Color(0xFFEA580C), Offset(0f, hh + gap), Size(hw, hh), r)
        drawRoundRect(Color(0xFF38BDF8), Offset(hw + gap, hh + gap), Size(hw, hh), r)
    }
}

/** Header putih Figma: logo kecil + judul/subjudul + garis bawah tipis. */
@Composable
fun CraftHeader(title: String, subtitle: String, actions: @Composable () -> Unit = {}) {
    Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CraftLogoMark()
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // Actions on their own row so many icons never squeeze the title.
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) { actions() }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
}
