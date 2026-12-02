package sv.saldotigo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Abre Mi Tigo web dentro de la app. Tú inicias sesión (la app nunca ve tu clave) y la app
 * lee el texto de la página de consumos para sacar tus paquetes.
 *
 * Con EXTRA_AUTO vuelve a abrir la última página y lee sola; cuando encuentra los paquetes se cierra.
 */
public class TigoWebActivity extends Activity {

    static final String EXTRA_AUTO = "auto";
    static final String URL_INICIO = "https://mi.tigo.com.sv/ingresar";

    private static final String HOST_MI_TIGO = "mi.tigo.com.sv";
    private static final long CADA_MS = 3000L;
    private static final int INTENTOS_MAX = 14;
    private static final int LOG_MAX = 40;
    private static final String JS_TEXTO =
            "(function(){return document.body ? document.body.innerText : '';})()";

    private WebView web;
    private TextView estado;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean auto;
    private boolean termino;
    private int intentos;
    /** Registro corto de lo que pasa en la página (sin parámetros de las direcciones). */
    private final List<String> registro = new ArrayList<>();

    private final Runnable sondeo = new Runnable() {
        @Override
        public void run() {
            if (termino || isFinishing()) {
                return;
            }
            intentos++;
            String url = web.getUrl();
            if (esLogin(url)) {
                // La sesión venció: se deja la pantalla para que inicies sesión tú.
                auto = false;
                estado.setText(R.string.web_estado_sesion);
                return;
            }
            if (esMiTigo(url)) {
                leerPagina(false);
            }
            if (termino) {
                return;
            }
            if (intentos >= INTENTOS_MAX) {
                auto = false;
                estado.setText(R.string.web_estado_no_encontre);
            } else {
                handler.postDelayed(this, CADA_MS);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_web);
        setTitle(R.string.web_titulo);

        web = findViewById(R.id.web);
        estado = findViewById(R.id.web_estado);

        String guardada = SaldoStore.urlWeb(this);
        auto = getIntent().getBooleanExtra(EXTRA_AUTO, false) && guardada != null;
        estado.setText(auto ? R.string.web_estado_auto : R.string.web_estado_inicio);

        findViewById(R.id.web_cerrar).setOnClickListener(v -> finish());
        findViewById(R.id.web_leer).setOnClickListener(v -> leerPagina(true));
        findViewById(R.id.web_detalles).setOnClickListener(v -> mostrarDetalles());

        configurarWeb();
        web.loadUrl(guardada != null ? guardada : URL_INICIO);
        if (auto) {
            handler.postDelayed(sondeo, CADA_MS);
        }
    }

    private void configurarWeb() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        // Como Chrome: deja pasar imágenes http dentro de https, pero sigue bloqueando scripts http.
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        // Algunos botones de inicio de sesión abren la página en una ventana nueva.
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        anotar("WebView: " + s.getUserAgentString());

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (!request.isForMainFrame()) {
                    return false;
                }
                Uri u = request.getUrl();
                if (esTigo(u)) {
                    return false;
                }
                abrirFuera(u);
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                anotar("cargando " + corto(url));
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                anotar("listo " + corto(url));
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                anotar("ERROR " + error.getErrorCode() + " " + error.getDescription() + " en "
                        + corto(request.getUrl() == null ? null : request.getUrl().toString()));
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse respuesta) {
                anotar("HTTP " + respuesta.getStatusCode() + " en "
                        + corto(request.getUrl() == null ? null : request.getUrl().toString()));
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                anotar("SSL rechazado en " + corto(error.getUrl()));
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage m) {
                ConsoleMessage.MessageLevel nivel = m.messageLevel();
                if (nivel == ConsoleMessage.MessageLevel.ERROR || nivel == ConsoleMessage.MessageLevel.WARNING) {
                    anotar("JS " + recortar(m.message(), 160) + " (" + corto(m.sourceId()) + ":" + m.lineNumber() + ")");
                }
                return false;
            }

            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                final WebView temporal = new WebView(TigoWebActivity.this);
                temporal.setWebViewClient(new WebViewClient() {
                    private boolean usado;

                    private void ir(String url) {
                        if (usado || url == null || url.startsWith("about:")) {
                            return;
                        }
                        usado = true;
                        anotar("ventana nueva " + corto(url));
                        Uri u = Uri.parse(url);
                        if (esTigo(u)) {
                            web.loadUrl(url);
                        } else {
                            abrirFuera(u);
                        }
                        handler.post(temporal::destroy);
                    }

                    @Override
                    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                        ir(request.getUrl() == null ? null : request.getUrl().toString());
                        return true;
                    }

                    @Override
                    public void onPageStarted(WebView v, String url, Bitmap favicon) {
                        ir(url);
                    }
                });
                WebView.WebViewTransport transporte = (WebView.WebViewTransport) resultMsg.obj;
                transporte.setWebView(temporal);
                resultMsg.sendToTarget();
                return true;
            }
        });
    }

    /** Otras direcciones se abren en el navegador, no aquí, para no leer páginas ajenas. */
    private void abrirFuera(Uri u) {
        anotar("abrí fuera " + corto(u == null ? null : u.toString()));
        if (u != null && "https".equalsIgnoreCase(u.getScheme())) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, u));
            } catch (ActivityNotFoundException ignorar) {
                // no hay navegador
            }
        }
    }

    private void anotar(String linea) {
        registro.add(linea);
        while (registro.size() > LOG_MAX) {
            registro.remove(0);
        }
    }

    private void mostrarDetalles() {
        StringBuilder sb = new StringBuilder();
        sb.append(corto(web.getUrl())).append("\n");
        for (String l : registro) {
            sb.append("\n").append(l);
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.web_detalles_titulo)
                .setMessage(sb.toString())
                .setPositiveButton(R.string.web_aceptar, null)
                .show();
    }

    /** Solo servidor y ruta: sin parámetros, que pueden traer códigos de sesión. */
    private static String corto(String url) {
        if (url == null || url.isEmpty()) {
            return "(vacío)";
        }
        Uri u = Uri.parse(url);
        if (u.getHost() == null) {
            return recortar(url, 40);
        }
        String ruta = u.getPath() == null ? "" : u.getPath();
        return recortar(u.getHost() + ruta, 80);
    }

    private static String recortar(String texto, int max) {
        if (texto == null) {
            return "";
        }
        String t = texto.replaceAll("\\s+", " ").trim();
        return t.length() > max ? t.substring(0, max) + "…" : t;
    }

    /** Lee el texto de la página actual y, si trae paquetes, los guarda. */
    private void leerPagina(boolean manual) {
        final String url = web.getUrl();
        if (!esMiTigo(url)) {
            if (manual) {
                Toast.makeText(this, R.string.web_ve_a_mi_tigo, Toast.LENGTH_LONG).show();
            }
            return;
        }
        web.evaluateJavascript(JS_TEXTO, valor -> procesar(valor, manual, url));
    }

    private void procesar(String valor, boolean manual, String url) {
        if (termino || isFinishing() || isDestroyed()) {
            return;
        }
        String texto = JsText.decode(valor);
        List<PaquetesParser.Paquete> lista = PaquetesParser.leer(texto, System.currentTimeMillis());
        if (!lista.isEmpty()) {
            termino = true;
            SaldoStore.guardarPaquetes(this, lista);
            String guardable = urlParaGuardar(url);
            if (guardable != null) {
                SaldoStore.guardarUrlWeb(this, guardable);
            }
            SaldoWidget.actualizarTodos(this);
            Toast.makeText(this, getString(R.string.web_ok, lista.size()), Toast.LENGTH_LONG).show();
            finish();
        } else if (manual) {
            String vista = texto.replaceAll("\\s+", " ").trim();
            if (vista.length() > 500) {
                vista = vista.substring(0, 500) + "…";
            }
            new AlertDialog.Builder(this)
                    .setTitle(R.string.web_nada_titulo)
                    .setMessage(getString(R.string.web_nada_mensaje, vista))
                    .setPositiveButton(R.string.web_aceptar, null)
                    .show();
        }
    }

    /** Guarda solo la dirección sin parámetros, y nunca la de inicio de sesión. */
    private static String urlParaGuardar(String url) {
        if (url == null) {
            return null;
        }
        Uri u = Uri.parse(url);
        String ruta = u.getPath() == null ? "/" : u.getPath();
        if (ruta.startsWith("/ingresar")) {
            return null;
        }
        return "https://" + HOST_MI_TIGO + ruta;
    }

    private static boolean esMiTigo(String url) {
        if (url == null) {
            return false;
        }
        Uri u = Uri.parse(url);
        return "https".equalsIgnoreCase(u.getScheme()) && HOST_MI_TIGO.equalsIgnoreCase(u.getHost());
    }

    private static boolean esLogin(String url) {
        if (url == null) {
            return false;
        }
        String host = Uri.parse(url).getHost();
        if (host == null) {
            return false;
        }
        host = host.toLowerCase(Locale.ROOT);
        return host.startsWith("login.") && host.endsWith("tigo.com");
    }

    private static boolean esTigo(Uri u) {
        if (u == null || !"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null) {
            return false;
        }
        String h = u.getHost().toLowerCase(Locale.ROOT);
        return h.equals("tigo.com") || h.endsWith(".tigo.com")
                || h.equals("tigo.com.sv") || h.endsWith(".tigo.com.sv");
    }

    @Override
    protected void onPause() {
        // Guarda la sesión para no tener que iniciar sesión cada vez.
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        web.stopLoading();
        web.destroy();
        super.onDestroy();
    }
}
