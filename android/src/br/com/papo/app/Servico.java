package br.com.papo.app;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

/* mantém o app ligado em segundo plano para receber mensagens e chamadas */
public class Servico extends Service {
    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        startForeground(Avisos.ATIVO, Avisos.criar(this, "ativo", "Papo ligado", 2, null)
            .setContentTitle("Papo ligado").setContentText("Aguardando mensagens e chamadas").build());
        return START_NOT_STICKY;
    }
    @Override
    public void onTaskRemoved(Intent i) { stopSelf(); }
    @Override
    public IBinder onBind(Intent i) { return null; }
}
