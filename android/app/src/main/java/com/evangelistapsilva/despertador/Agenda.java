package com.evangelistapsilva.despertador;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

/** Calcula o próximo ponto e agenda um alarme do sistema (AlarmManager.setAlarmClock). */
public final class Agenda {
    static final String CANAL_ALARME = "alarme_ponto";
    static final String CANAL_ALARME_SOM = "alarme_ponto_som";
    static final int NOTIF_ALARME = 10;
    static final long[] VIBRAR = {0, 600, 250, 600, 250, 900, 400};

    private Agenda() {}

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("agenda", Context.MODE_PRIVATE);
    }

    /** Guarda os horários enviados pela página e reagenda. */
    static void salvar(Context c, String json) {
        prefs(c).edit().putString("json", json).apply();
        agendarProximo(c);
    }

    /** Depois que um alarme toca: a soneca já foi usada, então tira ela da agenda. */
    static void limparSoneca(Context c) {
        try {
            JSONObject o = new JSONObject(prefs(c).getString("json", "{}"));
            o.put("snooze", JSONObject.NULL);
            prefs(c).edit().putString("json", o.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    /** Agenda o próximo alarme (ou cancela, se não houver nenhum ponto ativo). */
    static void agendarProximo(Context c) {
        Context app = c.getApplicationContext();
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        PendingIntent disparo = intencaoAlarme(app, null);
        am.cancel(disparo);

        JSONObject prox = proximo(app, System.currentTimeMillis());
        if (prox == null) return;
        long quando = prox.optLong("ts");
        PendingIntent pi = intencaoAlarme(app, prox);
        PendingIntent mostrar = PendingIntent.getActivity(app, 2, new Intent(app, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(quando, mostrar), pi);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pi);
        }
    }

    private static PendingIntent intencaoAlarme(Context c, JSONObject alarme) {
        Intent i = new Intent(c, AlarmeReceiver.class);
        if (alarme != null) i.putExtra("alarme", alarme.toString());
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Próximo ponto depois de "agora": soneca ou horário ativo num dia ativo (procura até 8 dias). */
    static JSONObject proximo(Context c, long agora) {
        try {
            JSONObject o = new JSONObject(prefs(c).getString("json", "{}"));
            JSONObject melhor = null;
            JSONObject soneca = o.optJSONObject("snooze");
            if (soneca != null && soneca.optLong("ts") > agora) {
                melhor = new JSONObject()
                        .put("id", soneca.optString("id", "soneca"))
                        .put("name", soneca.optString("name", "Ponto") + " (Soneca)")
                        .put("time", soneca.optString("time"))
                        .put("ts", soneca.optLong("ts"))
                        .put("snooze", true);
            }
            JSONArray horarios = o.optJSONArray("schedules");
            JSONArray dias = o.optJSONArray("days");
            if (horarios == null || dias == null) return melhor;
            boolean[] diaAtivo = new boolean[7];
            for (int i = 0; i < dias.length(); i++) {
                int d = dias.optInt(i, -1);
                if (d >= 0 && d < 7) diaAtivo[d] = true;
            }
            for (int desloc = 0; desloc <= 8; desloc++) {
                Calendar dia = Calendar.getInstance();
                dia.setTimeInMillis(agora);
                dia.add(Calendar.DAY_OF_YEAR, desloc);
                int semana = dia.get(Calendar.DAY_OF_WEEK) - 1; // 0 = domingo, igual ao JavaScript
                if (!diaAtivo[semana]) continue;
                for (int i = 0; i < horarios.length(); i++) {
                    JSONObject h = horarios.optJSONObject(i);
                    if (h == null || !h.optBoolean("enabled")) continue;
                    String[] hm = h.optString("time", "").split(":");
                    if (hm.length < 2) continue;
                    Calendar t = (Calendar) dia.clone();
                    t.set(Calendar.HOUR_OF_DAY, Integer.parseInt(hm[0]));
                    t.set(Calendar.MINUTE, Integer.parseInt(hm[1]));
                    t.set(Calendar.SECOND, 0);
                    t.set(Calendar.MILLISECOND, 0);
                    long ts = t.getTimeInMillis();
                    if (ts <= agora) continue;
                    if (melhor == null || ts < melhor.optLong("ts")) {
                        melhor = new JSONObject().put("id", h.optString("id")).put("name", h.optString("name"))
                                .put("time", h.optString("time")).put("ts", ts).put("snooze", false);
                    }
                }
                if (melhor != null && !melhor.optBoolean("snooze")) break;
            }
            return melhor;
        } catch (Exception e) {
            return null;
        }
    }

    /** O usuário escolheu "Tela, vibração e som"? */
    static boolean comSom(Context c) {
        try {
            return new JSONObject(prefs(c).getString("json", "{}")).optBoolean("som", false);
        } catch (Exception e) {
            return false;
        }
    }

    static Uri toqueAlarme() {
        Uri u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (u == null) u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        if (u == null) u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        return u;
    }

    static void canais(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel canal = new NotificationChannel(CANAL_ALARME, "Alarme de ponto", NotificationManager.IMPORTANCE_HIGH);
        canal.setDescription("Alerta silencioso com vibração na hora de bater o ponto");
        canal.setSound(null, null);
        canal.enableVibration(true);
        canal.setVibrationPattern(VIBRAR);
        canal.setBypassDnd(true);
        canal.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(canal);

        NotificationChannel som = new NotificationChannel(CANAL_ALARME_SOM, "Alarme de ponto com som", NotificationManager.IMPORTANCE_HIGH);
        som.setDescription("Alerta com som de alarme e vibração na hora de bater o ponto");
        som.setSound(toqueAlarme(), new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build());
        som.enableVibration(true);
        som.setVibrationPattern(VIBRAR);
        som.setBypassDnd(true);
        som.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(som);
    }

    @SuppressWarnings("deprecation")
    static Notification.Builder construtor(Context c, boolean som) {
        return Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, som ? CANAL_ALARME_SOM : CANAL_ALARME)
                : new Notification.Builder(c);
    }
}
