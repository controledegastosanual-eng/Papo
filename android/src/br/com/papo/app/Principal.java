package br.com.papo.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.webkit.*;
import android.widget.Toast;
import java.io.OutputStream;

public class Principal extends Activity {
    private static final String SITE = "https://controledegastosanual-eng.github.io/Papo/";
    private static final int ESCOLHER = 1, SALVAR = 2;
    private WebView tela;
    private ValueCallback<Uri[]> retorno;
    private byte[] pendente;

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

    private class Ponte {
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
        if (pedido == ESCOLHER && retorno != null) {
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
        else super.onBackPressed();
    }
}
