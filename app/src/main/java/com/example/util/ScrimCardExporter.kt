package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.PlayerProfile
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a crisp 1080x1350 dark esports ScrimHub FC player card PNG directly offscreen
 * for WhatsApp Status, X, or TikTok sharing (zero storage permissions required).
 */
object ScrimCardExporter {

    fun renderCardBitmap(player: PlayerProfile, formStreak: String): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Deep Obsidian gradient background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(Color.parseColor("#0B0E14"), Color.parseColor("#111827"), Color.parseColor("#081410")),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Subtle tactical pitch center-circle arcs
        val pitchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#1B00E676")
        }
        canvas.drawCircle(width / 2f, height * 0.44f, 240f, pitchPaint)
        canvas.drawCircle(width / 2f, height * 0.44f, 340f, pitchPaint)
        canvas.drawLine(60f, height * 0.44f, width - 60f, height * 0.44f, pitchPaint)

        // Outer electric pitch-green border card
        val frameRect = RectF(44f, 44f, width - 44f, height - 44f)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.parseColor("#00E676")
        }
        canvas.drawRoundRect(frameRect, 48f, 48f, borderPaint)

        // Top Wordmark
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 54f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("ScrimHub", 96f, 148f, brandPaint)

        val fcPill = RectF(352f, 102f, 434f, 152f)
        canvas.drawRoundRect(fcPill, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E676")
        })
        canvas.drawText("FC", 368f, 142f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#06150C")
            textSize = 36f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })

        // Verified tag top right
        val verPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E676")
            textSize = 26f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("VERIFIED CARD", width - 96f, 140f, verPaint)

        // Avatar circle with initials
        val avatarCx = width / 2f
        val avatarCy = 410f
        canvas.drawCircle(avatarCx, avatarCy, 130f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1B2230")
        })
        canvas.drawCircle(avatarCx, avatarCy, 130f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 8f
            color = Color.parseColor("#00E676")
        })
        val initials = player.username.replace("_", " ").trim()
            .split(" ").filter { it.isNotBlank() }.take(2)
            .joinToString("") { it.first().uppercase() }.ifBlank { "FC" }
        val initPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 96f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(initials, avatarCx, avatarCy + 34f, initPaint)

        // Username & Region/Div
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 84f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(player.username, avatarCx, 650f, namePaint)

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 36f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(
            "${player.divisionLabel}  •  ${player.region}  •  ${player.platform.label}",
            avatarCx, 712f, metaPaint
        )

        // Playstyle + Form Streak Pill
        val pillText = "${player.playstyle.label.uppercase()}   |   $formStreak"
        val pillRect = RectF(170f, 754f, width - 170f, 822f)
        canvas.drawRoundRect(pillRect, 999f, 999f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2400E676")
        })
        canvas.drawRoundRect(pillRect, 999f, 999f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.parseColor("#00E676")
        })
        canvas.drawText(pillText, avatarCx, 798f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E676")
            textSize = 28f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })

        // Stats Panel
        val statsRect = RectF(92f, 888f, width - 92f, 1178f)
        canvas.drawRoundRect(statsRect, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#141923")
        })
        canvas.drawRoundRect(statsRect, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#232A38")
        })

        drawStatCell(canvas, 250f, 986f, "CLEAN RATING", "${player.cleanRating}%", "#00E676")
        drawStatCell(canvas, width / 2f, 986f, "WIN RATE", "${player.winRatePercent}%", "#F1F5F9")
        drawStatCell(canvas, width - 250f, 986f, "AVG PING", "${"%.1f".format(player.avgPingBars)}/5", "#38BDF8")

        // Divider
        canvas.drawLine(140f, 1054f, width - 140f, 1054f, Paint().apply {
            color = Color.parseColor("#232A38")
            strokeWidth = 2f
        })

        drawStatCell(canvas, 310f, 1132f, "RELIABILITY", "${player.reliabilityScore}%", "#FFB300")
        drawStatCell(
            canvas, width - 310f, 1132f,
            "VERIFIED SCRIMS",
            "${player.verifiedMatches} (${player.wins}W-${player.draws}D-${player.losses}L)",
            "#CBD5E1",
            valueSize = 36f
        )

        // Footer CTA
        canvas.drawText(
            "READY FOR A VERIFIED FRIEND MATCH?",
            avatarCx, 1258f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 26f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            }
        )

        return bitmap
    }

    private fun drawStatCell(
        canvas: Canvas,
        cx: Float,
        baselineY: Float,
        label: String,
        value: String,
        valueColor: String,
        valueSize: Float = 54f
    ) {
        canvas.drawText(label, cx, baselineY - 46f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 22f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        })
        canvas.drawText(value, cx, baselineY + 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(valueColor)
            textSize = valueSize
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
    }

    fun shareCardPng(context: Context, player: PlayerProfile, formStreak: String): Result<Unit> {
        return try {
            val bitmap = renderCardBitmap(player, formStreak)
            val dir = File(context.cacheDir, "scrim_cards").apply { mkdirs() }
            val file = File(dir, "scrimhub_${player.username.lowercase().replace(Regex("[^a-z0-9]"), "_")}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "Challenge ${player.username} (${player.divisionLabel} • ${player.region}) on ScrimHub FC! ${player.cleanRating}% Clean.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Scrim Card PNG"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun saveCardToGallery(context: Context, player: PlayerProfile, formStreak: String): Result<String> {
        return try {
            val bitmap = renderCardBitmap(player, formStreak)
            val filename = "ScrimHubFC_${player.username}_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/ScrimHubFC")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return Result.failure(IllegalStateException("Could not create gallery entry."))
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            Result.success(filename)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
