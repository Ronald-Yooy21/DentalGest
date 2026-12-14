package com.example.dentalgest;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.view.View;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;
import java.math.BigDecimal;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONException;
import org.json.JSONObject;

abstract class PantallaPaciente extends Activity {
    static final int VERDE = 0xff17654e;
    static final int OSCURO = 0xff094436;
    static final int TEXTO = 0xff263c34;
    long pacienteId;
    LinearLayout contenido;
    TextView estado;
    private boolean destruida, guardando;

    void iniciar(String titulo) {
        pacienteId = getIntent().getLongExtra("paciente_id", 0);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xfff4f9f6);
        LinearLayout pagina = columna();
        pagina.setPadding(dp(16), dp(16), dp(16), dp(16));
        scroll.addView(pagina);
        setContentView(scroll);

        texto(pagina, titulo, 23, OSCURO, true);
        String nombre = getIntent().getStringExtra("paciente_nombre");
        if (nombre != null) texto(pagina, nombre, 15, VERDE, true);
        estado = texto(pagina, "", 14, TEXTO, false);
        contenido = columna();
        pagina.addView(contenido);
        boton(pagina, "Volver", new View.OnClickListener() {
            @Override public void onClick(View v) { onBackPressed(); }
        });
    }

    int dp(int valor) { return Math.round(valor * getResources().getDisplayMetrics().density); }

    LinearLayout columna() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        return panel;
    }

    LinearLayout tarjeta(LinearLayout padre) {
        LinearLayout panel = columna();
        panel.setPadding(dp(14), dp(12), dp(14), dp(12));
        panel.setBackgroundResource(R.drawable.dg_ficha_panel);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10);
        padre.addView(panel, lp);
        return panel;
    }

    TextView texto(LinearLayout padre, String valor, int tam, int color, boolean negrita) {
        TextView vista = new TextView(this);
        vista.setText(valor);
        vista.setTextSize(tam);
        vista.setTextColor(color);
        vista.setPadding(0, dp(3), 0, dp(5));
        if (negrita) vista.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        padre.addView(vista);
        return vista;
    }

    Button boton(LinearLayout padre, String etiqueta, View.OnClickListener accion) {
        Button boton = new Button(this);
        boton.setText(etiqueta);
        boton.setTextColor(0xffffffff);
        boton.setTextSize(15);
        boton.setMinHeight(dp(48));
        boton.setBackgroundResource(R.drawable.dg_boton);
        boton.setOnClickListener(accion);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(7);
        padre.addView(boton, lp);
        return boton;
    }

    EditText campoMonto(LinearLayout padre, String etiqueta, String valor) {
        texto(padre, etiqueta, 14, TEXTO, true);
        EditText campo = new EditText(this);
        campo.setSingleLine(true);
        campo.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        campo.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(11)});
        campo.setText(valor);
        padre.addView(campo);
        return campo;
    }

    interface Resultado { void recibir(JSONObject datos); }

    void consultar(String ruta, final String clave, final Resultado ok, final Runnable reintentar) {
        Api.enviar(this, ruta, null, new Api.Respuesta() {
            @Override public void recibir(JSONObject json, String error) {
                if (!activa()) return;
                if (json != null && json.optJSONArray(clave) != null) {
                    ok.recibir(json);
                } else {
                    estado.setText(error == null ? "La respuesta no tiene " + clave + "." : error);
                    new AlertDialog.Builder(PantallaPaciente.this).setMessage(estado.getText())
                        .setNegativeButton("Cerrar", null)
                        .setPositiveButton("Reintentar", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int cual) { reintentar.run(); }
                        }).show();
                }
            }
        });
    }

    void mutar(String metodo, String ruta, JSONObject datos, final Button accion, final Resultado ok) {
        if (guardando) return;
        guardando = true;
        if (accion != null) accion.setEnabled(false);
        Api.enviar(this, metodo, ruta, datos, new Api.Respuesta() {
            @Override public void recibir(JSONObject json, String error) {
                if (!activa()) return;
                guardando = false;
                if (accion != null) accion.setEnabled(true);
                if (json != null && error == null) {
                    ok.recibir(json);
                } else {
                    aviso(error == null ? "El servidor no confirmo el cambio." : error);
                }
            }
        });
    }

    boolean activa() { return !isFinishing() && !destruida; }

    void aviso(String mensaje) {
        new AlertDialog.Builder(this).setMessage(mensaje).setPositiveButton("Aceptar", null).show();
    }

    void avisoCuerpo() { aviso("No se pudieron preparar los datos."); }

    JSONObject dato(String clave, Object valor) {
        try { return new JSONObject().put(clave, valor); }
        catch (JSONException e) { throw new IllegalArgumentException(e); }
    }

    static BigDecimal monto(String valor) {
        String normal = valor.trim().replace(',', '.');
        if (!normal.matches("[0-9]{1,8}(\\.[0-9]{1,2})?")) return null;
        return new BigDecimal(normal).setScale(2);
    }

    static String fechaVisible(String valor) {
        return valor.length() >= 16 && valor.charAt(4) == '-' ? valor.substring(0, 16) : valor;
    }

    interface FechaElegida { void usar(String fecha); }

    void elegirFechaHora(final FechaElegida destino) {
        final Calendar hoy = Calendar.getInstance(TimeZone.getTimeZone("America/La_Paz"));
        final DatePicker fecha = new DatePicker(this);
        fecha.setCalendarViewShown(false);
        fecha.setMinDate(hoy.getTimeInMillis());
        new AlertDialog.Builder(this).setTitle("Fecha de la cita").setView(fecha)
            .setNegativeButton("Cancelar", null).setPositiveButton("Elegir hora", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int cual) {
                    fecha.clearFocus();
                    elegirHora(fecha.getYear(), fecha.getMonth(), fecha.getDayOfMonth(), destino);
                }
            }).show();
    }

    private void elegirHora(final int anio, final int mes, final int dia, final FechaElegida destino) {
        final TimePicker hora = new TimePicker(this);
        hora.setIs24HourView(true);
        hora.setCurrentHour(9);
        hora.setCurrentMinute(0);
        new AlertDialog.Builder(this).setTitle("Hora de la cita").setView(hora)
            .setNegativeButton("Cancelar", null).setPositiveButton("Aceptar", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int cual) {
                    hora.clearFocus();
                    Calendar cita = Calendar.getInstance(TimeZone.getTimeZone("America/La_Paz"));
                    long ahora = cita.getTimeInMillis();
                    cita.clear();
                    cita.set(anio, mes, dia, hora.getCurrentHour(), hora.getCurrentMinute());
                    if (cita.getTimeInMillis() <= ahora) {
                        aviso("Elige una fecha y hora futuras.");
                        return;
                    }
                    destino.usar(String.format(Locale.US, "%04d-%02d-%02d %02d:%02d",
                        anio, mes + 1, dia, hora.getCurrentHour(), hora.getCurrentMinute()));
                }
            }).show();
    }

    @Override public void onBackPressed() {
        if (!guardando) super.onBackPressed();
    }

    @Override protected void onDestroy() {
        destruida = true;
        super.onDestroy();
    }
}
