package br.com.papo.app;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

/* canais e notificações (classes do Android 8+ acessadas por reflexão: compilamos com o SDK 23) */
class Avisos {
    static final int ATIVO = 1, CHAMADA = 2;

    static Notification.Builder criar(Context c, String canal, String nomeCanal, int importancia, Uri som) {
        Notification.Builder b = null;
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                Class<?> tipo = Class.forName("android.app.NotificationChannel");
                Object ch = tipo.getConstructor(String.class, CharSequence.class, int.class).newInstance(canal, nomeCanal, importancia);
                if (som != null) {
                    int categoria = canal.startsWith("chamadas") ? AudioAttributes.USAGE_NOTIFICATION_RINGTONE : AudioAttributes.USAGE_NOTIFICATION;
                    AudioAttributes uso = new AudioAttributes.Builder().setUsage(categoria).build();
                    tipo.getMethod("setSound", Uri.class, AudioAttributes.class).invoke(ch, som, uso);
                }
                if (importancia >= 4) tipo.getMethod("enableVibration", boolean.class).invoke(ch, true);
                NotificationManager.class.getMethod("createNotificationChannel", tipo).invoke(c.getSystemService(Context.NOTIFICATION_SERVICE), ch);
                b = Notification.Builder.class.getConstructor(Context.class, String.class).newInstance(c, canal);
            } catch (Exception e) { }
        }
        if (b == null) {
            b = new Notification.Builder(c);
            if (importancia >= 4) {
                b.setPriority(Notification.PRIORITY_HIGH).setVibrate(new long[] {0, 300, 200, 300});
                b.setSound(som != null ? som : RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
            }
        }
        Intent abrir = new Intent(c, Principal.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        b.setSmallIcon(android.R.drawable.stat_notify_chat)
         .setVisibility(Notification.VISIBILITY_PUBLIC)
         .setContentIntent(PendingIntent.getActivity(c, 0, abrir, PendingIntent.FLAG_UPDATE_CURRENT | 0x04000000));
        return b;
    }
}
