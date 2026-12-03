package com.evangelistapsilva.despertador;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Depois de reiniciar o celular ou mudar a hora/fuso, agenda de novo o próximo ponto. */
public class InicioReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        Agenda.agendarProximo(c);
    }
}
