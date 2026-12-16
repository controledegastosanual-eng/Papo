package br.com.papo.app;

import android.app.*;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.RingtoneManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Base64;
import android.webkit.*;
import android.widget.Toast;
import java.io.OutputStream;

public class Principal extends Activity {
    private static final String SITE = "https://controledegastosanual-eng.github.io/Papo/";
    private static final int ESCOLHER = 1, SALVAR = 2, SOM = 3;
    private WebView tela;
    private ValueCallback<Uri[]> retorno;
    private byte[] pendente;
    private volatile boolean naTela;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        tela = new WebView(this);
        setContentView(tela);
        WebSettings s = tela.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        pedirPermissoes();
        tela.addJavascriptInterface(new Ponte(), "PapoAndroid");
        tela.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                if (url.startsWith(SITE)) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception e) { }
                return true;
            }
            @Override
            public void onReceivedError(WebView v, int codigo, String descricao, String url) {
                if (!url.startsWith(SITE)) return;
                v.loadDataWithBaseURL(null, "<meta name='viewport' content='width=device-width'>"
                    + "<p style='font:18px sans-serif;text-align:center;margin-top:40%'>Sem internet.<br><br>"
                    + "<a href='" + SITE + "'>Tentar de novo</a></p>", "text/html", "UTF-8", null);
            }
        });
        tela.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest p) {
                if (String.valueOf(p.getOrigin()).startsWith("https://controledegastosanual-eng.github.io")) p.grant(p.getResources());
                else p.deny();
            }
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (retorno != null) retorno.onReceiveValue(null);
                retorno = cb;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                try {
                    startActivityForResult(i, ESCOLHER);
                } catch (Exception e) {
                    retorno = null;
                    return false;
                }
                return true;
            }
        });
        tela.loadUrl(SITE);
    }

    private void pedirPermissoes() {
        if (Build.VERSION.SDK_INT < 23) return;
        java.util.ArrayList<String> faltam = new java.util.ArrayList<String>();
        for (String p : new String[] {"android.permission.CAMERA", "android.permission.RECORD_AUDIO", "android.permission.POST_NOTIFICATIONS"}) {
            if (p.endsWith("POST_NOTIFICATIONS") && Build.VERSION.SDK_INT < 33) continue;
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) faltam.add(p);
        }
        if (!faltam.isEmpty()) requestPermissions(faltam.toArray(new String[0]), 9);
    }

    private NotificationManager avisos() {
        return (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
    }

    private class Ponte {
        @JavascriptInterface
        public void ativo(final boolean sim) {
            Intent i = new Intent(Principal.this, Servico.class);
            try {
                if (!sim) stopService(i);
                else if (Build.VERSION.SDK_INT >= 26) Context.class.getMethod("startForegroundService", Intent.class).invoke(Principal.this, i);
                else startService(i);
            } catch (Exception e) { }
        }
        @JavascriptInterface
        public void notificar(String nome, String texto) {
            if (naTela) return;
            String selecionado = getPreferences(MODE_PRIVATE).getString("somNotificacao", "");
            Uri som = selecionado.length() == 0 ? RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) : Uri.parse(selecionado);
            String canal = "mensagens_" + Integer.toHexString(selecionado.hashCode());
            avisos().notify(nome.hashCode() | 16, Avisos.criar(Principal.this, canal, "Mensagens", 4, som)
                .setContentTitle(nome).setContentText(texto).setAutoCancel(true).build());
        }
        @JavascriptInterface
        public void escolherSom() {
            runOnUiThread(new Runnable() {
                public void run() {
                    Intent i = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION);
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Som de notificação do Papo");
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
                    try { startActivityForResult(i, SOM); } catch (Exception e) { avisar("Não foi possível abrir os sons."); }
                }
            });
        }
        @JavascriptInterface
        public void chamada(String nome, boolean video) {
            if (naTela) return;
            Notification n = Avisos.criar(Principal.this, "chamadas", "Chamadas", 4, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))
                .setContentTitle(nome).setContentText((video ? "Chamada de vídeo" : "Chamada de áudio") + ". Toque para atender.").setAutoCancel(true).build();
            n.flags |= Notification.FLAG_INSISTENT;
            avisos().notify(Avisos.CHAMADA, n);
        }
        @JavascriptInterface
        public void pararChamada() {
            avisos().cancel(Avisos.CHAMADA);
        }
        @JavascriptInterface
        public void salvar(final String nome, String base64) {
            final byte[] dados = Base64.decode(base64, Base64.DEFAULT);
            runOnUiThread(new Runnable() {
                public void run() {
                    pendente = dados;
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("application/octet-stream");
                    i.putExtra(Intent.EXTRA_TITLE, nome);
                    try { startActivityForResult(i, SALVAR); } catch (Exception e) { avisar("Não foi possível salvar."); }
                }
            });
        }
    }

    private void avisar(String texto) {
        Toast.makeText(this, texto, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onActivityResult(int pedido, int resultado, Intent dados) {
        Uri uri = (resultado == RESULT_OK && dados != null) ? dados.getData() : null;
        if (pedido == SOM) {
            if (resultado == RESULT_OK && dados != null) {
                Uri selecionado = (Uri) dados.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
                if (selecionado == null) selecionado = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
                getPreferences(MODE_PRIVATE).edit().putString("somNotificacao", selecionado.toString()).apply();
                avisar("Som de notificação atualizado.");
            }
        } else if (pedido == ESCOLHER && retorno != null) {
            retorno.onReceiveValue(uri == null ? null : new Uri[] { uri });
            retorno = null;
        } else if (pedido == SALVAR) {
            if (uri != null && pendente != null) {
                try {
                    OutputStream saida = getContentResolver().openOutputStream(uri);
                    saida.write(pendente);
                    saida.close();
                    avisar("Arquivo salvo.");
                } catch (Exception e) {
                    avisar("Não foi possível salvar.");
                }
            }
            pendente = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (tela.canGoBack()) tela.goBack();
        else moveTaskToBack(true); /* continua ligado para receber avisos */
    }

    @Override
    protected void onResume() {
        super.onResume();
        naTela = true;
        NotificationManager m = avisos();
        if (Build.VERSION.SDK_INT >= 23) {
            for (android.service.notification.StatusBarNotification n : m.getActiveNotifications())
                if (n.getId() != Avisos.ATIVO) m.cancel(n.getId());
        }
    }

    @Override
    protected void onPause() {
        naTela = false;
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopService(new Intent(this, Servico.class));
        avisos().cancel(Avisos.CHAMADA);
        tela.destroy();
        super.onDestroy();
    }
}
