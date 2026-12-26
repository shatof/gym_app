package com.gymtracker.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Binder
import android.os.CountDownTimer
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.IconCompat
import com.gymtracker.app.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RestTimerService : Service() {

    companion object {
        const val CHANNEL_ID_TIMER = "rest_timer_running_channel"
        const val CHANNEL_ID_FINISHED = "rest_timer_finished_channel"
        const val NOTIFICATION_ID_TIMER = 1001
        const val NOTIFICATION_ID_FINISHED = 1002

        const val ACTION_START = "com.gymtracker.app.START_TIMER"
        const val ACTION_STOP = "com.gymtracker.app.STOP_TIMER"
        const val EXTRA_SECONDS = "extra_seconds"
        const val EXTRA_KEY = "extra_key"
        const val EXTRA_SOUND = "extra_sound"
        const val EXTRA_VIBRATE = "extra_vibrate"

        /**
         * Notification.EXTRA_REQUEST_PROMOTED_ONGOING (Android 16) : demande au
         * système d'afficher la notification en « Live Update », avec une pastille
         * du compte à rebours dans la barre d'état à côté de l'heure.
         */
        private const val EXTRA_REQUEST_PROMOTED_ONGOING = "android.requestPromotedOngoing"

        /**
         * Samsung One UI 8.5+ : la pastille et la Now Bar ignorent une Live Update
         * « nue » d'une app non listée par Samsung. Cet extra la fait passer par le
         * pipeline des notifications en direct (ne PAS poser ongoingActivityNoti.style,
         * qui l'enverrait vers les cartes privées Samsung et annulerait la pastille).
         */
        private const val SAMSUNG_AUTOMATION = "android.ongoingActivityNoti.automation"
        private const val SAMSUNG_AUTOMATION_PACKAGE = "android.ongoingActivityNoti.automationPackage"

        private val _remainingSeconds = MutableStateFlow<Int?>(null)
        val remainingSeconds: StateFlow<Int?> = _remainingSeconds.asStateFlow()

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        // Signal que le timer est terminé (pour fermer l'UI)
        private val _timerFinished = MutableStateFlow(false)
        val timerFinished: StateFlow<Boolean> = _timerFinished.asStateFlow()

        /** Série qui a déclenché le repos en cours (null = aucun) */
        private val _activeKey = MutableStateFlow<Long?>(null)
        val activeKey: StateFlow<Long?> = _activeKey.asStateFlow()

        /**
         * Génération du décompte courant : permet à une instance de service en
         * cours de destruction de ne pas effacer l'état d'un décompte plus récent.
         */
        private var generation: Int = 0

        fun resetFinishedState() {
            _timerFinished.value = false
        }

        /**
         * Démarre (ou redémarre) le décompte.
         *
         * [key] identifie la série à l'origine du repos. Relancer avec la même clé
         * alors que le décompte tourne déjà ne fait rien (recomposition, retour sur
         * l'écran...), tandis qu'une nouvelle clé redémarre le repos sans passer par
         * un stop + start — c'est ce stop intermédiaire qui annulait le timer quand
         * deux séries étaient cochées coup sur coup.
         */
        fun startTimer(
            context: Context,
            seconds: Int,
            key: Long = -1L,
            playSound: Boolean = true,
            vibrate: Boolean = true
        ) {
            if (_isRunning.value && _activeKey.value == key) return
            _timerFinished.value = false
            val intent = Intent(context, RestTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SECONDS, seconds)
                putExtra(EXTRA_KEY, key)
                putExtra(EXTRA_SOUND, playSound)
                putExtra(EXTRA_VIBRATE, vibrate)
            }
            context.startForegroundService(intent)
        }

        fun stopTimer(context: Context) {
            val intent = Intent(context, RestTimerService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val binder = LocalBinder()
    private var countDownTimer: CountDownTimer? = null

    /** Génération du décompte porté par cette instance de service */
    private var myGeneration: Int = 0

    // Alertes de fin du décompte en cours (réglages de l'utilisateur)
    private var playSoundAtEnd = true
    private var vibrateAtEnd = true
    private var totalSeconds: Int = 0
    /** Heure de fin du repos (ms), pour le chronomètre système */
    private var endTimeMillis: Long = 0L
    private var mediaPlayer: MediaPlayer? = null

    inner class LocalBinder : Binder() {
        fun getService(): RestTimerService = this@RestTimerService
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val seconds = intent.getIntExtra(EXTRA_SECONDS, 180)
                playSoundAtEnd = intent.getBooleanExtra(EXTRA_SOUND, true)
                vibrateAtEnd = intent.getBooleanExtra(EXTRA_VIBRATE, true)
                startCountdown(seconds, intent.getLongExtra(EXTRA_KEY, -1L))
            }
            ACTION_STOP -> {
                stopCountdown()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun createNotificationChannels() {
        val notificationManager = getSystemService(NotificationManager::class.java)

        // Canal pour le timer en cours (silencieux)
        val timerChannel = NotificationChannel(
            CHANNEL_ID_TIMER,
            "Timer de repos",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Affiche le compte à rebours du repos"
            setSound(null, null)
            enableVibration(false)
        }
        notificationManager.createNotificationChannel(timerChannel)

        // Canal pour la fin du timer (avec son)
        val finishedChannel = NotificationChannel(
            CHANNEL_ID_FINISHED,
            "Fin de repos",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Notification quand le repos est terminé"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 200, 500)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }
        notificationManager.createNotificationChannel(finishedChannel)
    }

    private fun startCountdown(seconds: Int, key: Long) {
        // Arrêter le timer précédent s'il existe
        countDownTimer?.cancel()

        generation++
        myGeneration = generation
        totalSeconds = seconds
        endTimeMillis = System.currentTimeMillis() + seconds * 1000L
        _remainingSeconds.value = seconds
        _isRunning.value = true
        _timerFinished.value = false
        _activeKey.value = key

        // Démarrer le service en premier plan
        startForeground(NOTIFICATION_ID_TIMER, createTimerNotification(seconds))

        countDownTimer = object : CountDownTimer((seconds * 1000).toLong(), 1000) {
            override fun onTick(millisUntilFinished: Long) {
                if (myGeneration != generation) return
                val remaining = (millisUntilFinished / 1000).toInt()
                _remainingSeconds.value = remaining
                // Android 16 : le chronomètre système fait défiler la pastille tout seul.
                // Republier la notification chaque seconde faisait redessiner pastille,
                // Now Bar et volet par SystemUI (> 100 % CPU, téléphone qui rame) :
                // on ne rafraîchit plus que la barre de progression, toutes les 15 s.
                if (Build.VERSION.SDK_INT < 36 || remaining % 15 == 0) {
                    updateNotification(remaining)
                }
            }

            override fun onFinish() {
                if (myGeneration != generation) return
                _remainingSeconds.value = 0
                _isRunning.value = false
                onTimerFinished()
            }
        }.start()
    }

    private fun stopCountdown() {
        countDownTimer?.cancel()
        countDownTimer = null
        if (myGeneration == generation) {
            _remainingSeconds.value = null
            _isRunning.value = false
            _activeKey.value = null
        }

        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.cancel(NOTIFICATION_ID_TIMER)

        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun createTimerNotification(remainingSeconds: Int): Notification {
        val minutes = remainingSeconds / 60
        val seconds = remainingSeconds % 60
        val timeText = "%02d:%02d".format(minutes, seconds)

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, RestTimerService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID_TIMER)
            .setContentTitle("⏱️ Repos en cours")
            .setContentText("Temps restant : $timeText")
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Arrêter", stopPendingIntent)
            .setProgress(totalSeconds, totalSeconds - remainingSeconds, false)
            // Chronomètre système : décompte jusqu'à la fin du repos
            .setWhen(endTimeMillis)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)

        if (Build.VERSION.SDK_INT >= 36) {
            // Android 16 : Live Update → pastille du décompte à côté de l'heure
            builder.setSmallIcon(android.R.drawable.ic_menu_recent_history)
            // Texte fixe : le décompte est affiché par le chronomètre (rafraîchi par le système)
            builder.setContentText("Repos de %d:%02d".format(totalSeconds / 60, totalSeconds % 60))
            builder.addExtras(Bundle().apply {
                putBoolean(EXTRA_REQUEST_PROMOTED_ONGOING, true)
                putBoolean(SAMSUNG_AUTOMATION, true)
                putString(SAMSUNG_AUTOMATION_PACKAGE, packageName)
            })
            return builder.build()
        }

        // Avant Android 16 : seule l'icône apparaît dans la barre d'état,
        // on y dessine donc le temps restant
        builder.setSmallIcon(statusBarTimeIcon(remainingSeconds))
        return builder.build()
    }

    /** Icône de barre d'état affichant le temps restant (« 1:30 », puis « 45 ») */
    private fun statusBarTimeIcon(remainingSeconds: Int): IconCompat {
        val size = (24 * resources.displayMetrics.density).toInt().coerceAtLeast(24)
        val text = if (remainingSeconds >= 60) {
            "%d:%02d".format(remainingSeconds / 60, remainingSeconds % 60)
        } else {
            remainingSeconds.toString()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = size * 0.9f
        }
        // Réduire la police jusqu'à ce que le texte tienne dans l'icône
        while (paint.measureText(text) > size && paint.textSize > 6f) {
            paint.textSize -= 1f
        }
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val y = size / 2f - (paint.descent() + paint.ascent()) / 2f
        canvas.drawText(text, size / 2f, y, paint)
        return IconCompat.createWithBitmap(bitmap)
    }

    private fun updateNotification(remainingSeconds: Int) {
        val notification = createTimerNotification(remainingSeconds)
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.notify(NOTIFICATION_ID_TIMER, notification)
    }

    private fun onTimerFinished() {
        // Arrêter le service foreground et supprimer la notification du timer
        stopForeground(STOP_FOREGROUND_REMOVE)

        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.cancel(NOTIFICATION_ID_TIMER)

        // Son et vibration selon les réglages
        if (playSoundAtEnd) playAlarmSound()
        if (vibrateAtEnd) vibrate()

        // Envoyer la notification de fin
        sendFinishedNotification()

        // Signaler à l'UI que le timer est terminé
        _timerFinished.value = true
        _remainingSeconds.value = null
        _activeKey.value = null

        // Arrêter le service
        stopSelf()
    }

    private fun playAlarmSound() {
        try {
            // Utiliser MediaPlayer pour un son plus fort et fiable
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(applicationContext, alarmUri)
                prepare()
                start()

                // Arrêter après 2 secondes
                setOnCompletionListener {
                    it.release()
                }
            }

            // Arrêter le son après 2 secondes si ce n'est pas fini
            android.os.Handler(mainLooper).postDelayed({
                try {
                    mediaPlayer?.stop()
                    mediaPlayer?.release()
                    mediaPlayer = null
                } catch (e: Exception) {
                    // Ignore
                }
            }, 2000)

        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback: utiliser Ringtone
            try {
                val notification = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val ringtone = RingtoneManager.getRingtone(applicationContext, notification)
                ringtone?.play()
            } catch (e2: Exception) {
                e2.printStackTrace()
            }
        }
    }

    private fun vibrate() {
        try {
            val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(VibratorManager::class.java)
                vibratorManager.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(VIBRATOR_SERVICE) as Vibrator
            }

            // Vibration plus longue et distinctive
            val pattern = longArrayOf(0, 500, 200, 500, 200, 500)
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun sendFinishedNotification() {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID_FINISHED)
            .setContentTitle("💪 Repos terminé !")
            .setContentText("C'est le moment de reprendre")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVibrate(longArrayOf(0, 500, 200, 500))
            // Le canal sonne et vibre par défaut : si l'un des deux est coupé,
            // la notification devient muette et le service gère seul l'alerte
            .setSilent(!(playSoundAtEnd && vibrateAtEnd))
            .build()

        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.notify(NOTIFICATION_ID_FINISHED, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
        mediaPlayer?.release()
        mediaPlayer = null
        // Ne pas effacer l'état si un décompte plus récent a déjà pris la main
        if (myGeneration == generation) {
            _remainingSeconds.value = null
            _isRunning.value = false
            _activeKey.value = null
        }
    }
}
