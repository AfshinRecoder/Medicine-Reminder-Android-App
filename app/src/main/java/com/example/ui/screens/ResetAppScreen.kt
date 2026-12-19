package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.jalali.toPersianString
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassTopHeader
import com.example.ui.theme.glassColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ResetAppScreen(
    onBack: () -> Unit,
    onConfirmFullReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var firstStepConfirmed by remember { mutableStateOf(false) }
    var isHolding by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var cancelledEarlyHint by remember { mutableStateOf(false) }
    var resetTriggered by remember { mutableStateOf(false) }

    val animatedProgress by animateFloatAsState(
        targetValue = holdProgress,
        animationSpec = tween(durationMillis = 50),
        label = "hold_delete_progress"
    )
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        GlassTopHeader(
            title = "بازنشانی کامل برنامه",
            subtitle = "پاک‌سازی کامل داده‌های آفلاین",
            leadingAction = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("reset_screen_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "بازگشت"
                    )
                }
            }
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                GlassCard(
                    tintColor = MaterialTheme.colorScheme.errorContainer,
                    borderColor = MaterialTheme.colorScheme.error
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.16f))
                                .border(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "هشدار پاک‌سازی دائمی اطلاعات",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "با انجام بازنشانی کامل، تمام داده‌های ذخیره‌شده در برنامه برای همیشه حذف می‌شوند و امکان بازیابی آن‌ها (مگر از طریق فایل پشتیبان قبلی) وجود نخواهد داشت:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        val items = listOf(
                            "تمام داروهای اصلی و موجودی آن‌ها",
                            "کل تاریخچه مصرف‌های گذشته و سوابق ثبت‌شده",
                            "تمام رویدادهای دارویی و سلامت تقویم",
                            "تنظیمات ساعت یادآوری، تم و تمام اعلان‌های فعال"
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items.forEach { line ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.error)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (!firstStepConfirmed) {
                    GlassCard {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "مرحله ۱ از ۲ — تأیید اولیه",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "پیشنهاد می‌شود پیش از بازنشانی، از بخش تنظیمات یک نسخه پشتیبان تهیه کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onBack,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("انصراف")
                                }
                                Button(
                                    onClick = { firstStepConfirmed = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("reset_step1_continue_button")
                                ) {
                                    Text("ادامه برای بازنشانی")
                                }
                            }
                        }
                    }
                } else {
                    GlassCard(
                        borderColor = MaterialTheme.colorScheme.error
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "مرحله ۲ از ۲ — تأیید نهایی با نگه داشتن دکمه",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "برای جلوگیری از حذف تصادفی، دکمه زیر را حدود ۲.۵ ثانیه بدون رها کردن نگه دارید تا نوار پیشرفت کامل شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            val progressPercent = (animatedProgress * 100).toInt().coerceIn(0, 100)
                            val holdShape = RoundedCornerShape(18.dp)

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(58.dp)
                                    .clip(holdShape)
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                                    .border(1.5.dp, MaterialTheme.colorScheme.error, holdShape)
                                    .pointerInput(resetTriggered) {
                                        if (resetTriggered) return@pointerInput
                                        awaitEachGesture {
                                            awaitFirstDown(requireUnconsumed = false)
                                            isHolding = true
                                            cancelledEarlyHint = false
                                            holdProgress = 0f

                                            val job = coroutineScope.launch {
                                                val totalDurationMs = 2400L
                                                val stepMs = 30L
                                                var elapsed = 0L
                                                while (elapsed < totalDurationMs && isHolding) {
                                                    delay(stepMs)
                                                    elapsed += stepMs
                                                    holdProgress = (elapsed.toFloat() / totalDurationMs).coerceIn(0f, 1f)
                                                }
                                                if (isHolding && holdProgress >= 1f && !resetTriggered) {
                                                    resetTriggered = true
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onConfirmFullReset()
                                                }
                                            }

                                            waitForUpOrCancellation()
                                            isHolding = false
                                            job.cancel()
                                            if (!resetTriggered) {
                                                if (holdProgress > 0.05f && holdProgress < 1f) {
                                                    cancelledEarlyHint = true
                                                }
                                                holdProgress = 0f
                                            }
                                        }
                                    }
                                    .testTag("reset_hold_to_delete_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                // Animated filling progress overlay
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                                        .align(Alignment.CenterStart)
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    MaterialTheme.colorScheme.error,
                                                    MaterialTheme.glassColors.resetGradientEnd
                                                )
                                            )
                                        )
                                )

                                val holdFg = if (animatedProgress > 0.45f) {
                                    MaterialTheme.colorScheme.onError
                                } else {
                                    MaterialTheme.colorScheme.error
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isHolding) Icons.Rounded.DeleteForever else Icons.Rounded.TouchApp,
                                        contentDescription = null,
                                        tint = holdFg
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isHolding) {
                                            "در حال حذف... (${progressPercent.toPersianString()}٪)"
                                        } else {
                                            "نگه دارید برای بازنشانی کامل"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = holdFg
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = cancelledEarlyHint,
                                enter = fadeIn(),
                                exit = fadeOut()
                            ) {
                                Text(
                                    text = "دستتان را زود رها کردید؛ عملیات لغو شد. برای پاک‌سازی تا تکمیل شدن نوار نگه دارید.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    isHolding = false
                                    holdProgress = 0f
                                    cancelledEarlyHint = false
                                    firstStepConfirmed = false
                                    onBack()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("بازگشت به تنظیمات")
                            }
                        }
                    }
                }
            }
        }
    }
}
