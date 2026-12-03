package com.evangelistapsilva.despertador;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int FUNDO = 0xFF090D16;
    private static final int PEDIDO_VOZ = 7;
    private static final int PEDIDO_NOTIF = 8;
    private static WeakReference<MainActivity> atual = new WeakReference<>(null);

    private WebView web;
    private boolean paginaPronta = false;
    private String alarmePendente = null;
    private TextToSpeech tts;
    private boolean ttsPronto = false;
    private Ringtone toque;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        atual = new WeakReference<>(this);
        mostrarSobreBloqueio();
        getWindow().getDecorView().setBackgroundColor(FUNDO);

        web = new WebView(this);
        web.setBackgroundColor(FUNDO);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);
        web.addJavascriptInterface(new Ponte(), "DespAndroid");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                if (url.startsWith("file:")) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) {
                }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient());
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        setContentView(web);
        ajustarBordas();

        Agenda.canais(this);
        tts = new TextToSpeech(this, st -> {
            if (st == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("pt", "BR"));
                ttsPronto = true;
            }
        });

        alarmePendente = getIntent().getStringExtra("alarme");
        web.loadUrl("file:///android_asset/index.html");
    }

    /** O alerta precisa aparecer por cima da tela de bloqueio e acender a tela. */
    @SuppressWarnings("deprecation")
    private void mostrarSobreBloqueio() {
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
    }

    /** Android 15+ desenha o app por baixo das barras do sistema: afasta a página delas. */
    @SuppressWarnings("deprecation")
    private void ajustarBordas() {
        View conteudo = findViewById(android.R.id.content);
        conteudo.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets b = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                v.setPadding(b.left, b.top, b.right, b.bottom);
            } else {
                v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                        insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        if (Build.VERSION.SDK_INT < 35) {
            getWindow().setStatusBarColor(FUNDO);
            getWindow().setNavigationBarColor(FUNDO);
        }
    }

    /** Chamado pelo receptor do alarme: se o app estiver aberto, mostra o alerta na hora. */
    static void mostrarAlarme(String json) {
        MainActivity a = atual.get();
        if (a == null || json == null) return;
        a.runOnUiThread(() -> a.entregarAlarme(json));
    }

    private void entregarAlarme(String json) {
        if (!paginaPronta || web == null) {
            alarmePendente = json;
            return;
        }
        alarmePendente = null;
        ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).cancel(Agenda.NOTIF_ALARME);
        web.evaluateJavascript("window.__despAlarme&&__despAlarme(" + json + ")", null);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String json = intent.getStringExtra("alarme");
        if (json != null) entregarAlarme(json);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null && paginaPronta) web.evaluateJavascript("window.__despStatus&&__despStatus()", null);
    }

    @Override
    protected void onActivityResult(int pedido, int resultado, Intent dados) {
        super.onActivityResult(pedido, resultado, dados);
        if (pedido != PEDIDO_VOZ || web == null) return;
        String texto = "";
        if (resultado == RESULT_OK && dados != null) {
            ArrayList<String> r = dados.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (r != null && !r.isEmpty()) texto = r.get(0);
        }
        web.evaluateJavascript("window.__despVoz&&__despVoz(" + JSONObject.quote(texto) + ")", null);
    }

    @Override
    public void onRequestPermissionsResult(int pedido, String[] permissoes, int[] resultados) {
        super.onRequestPermissionsResult(pedido, permissoes, resultados);
        if (pedido == PEDIDO_NOTIF) pedirTelaCheia();
    }

    // ---------- permissões dos alarmes ----------
    boolean notificacoesOk() {
        return ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).areNotificationsEnabled();
    }

    boolean telaCheiaOk() {
        if (Build.VERSION.SDK_INT < 34) return true;
        return ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).canUseFullScreenIntent();
    }

    private void ativarAlarmes() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, PEDIDO_NOTIF);
            return;
        }
        if (!notificacoesOk()) {
            Toast.makeText(this, "Ative as notificações do Despertador HPS.", Toast.LENGTH_LONG).show();
            abrirConfig(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            return;
        }
        pedirTelaCheia();
    }

    private void pedirTelaCheia() {
        if (!telaCheiaOk()) {
            Toast.makeText(this, "Permita o alerta em tela cheia para ver o ponto com a tela bloqueada.", Toast.LENGTH_LONG).show();
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) {
            }
            return;
        }
        Agenda.agendarProximo(this);
        if (web != null) web.evaluateJavascript("window.__despStatus&&__despStatus();toast('Alarmes ativos: o alerta toca mesmo com o app fechado.','success')", null);
    }

    @SuppressWarnings("deprecation")
    private void abrirConfig(String acao) {
        try {
            Intent i = new Intent(acao);
            i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(i);
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        }
    }

    // ---------- vibração ----------
    @SuppressWarnings("deprecation")
    private void vibrar(boolean ligar) {
        Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (v == null) return;
        if (!ligar) {
            v.cancel();
            return;
        }
        long[] padrao = {0, 600, 250, 600, 250, 900, 400};
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createWaveform(padrao, 0));
        else v.vibrate(padrao, 0);
    }

    // ---------- som do alarme ----------
    private void som(boolean ligar) {
        if (toque != null) {
            toque.stop();
            toque = null;
        }
        if (!ligar) return;
        toque = RingtoneManager.getRingtone(this, Agenda.toqueAlarme());
        if (toque == null) return;
        toque.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build());
        if (Build.VERSION.SDK_INT >= 28) toque.setLooping(true);
        toque.play();
    }

    @Override
    protected void onDestroy() {
        vibrar(false);
        som(false);
        if (tts != null) tts.shutdown();
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    /** Funções que a página chama (window.DespAndroid). */
    private class Ponte {
        @JavascriptInterface
        public void agendar(String json) {
            Agenda.salvar(MainActivity.this, json);
        }

        @JavascriptInterface
        public boolean alarmesProntos() {
            return notificacoesOk() && telaCheiaOk();
        }

        @JavascriptInterface
        public void ativarAlarmes() {
            runOnUiThread(MainActivity.this::ativarAlarmes);
        }

        @JavascriptInterface
        public void telaAcesa(boolean ligar) {
            runOnUiThread(() -> {
                if (ligar) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }

        @JavascriptInterface
        public void vibrar(boolean ligar) {
            runOnUiThread(() -> MainActivity.this.vibrar(ligar));
        }

        @JavascriptInterface
        public void som(boolean ligar) {
            runOnUiThread(() -> MainActivity.this.som(ligar));
        }

        @JavascriptInterface
        public void falar(String texto) {
            if (ttsPronto) tts.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "resposta");
        }

        @JavascriptInterface
        public void ouvir() {
            runOnUiThread(() -> {
                Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR");
                i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale com o assistente");
                try {
                    startActivityForResult(i, PEDIDO_VOZ);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Reconhecimento de voz indisponível. Use o texto.", Toast.LENGTH_LONG).show();
                    web.evaluateJavascript("window.__despVoz&&__despVoz('')", null);
                }
            });
        }

        @JavascriptInterface
        public void paginaPronta() {
            runOnUiThread(() -> {
                paginaPronta = true;
                if (alarmePendente != null) entregarAlarme(alarmePendente);
            });
        }
    }
}
