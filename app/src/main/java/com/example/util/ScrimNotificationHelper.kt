package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Compliant native ScrimHub FC notifications powered strictly by in-app/backend events.
 * Does NOT use BIND_NOTIFICATION_LISTENER_SERVICE or read notifications from eFootball.
 */
object ScrimNotificationHelper {

    const val CHANNEL_MATCHES = "scrimhub_matches"
    const val CHANNEL_PEAK_HOUR = "scrimhub_peak_hour"

    private const val ID_MATCH_JOIN = 1001
    private const val ID_TOURNAMENT = 1002
    private const val ID_PEAK_HOUR = 1003
    private const val ID_NO_SHOW = 1004

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val matchChannel = NotificationChannel(
                CHANNEL_MATCHES,
                "Match & Lobby Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a player joins your ScrimHub FC room, sends a rematch, or starts a tournament tie."
            }
            val peakChannel = NotificationChannel(
                CHANNEL_PEAK_HOUR,
                "Peak Hour Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts when regional Peak Hour matchmaking goes live."
            }
            manager.createNotificationChannel(matchChannel)
            manager.createNotificationChannel(peakChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun notifyPlayerJoinedRoom(context: Context, opponentName: String, roomCode: String) {
        post(
            context = context,
            id = ID_MATCH_JOIN,
            channelId = CHANNEL_MATCHES,
            title = "$opponentName joined your scrim!",
            body = "Room $roomCode is live. Open eFootball → Friend Match within 5 mins."
        )
    }

    fun notifyTournamentMatchReady(context: Context, cupName: String, opponentName: String, roundLabel: String) {
        post(
            context = context,
            id = ID_TOURNAMENT,
            channelId = CHANNEL_MATCHES,
            title = "$cupName • $roundLabel Ready",
            body = "You are paired against $opponentName. Tap to enter the match room."
        )
    }

    fun notifyPeakHourLive(context: Context, region: String, onlineCount: Int) {
        post(
            context = context,
            id = ID_PEAK_HOUR,
            channelId = CHANNEL_PEAK_HOUR,
            title = "$region Peak Hour Live!",
            body = "$onlineCount players online right now — 5-bar verified lobbies open."
        )
    }

    fun notifyNoShowAutoKick(context: Context, opponentName: String) {
        post(
            context = context,
            id = ID_NO_SHOW,
            channelId = CHANNEL_MATCHES,
            title = "Opponent auto-removed (No-Show)",
            body = "$opponentName missed the 5-min check-in. Reliability penalty logged."
        )
    }

    private fun post(
        context: Context,
        id: Int,
        channelId: String,
        title: String,
        body: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            id,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notif_scrimhub)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(
                if (channelId == CHANNEL_MATCHES) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Ignored gracefully if permission revoked between check and post
        }
    }
}
