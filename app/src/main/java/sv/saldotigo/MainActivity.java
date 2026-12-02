package sv.saldotigo;

import android.Manifest;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Pantalla para dar permisos, conectar con Mi Tigo, elegir paquetes y poner el widget. */
public class MainActivity extends Activity {

    private static final int PEDIR_PERMISOS = 10;

    private TextView tvCantidad;
    private TextView tvDetalle;
    private TextView tvEstado;
    private TextView tvPermisoUso;
    private TextView tvPermisoTel;
    private TextView tvRespuesta;
    private TextView tvTituloPaquetes;
    private ProgressBar barra;
    private Button btnPermisoUso;
    private Button btnPermisoTel;
    private Button btnConsultar;
    private EditText etCodigo;
    private EditText etMegas;
    private EditText etVence;
    private RadioButton rbGb;
    private CheckBox cbNuevo;
    private LinearLayout cardPaquetes;
    private LinearLayout llPaquetes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvCantidad = findViewById(R.id.tv_cantidad);
        tvDetalle = findViewById(R.id.tv_detalle);
        tvEstado = findViewById(R.id.tv_estado);
        tvPermisoUso = findViewById(R.id.tv_permiso_uso);
        tvPermisoTel = findViewById(R.id.tv_permiso_tel);
        tvRespuesta = findViewById(R.id.tv_respuesta);
        tvTituloPaquetes = findViewById(R.id.tv_titulo_paquetes);
        barra = findViewById(R.id.barra);
        btnPermisoUso = findViewById(R.id.btn_permiso_uso);
        btnPermisoTel = findViewById(R.id.btn_permiso_tel);
        btnConsultar = findViewById(R.id.btn_consultar);
        etCodigo = findViewById(R.id.et_codigo);
        etMegas = findViewById(R.id.et_megas);
        etVence = findViewById(R.id.et_vence);
        rbGb = findViewById(R.id.rb_gb);
        cbNuevo = findViewById(R.id.cb_nuevo);
        cardPaquetes = findViewById(R.id.card_paquetes);
        llPaquetes = findViewById(R.id.ll_paquetes);

        etCodigo.setText(SaldoStore.codigoUssd(this));

        findViewById(R.id.btn_cod_611).setOnClickListener(v -> etCodigo.setText("*611#"));
        findViewById(R.id.btn_cod_123).setOnClickListener(v -> etCodigo.setText("*123#"));
        btnPermisoUso.setOnClickListener(v -> abrirPermisoUso());
        btnPermisoTel.setOnClickListener(v -> pedirPermisosTelefono());
        btnConsultar.setOnClickListener(v -> consultarTigo());
        findViewById(R.id.btn_guardar).setOnClickListener(v -> guardarManual());
        findViewById(R.id.btn_widget).setOnClickListener(v -> ponerWidget());
        findViewById(R.id.btn_web).setOnClickListener(v -> startActivity(new Intent(this, TigoWebActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refrescarPantalla();
        SaldoWidget.actualizarTodos(this);
    }

    private void refrescarPantalla() {
        SaldoStore.Estado e = SaldoStore.leer(this);
        pintarTarjeta(e);
        pintarPaquetes(e);

        boolean uso = UsoDatos.tienePermiso(this);
        tvPermisoUso.setText(uso ? R.string.permiso_uso_ok : R.string.permiso_uso_falta);
        btnPermisoUso.setVisibility(uso ? View.GONE : View.VISIBLE);

        boolean tel = permisosTelefonoListos();
        tvPermisoTel.setText(tel ? R.string.permiso_tel_ok : R.string.permiso_tel_falta);
        btnPermisoTel.setVisibility(tel ? View.GONE : View.VISIBLE);

        String r = SaldoStore.respuesta(this);
        if (r == null || r.isEmpty()) {
            tvRespuesta.setText(R.string.respuesta_vacia);
        } else {
            tvRespuesta.setText(getString(R.string.respuesta_de_tigo,
                    Formato.hora(SaldoStore.respuestaTiempo(this)), r));
        }
        btnConsultar.setEnabled(!e.consultando);
    }

    /** La tarjeta azul de arriba con lo que te queda. */
    private void pintarTarjeta(SaldoStore.Estado e) {
        if (e.ilimitado) {
            tvCantidad.setText(R.string.ilimitado);
        } else if (e.base >= 0) {
            tvCantidad.setText(Formato.bytes(e.restante));
        } else {
            tvCantidad.setText(R.string.sin_datos);
        }
        tvDetalle.setText(e.hayDatos ? Textos.detalle(this, e) : "");
        int porcentaje = e.porcentaje();
        barra.setVisibility(porcentaje >= 0 ? View.VISIBLE : View.GONE);
        if (porcentaje >= 0) {
            barra.setProgress(porcentaje);
        }
        tvEstado.setText(Textos.estadoLargo(this, e));
    }

    /** Una casilla por paquete leído de Mi Tigo: marcas cuáles suman en el widget. */
    private void pintarPaquetes(SaldoStore.Estado e) {
        llPaquetes.removeAllViews();
        boolean hay = !e.paquetes.isEmpty();
        tvTituloPaquetes.setVisibility(hay ? View.VISIBLE : View.GONE);
        cardPaquetes.setVisibility(hay ? View.VISIBLE : View.GONE);
        for (final PaquetesParser.Paquete p : e.paquetes) {
            CheckBox cb = new CheckBox(this);
            cb.setText(getString(R.string.paquete_linea, p.nombre,
                    Formato.bytes(p.restante), Formato.bytes(p.total)));
            cb.setChecked(p.incluido);
            cb.setOnCheckedChangeListener((boton, marcado) -> {
                SaldoStore.cambiarInclusion(this, p.nombre, marcado);
                pintarTarjeta(SaldoStore.leer(this));
                SaldoWidget.actualizarTodos(this);
            });
            llPaquetes.addView(cb);
        }
    }

    private boolean permisosTelefonoListos() {
        boolean llamar = checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
        boolean telefono = !UsoDatos.necesitaPermisoTelefono()
                || checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED;
        return llamar && telefono;
    }

    private void pedirPermisosTelefono() {
        List<String> faltan = new ArrayList<>();
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            faltan.add(Manifest.permission.CALL_PHONE);
        }
        if (UsoDatos.necesitaPermisoTelefono()
                && checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED) {
            faltan.add(Manifest.permission.READ_PHONE_STATE);
        }
        if (faltan.isEmpty()) {
            refrescarPantalla();
            return;
        }
        requestPermissions(faltan.toArray(new String[0]), PEDIR_PERMISOS);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PEDIR_PERMISOS && !permisosTelefonoListos()) {
            aviso(R.string.permiso_negado);
        }
        refrescarPantalla();
        SaldoWidget.actualizarTodos(this);
    }

    private void abrirPermisoUso() {
        try {
            startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            aviso(R.string.busca_la_app);
        } catch (ActivityNotFoundException ex) {
            aviso(R.string.no_se_pudo_abrir_ajustes);
        }
    }

    private void consultarTigo() {
        String codigo = etCodigo.getText().toString().trim();
        if (codigo.isEmpty()) {
            aviso(R.string.escribe_codigo);
            return;
        }
        SaldoStore.guardarCodigo(this, codigo);
        if (!ConsultaUssd.tienePermiso(this)) {
            pedirPermisosTelefono();
            return;
        }
        btnConsultar.setEnabled(false);
        tvEstado.setText(R.string.consultando);
        ConsultaUssd.consultar(this, (ok, mensaje) -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show();
            refrescarPantalla();
        });
    }

    private void guardarManual() {
        String texto = etMegas.getText().toString().trim();
        boolean enGb = rbGb.isChecked();
        double valor = SaldoParser.numeroDecimal(texto, enGb);
        if (valor < 0) {
            aviso(R.string.escribe_cantidad);
            return;
        }
        long bytes = Math.round(valor * (enGb ? SaldoParser.GB : SaldoParser.MB));
        SaldoStore.guardarManual(this, bytes, etVence.getText().toString().trim(), cbNuevo.isChecked());
        etMegas.setText("");
        cbNuevo.setChecked(false);
        aviso(R.string.guardado);
        refrescarPantalla();
        SaldoWidget.actualizarTodos(this);
    }

    private void ponerWidget() {
        AppWidgetManager manager = AppWidgetManager.getInstance(this);
        boolean pedido = false;
        if (manager != null && manager.isRequestPinAppWidgetSupported()) {
            pedido = manager.requestPinAppWidget(new ComponentName(this, SaldoWidget.class), null, null);
        }
        if (!pedido) {
            aviso(R.string.widget_manual);
        }
    }

    private void aviso(int texto) {
        Toast.makeText(this, texto, Toast.LENGTH_LONG).show();
    }
}
