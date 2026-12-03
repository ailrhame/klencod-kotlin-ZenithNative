package com.zenith.nativeapp.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.zenith.nativeapp.ui.ZenithUiState

object ProfileCardRenderer {
    fun render(state: ZenithUiState): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val background = color(state.theme, 0x0B0B14)
        val primary = color(state.theme, 0xB06BFF)
        val secondary = color(state.theme, 0xFF6BB0)
        val text = color(state.theme, 0xE8E8F2)
        val dim = color(state.theme, 0x8A8AA0)

        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), secondary, primary, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
        paint.color = background
        canvas.drawRoundRect(RectF(38f, 38f, 1042f, 1312f), 54f, 54f, paint)

        paint.color = primary
        canvas.drawCircle(540f, 330f, 178f, paint)
        paint.color = 0xFFFFD9C7.toInt()
        canvas.drawCircle(540f, 330f, 150f, paint)
        val hairColors = longArrayOf(0xFF8B3A5F, 0xFF333333, 0xFF6B4423, 0xFFE6B800, 0xFFFF4D4D, 0xFF4D79FF, 0xFFD96B8C, 0xFFCC99FF, 0xFF99CCFF, 0xFFFFB3B3, 0xFF1A1A1A, 0xFFB76E92)
        paint.color = hairColors[(state.characterIndex * 7 + 3) % hairColors.size].toInt()
        canvas.drawOval(RectF(390f, 165f, 690f, 350f), paint)
        paint.color = 0xFFFFD9C7.toInt()
        canvas.drawOval(RectF(408f, 280f, 672f, 495f), paint)
        paint.color = 0xFF252238.toInt()
        canvas.drawCircle(485f, 350f, 12f, paint)
        canvas.drawCircle(595f, 350f, 12f, paint)
        paint.color = 0xFFB95E78.toInt()
        paint.strokeWidth = 10f
        paint.style = Paint.Style.STROKE
        canvas.drawArc(RectF(500f, 375f, 580f, 430f), 10f, 160f, false, paint)
        paint.style = Paint.Style.FILL

        paint.color = text
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        paint.textSize = 78f
        canvas.drawText("ZENITH", 540f, 650f, paint)
        paint.textSize = 48f
        canvas.drawText(state.characterName.take(26), 540f, 730f, paint)
        paint.color = dim
        paint.textSize = 34f
        canvas.drawText("رفيقك الذكي في المحادثة", 540f, 795f, paint)

        val values = listOf("${state.level}" to "LEVEL", "${state.xp}" to "XP", "${state.coins}" to "COINS", "${state.knowledge.size}" to "MEMORY")
        val cardWidth = 220f
        values.forEachIndexed { index, pair ->
            val left = 80f + index * 240f
            paint.color = 0xFF202035.toInt()
            canvas.drawRoundRect(RectF(left, 900f, left + cardWidth, 1080f), 24f, 24f, paint)
            paint.color = primary
            paint.textSize = 56f
            canvas.drawText(pair.first, left + cardWidth / 2, 985f, paint)
            paint.color = dim
            paint.textSize = 25f
            canvas.drawText(pair.second, left + cardWidth / 2, 1035f, paint)
        }
        paint.color = dim
        paint.textSize = 25f
        canvas.drawText("ZENITH v4 • Native Android", 540f, 1220f, paint)
        return bitmap
    }

    private fun color(theme: String, fallback: Long): Int {
        val isBackground = fallback == 0x0B0B14L
        val isPrimary = fallback == 0xB06BFFL
        val isSecondary = fallback == 0xFF6BB0L
        val isText = fallback == 0xE8E8F2L
        val value = when (theme) {
            "day" -> when { isBackground -> 0xFFF2F4F8; isPrimary -> 0xFF7A3EE8; isSecondary -> 0xFFE83E94; isText -> 0xFF1A1A2E; else -> 0xFF5A5A72 }
            "midnight" -> when { isBackground -> 0xFF05060D; isPrimary -> 0xFF4D7CFF; isSecondary -> 0xFF6B5CFF; isText -> 0xFFD8E0FF; else -> 0xFF7A86B8 }
            "forest" -> when { isBackground -> 0xFF0D1410; isPrimary -> 0xFF3FB87A; isSecondary -> 0xFF7BC74D; isText -> 0xFFDCEFE0; else -> 0xFF7A9A82 }
            "sunset" -> when { isBackground -> 0xFF1A0F1E; isPrimary -> 0xFFFF6B6B; isSecondary -> 0xFFFFB84D; isText -> 0xFFFFE8F0; else -> 0xFFB88AA0 }
            "ocean" -> when { isBackground -> 0xFF061620; isPrimary -> 0xFF22D3EE; isSecondary -> 0xFF4D7CFF; isText -> 0xFFD4F0FF; else -> 0xFF6FA3C4 }
            "mono" -> when { isBackground -> 0xFF0A0A0A; isPrimary -> 0xFFE5E5E5; isSecondary -> 0xFFA3A3A3; isText -> 0xFFF5F5F5; else -> 0xFFA3A3A3 }
            "sakura" -> when { isBackground -> 0xFFFFF5F8; isPrimary -> 0xFFEC4899; isSecondary -> 0xFFF472B6; isText -> 0xFF4A1A2C; else -> 0xFFA8758A }
            "cyberpunk" -> when { isBackground -> 0xFF0D0221; isPrimary -> 0xFFFF00AA; isSecondary -> 0xFF00FFF7; isText -> 0xFFFFE8FF; else -> 0xFFB866D4 }
            "coffee" -> when { isBackground -> 0xFF1A120B; isPrimary -> 0xFFD4A574; isSecondary -> 0xFFB8763F; isText -> 0xFFF5E6D3; else -> 0xFFA89078 }
            else -> when { isBackground -> 0xFF0B0B14; isPrimary -> 0xFFB06BFF; isSecondary -> 0xFFFF6BB0; isText -> 0xFFE8E8F2; else -> 0xFF8A8AA0 }
        }
        return value.toInt()
    }
}
