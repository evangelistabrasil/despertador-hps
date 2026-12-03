package com.evangelistapsilva.despertador;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONObject;

/** Hora do ponto: mostra o alerta em tela cheia (mesmo bloqueado) e agenda o próximo. */
public class AlarmeReceiver extends BroadcastReceiver {
    @SuppressWarnings("deprecation")
    @Override
    public void onReceive(Context c, Intent intent) {
        String json = intent.getStringExtra("alarme");
        String nome = "Ponto", hora = "";
        boolean soneca = false;
        try {
            JSONObject a = new JSONObject(json);
            nome = a.optString("name", nome);
            hora = a.optString("time", "");
            soneca = a.optBoolean("snooze");
        } catch (Exception ignored) {
        }
        if (soneca) Agenda.limparSoneca(c);

        Agenda.canais(c);
        Intent abrir = new Intent(c, MainActivity.class);
        abrir.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        abrir.putExtra("alarme", json);
        PendingIntent pi = PendingIntent.getActivity(c, 3, abrir,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        boolean som = Agenda.comSom(c);
        Notification.Builder b = Agenda.construtor(c, som)
                .setSmallIcon(R.drawable.ic_notificacao)
                .setContentTitle("⚡ Ponto — " + nome)
                .setContentText("Horário: " + hora + ". Toque para confirmar.")
                .setCategory(Notification.CATEGORY_ALARM)
                .setPriority(Notification.PRIORITY_MAX)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setVibrate(Agenda.VIBRAR)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .setFullScreenIntent(pi, true);
        if (som) {
            b.setSound(Agenda.toqueAlarme(), new android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_ALARM).build());
        }
        Notification n = b.build();
        // Repete o som/vibração até a pessoa abrir o alerta
        n.flags |= Notification.FLAG_INSISTENT;
        try {
            ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(Agenda.NOTIF_ALARME, n);
        } catch (SecurityException ignored) {
        }

        // Se o app já está aberto na tela, mostra o alerta direto
        MainActivity.mostrarAlarme(json);

        Agenda.agendarProximo(c);
    }
}
