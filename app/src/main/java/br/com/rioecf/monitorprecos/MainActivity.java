package br.com.rioecf.monitorprecos;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.CookieHandler;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {

    private static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private static final int MAX_BYTES = 8 * 1024 * 1024;

    private WebView web;
    private boolean carregado = false;
    private String linkPendente = null;
    private final ExecutorService pool = Executors.newFixedThreadPool(3);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (Build.VERSION.SDK_INT >= 21) getWindow().setStatusBarColor(Color.parseColor("#0f766e"));
        CookieHandler.setDefault(new CookieManager(null, CookiePolicy.ACCEPT_ALL));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                carregado = true;
                entregarLink();
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String u = request.getUrl().toString();
                if (u.startsWith("file:")) return false;
                abrirExterno(u);
                return true;
            }
        });
        web.addJavascriptInterface(new Ponte(), "Android");
        setContentView(web);
        lerIntent(getIntent());
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        lerIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (carregado) web.evaluateJavascript("window.aoVoltar && aoVoltar()", null);
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.voltar ? voltar() : false", valor -> {
            if (!"true".equals(valor)) MainActivity.super.onBackPressed();
        });
    }

    private void lerIntent(Intent intent) {
        if (intent == null) return;
        String texto = null;
        if (Intent.ACTION_SEND.equals(intent.getAction())) {
            texto = intent.getStringExtra(Intent.EXTRA_TEXT);
        } else if (Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            texto = intent.getData().toString();
        }
        if (texto != null) {
            linkPendente = texto;
            entregarLink();
        }
    }

    private void entregarLink() {
        if (!carregado || linkPendente == null) return;
        String js = "window.receberLink && receberLink(" + JSONObject.quote(linkPendente) + ")";
        linkPendente = null;
        web.evaluateJavascript(js, null);
    }

    private void abrirExterno(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "Não foi possível abrir o link", Toast.LENGTH_SHORT).show();
        }
    }

    private File arquivoDados() {
        return new File(getFilesDir(), "dados.json");
    }

    /** Baixa a página seguindo redirecionamentos. Retorna {html, url final}. */
    static String[] baixar(String endereco) throws IOException {
        String url = endereco;
        for (int i = 0; i < 8; i++) {
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(20000);
            c.setReadTimeout(25000);
            c.setRequestProperty("User-Agent", UA);
            c.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
            c.setRequestProperty("Accept-Language", "pt-BR,pt;q=0.9,en;q=0.8");
            int code = c.getResponseCode();
            if (code >= 300 && code < 400) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null) throw new IOException("Redirecionamento sem destino");
                url = new URL(new URL(url), loc).toString();
                continue;
            }
            if (code == 403 || code == 429 || code == 503) {
                c.disconnect();
                throw new IOException("A loja bloqueou o acesso (HTTP " + code + "). Tente de novo mais tarde.");
            }
            if (code >= 400) {
                c.disconnect();
                throw new IOException("A página respondeu HTTP " + code + ".");
            }
            Charset cs = Charset.forName("UTF-8");
            String ct = c.getContentType();
            if (ct != null) {
                Matcher m = Pattern.compile("charset=([\\w-]+)", Pattern.CASE_INSENSITIVE).matcher(ct);
                if (m.find()) {
                    try { cs = Charset.forName(m.group(1)); } catch (Exception ignored) { }
                }
            }
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n, total = 0;
                while ((n = in.read(buf)) > 0 && total < MAX_BYTES) {
                    out.write(buf, 0, n);
                    total += n;
                }
                return new String[]{new String(out.toByteArray(), cs), url};
            } finally {
                c.disconnect();
            }
        }
        throw new IOException("Redirecionamentos demais");
    }

    /** Funções que a tela (JavaScript) chama como Android.xxx(). */
    private class Ponte {

        @JavascriptInterface
        public void fetch(final String id, final String url) {
            pool.execute(() -> {
                String resposta;
                try {
                    String[] r = baixar(url);
                    resposta = "{\"ok\":true,\"html\":" + JSONObject.quote(r[0]) + ",\"url\":" + JSONObject.quote(r[1]) + "}";
                } catch (Exception e) {
                    String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                    if (e instanceof java.net.UnknownHostException) msg = "Sem internet ou endereço inválido.";
                    if (e instanceof java.net.SocketTimeoutException) msg = "A loja demorou demais para responder.";
                    resposta = "{\"ok\":false,\"erro\":" + JSONObject.quote(msg) + "}";
                }
                final String js = "window.__fetchDone(" + JSONObject.quote(id) + "," + resposta + ")";
                web.post(() -> web.evaluateJavascript(js, null));
            });
        }

        @JavascriptInterface
        public void save(String json) {
            File tmp = new File(getFilesDir(), "dados.json.tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(json.getBytes("UTF-8"));
                out.getFD().sync();
            } catch (IOException e) {
                return;
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.renameTo(arquivoDados());
        }

        @JavascriptInterface
        public String load() {
            File f = arquivoDados();
            if (!f.exists()) return "";
            try (FileInputStream in = new FileInputStream(f)) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                return new String(out.toByteArray(), "UTF-8");
            } catch (IOException e) {
                return "";
            }
        }

        @JavascriptInterface
        public String clipboard() {
            try {
                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData clip = cm.getPrimaryClip();
                if (clip == null || clip.getItemCount() == 0) return "";
                CharSequence t = clip.getItemAt(0).coerceToText(MainActivity.this);
                return t == null ? "" : t.toString();
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public void openUrl(String url) {
            runOnUiThread(() -> abrirExterno(url));
        }

        @JavascriptInterface
        public void share(String texto) {
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_SUBJECT, "Backup - Monitor de Preços");
                i.putExtra(Intent.EXTRA_TEXT, texto);
                startActivity(Intent.createChooser(i, "Enviar backup"));
            });
        }
    }
}
