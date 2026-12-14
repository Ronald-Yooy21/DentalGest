package com.example.dentalgest;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.TimePicker;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class RegistrarPacienteActivity extends Activity {
    private final ArrayList<JSONObject> tratamientos = new ArrayList<JSONObject>();
    private EditText nombres, paterno, materno, ci, celular, costo, pago;
    private Button nacimiento, cita, quitar, registrar, reintentar;
    private TextView edad, saldo, estadoCatalogo;
    private Spinner catalogo;
    private String fechaNacimiento, fechaCita;
    private long seleccionId;
    private boolean guardando;

    @Override protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        setContentView(R.layout.activity_registrar_paciente);
        nombres = campo(R.id.nombres);
        paterno = campo(R.id.paterno);
        materno = campo(R.id.materno);
        ci = campo(R.id.ci);
        celular = campo(R.id.celular);
        costo = campo(R.id.costo);
        pago = campo(R.id.pago);
        nacimiento = (Button) findViewById(R.id.nacimiento);
        cita = (Button) findViewById(R.id.cita);
        quitar = (Button) findViewById(R.id.quitar);
        registrar = (Button) findViewById(R.id.registrar);
        reintentar = (Button) findViewById(R.id.reintentar);
        edad = (TextView) findViewById(R.id.edad);
        saldo = (TextView) findViewById(R.id.saldo);
        estadoCatalogo = (TextView) findViewById(R.id.estadoCatalogo);
        catalogo = (Spinner) findViewById(R.id.catalogo);
        pago.setText("0.00");

        if (estado != null) {
            fechaNacimiento = estado.getString("nacimiento");
            fechaCita = estado.getString("cita");
            seleccionId = estado.getLong("tratamiento");
        }
        actualizarFechas();
        TextWatcher cambios = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int inicio, int cantidad, int despues) {}
            @Override public void onTextChanged(CharSequence s, int inicio, int anterior, int cantidad) {
                actualizarSaldo();
            }
            @Override public void afterTextChanged(Editable e) {}
        };
        costo.addTextChangedListener(cambios);
        pago.addTextChangedListener(cambios);
        cargarCatalogo();
    }

    @Override protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putString("nacimiento", fechaNacimiento);
        estado.putString("cita", fechaCita);
        estado.putLong("tratamiento", seleccionId);
    }

    private EditText campo(int id) {
        return (EditText) findViewById(id);
    }

    private String valor(EditText campo) {
        return campo.getText().toString().trim();
    }

    private void cargarCatalogo() {
        registrar.setEnabled(false);
        reintentar.setVisibility(View.GONE);
        catalogo.setEnabled(false);
        estadoCatalogo.setText("Cargando catálogo…");
        Api.enviar(this, Api.CATALOGO, null, new Api.Respuesta() {
            @Override public void recibir(JSONObject json, String error) {
                if (isFinishing() || isDestroyed()) return;
                JSONArray lista = json == null ? null : json.optJSONArray("tratamientos");
                if (lista == null || lista.length() == 0) {
                    estadoCatalogo.setText(error != null ? error : "El catálogo está vacío o no es válido.");
                    reintentar.setVisibility(View.VISIBLE);
                    return;
                }

                tratamientos.clear();
                ArrayList<String> etiquetas = new ArrayList<String>();
                etiquetas.add("Selecciona un tratamiento");
                int restaurar = 0;
                for (int i = 0; i < lista.length(); i++) {
                    JSONObject item = lista.optJSONObject(i);
                    if (item == null || item.optLong("id", 0) <= 0
                            || monto(item.optString("costo_base")) == null
                            || item.optString("nombre").length() == 0) continue;
                    tratamientos.add(item);
                    etiquetas.add(item.optString("nombre"));
                    if (item.optLong("id") == seleccionId) restaurar = tratamientos.size();
                }
                if (tratamientos.isEmpty()) {
                    estadoCatalogo.setText("El servidor no devolvió tratamientos válidos.");
                    reintentar.setVisibility(View.VISIBLE);
                    return;
                }
                ArrayAdapter<String> adaptador = new ArrayAdapter<String>(RegistrarPacienteActivity.this,
                        android.R.layout.simple_spinner_item, etiquetas);
                adaptador.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                catalogo.setAdapter(adaptador);
                catalogo.setSelection(restaurar);
                catalogo.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                    @Override public void onItemSelected(AdapterView<?> padre, View vista, int pos, long id) {
                        if (pos == 0) {
                            seleccionId = 0;
                            costo.setText("");
                        } else {
                            JSONObject item = tratamientos.get(pos - 1);
                            long nuevoId = item.optLong("id");
                            if (nuevoId != seleccionId) costo.setText(item.optString("costo_base"));
                            seleccionId = nuevoId;
                        }
                        registrar.setEnabled(seleccionId > 0 && !guardando);
                    }
                    @Override public void onNothingSelected(AdapterView<?> padre) {
                        registrar.setEnabled(false);
                    }
                });
                catalogo.setEnabled(true);
                estadoCatalogo.setText("Tratamiento *");
            }
        });
    }

    public void reintentarCatalogo(View vista) {
        cargarCatalogo();
    }

    private static BigDecimal monto(String texto) {
        String normalizado = texto.trim().replace(',', '.');
        if (!normalizado.matches("[0-9]{1,8}(\\.[0-9]{1,2})?")) return null;
        return new BigDecimal(normalizado).setScale(2);
    }

    private void actualizarSaldo() {
        BigDecimal total = monto(valor(costo));
        BigDecimal inicial = monto(valor(pago));
        boolean valido = total != null && total.signum() > 0
                && inicial != null && inicial.compareTo(total) <= 0;
        saldo.setText("Saldo pendiente: " + (valido ? "Bs " + total.subtract(inicial).toPlainString() : "—"));
    }

    private Calendar hoy() {
        return Calendar.getInstance(TimeZone.getTimeZone("America/La_Paz"));
    }

    private String fecha(int a, int m, int d) {
        return String.format(Locale.US, "%04d-%02d-%02d", a, m + 1, d);
    }

    private void actualizarFechas() {
        nacimiento.setText(fechaNacimiento == null ? "Seleccionar fecha de nacimiento *" : fechaNacimiento);
        int anios = 0;
        if (fechaNacimiento != null) {
            Calendar actual = hoy();
            int mesDia = Integer.parseInt(fechaNacimiento.substring(5, 7)) * 100
                    + Integer.parseInt(fechaNacimiento.substring(8, 10));
            int hoyMesDia = (actual.get(Calendar.MONTH) + 1) * 100 + actual.get(Calendar.DAY_OF_MONTH);
            anios = actual.get(Calendar.YEAR) - Integer.parseInt(fechaNacimiento.substring(0, 4));
            if (hoyMesDia < mesDia) anios--;
        }
        edad.setText("Edad: " + (fechaNacimiento == null ? "—" : anios + " años"));
        cita.setText(fechaCita == null ? "Seleccionar fecha y hora" : fechaCita);
        quitar.setVisibility(fechaCita == null ? View.GONE : View.VISIBLE);
    }

    public void elegirNacimiento(View vista) {
        if (guardando) return;
        Calendar actual = hoy();
        int a = fechaNacimiento == null ? actual.get(Calendar.YEAR) - 25 : Integer.parseInt(fechaNacimiento.substring(0, 4));
        int m = fechaNacimiento == null ? actual.get(Calendar.MONTH) : Integer.parseInt(fechaNacimiento.substring(5, 7)) - 1;
        int d = fechaNacimiento == null ? actual.get(Calendar.DAY_OF_MONTH) : Integer.parseInt(fechaNacimiento.substring(8, 10));
        final DatePicker selector = new DatePicker(this);
        selector.setCalendarViewShown(false);
        selector.setMaxDate(actual.getTimeInMillis());
        selector.updateDate(a, m, d);
        new AlertDialog.Builder(this).setTitle("Fecha de nacimiento").setView(selector)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Aceptar", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialogo, int opcion) {
                    selector.clearFocus();
                    fechaNacimiento = fecha(selector.getYear(), selector.getMonth(), selector.getDayOfMonth());
                    actualizarFechas();
                }
            }).show();
    }

    public void elegirCita(View vista) {
        if (guardando) return;
        final DatePicker selector = new DatePicker(this);
        selector.setCalendarViewShown(false);
        Calendar actual = hoy();
        selector.updateDate(actual.get(Calendar.YEAR), actual.get(Calendar.MONTH),
                actual.get(Calendar.DAY_OF_MONTH));
        new AlertDialog.Builder(this).setTitle("Fecha de la cita").setView(selector)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Elegir hora", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialogo, int opcion) {
                    selector.clearFocus();
                    elegirHora(selector.getYear(), selector.getMonth(), selector.getDayOfMonth());
                }
            }).show();
    }

    private void elegirHora(final int anio, final int mes, final int dia) {
        final TimePicker reloj = new TimePicker(this);
        reloj.setIs24HourView(true);
        reloj.setCurrentHour(9);
        reloj.setCurrentMinute(0);
        new AlertDialog.Builder(this).setTitle("Hora de la cita").setView(reloj)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Aceptar", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface dialogo, int opcion) {
                    reloj.clearFocus();
                    int hora = reloj.getCurrentHour();
                    int minuto = reloj.getCurrentMinute();
                    Calendar elegida = hoy();
                    elegida.clear();
                    elegida.set(anio, mes, dia, hora, minuto);
                    if (!elegida.after(hoy())) {
                        aviso("Selecciona una fecha y hora futuras.");
                        return;
                    }
                    fechaCita = fecha(anio, mes, dia)
                        + String.format(Locale.US, " %02d:%02d", hora, minuto);
                    actualizarFechas();
                }
            }).show();
    }

    public void quitarCita(View vista) {
        if (guardando) return;
        fechaCita = null;
        actualizarFechas();
    }

    public void registrar(View vista) {
        if (guardando) return;
        if (valor(nombres).isEmpty()) { nombres.setError("Campo obligatorio"); return; }
        if (valor(paterno).isEmpty()) { paterno.setError("Campo obligatorio"); return; }
        if (!valor(ci).matches("[0-9]{1,20}")) { ci.setError("Escribe solo números"); return; }
        if (fechaNacimiento == null) { aviso("Selecciona la fecha de nacimiento."); return; }
        if (seleccionId <= 0) { aviso("Selecciona un tratamiento."); return; }

        BigDecimal total = monto(valor(costo));
        BigDecimal inicial = monto(valor(pago));
        if (total == null || total.signum() <= 0) {
            costo.setError("Introduce un costo mayor que cero, con hasta dos decimales");
            return;
        }
        if (inicial == null || inicial.compareTo(total) > 0) {
            pago.setError("Introduce un monto entre cero y el costo, con hasta dos decimales");
            return;
        }

        JSONObject cuerpo = new JSONObject();
        try {
            cuerpo.put("nombres", valor(nombres));
            cuerpo.put("apellido_paterno", valor(paterno));
            cuerpo.put("apellido_materno", valor(materno));
            cuerpo.put("ci", valor(ci));
            cuerpo.put("celular", valor(celular));
            cuerpo.put("fecha_nacimiento", fechaNacimiento);
            cuerpo.put("catalogo_tratamiento_id", seleccionId);
            cuerpo.put("costo", total.toPlainString());
            cuerpo.put("pago_inicial", inicial.toPlainString());
            if (fechaCita != null) cuerpo.put("fecha_hora_cita", fechaCita);
        } catch (JSONException e) {
            aviso("No se pudieron preparar los datos.");
            return;
        }

        cambiarEstadoEnvio(true);
        Api.enviar(this, Api.REGISTRO, cuerpo, new Api.Respuesta() {
            @Override public void recibir(JSONObject json, String error) {
                if (isFinishing() || isDestroyed()) return;
                if (error != null || json == null || json.optLong("paciente_id") <= 0) {
                    cambiarEstadoEnvio(false);
                    aviso(error != null ? error : "El servidor no confirmó el registro. Consulta el CI antes de reenviar.");
                    return;
                }
                new AlertDialog.Builder(RegistrarPacienteActivity.this).setTitle("Paciente registrado")
                    .setMessage("Saldo pendiente: Bs " + json.optString("saldo_pendiente"))
                    .setCancelable(false).setPositiveButton("Volver al menú", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface dialogo, int opcion) { finish(); }
                    }).show();
            }
        });
    }

    private void cambiarEstadoEnvio(boolean activo) {
        guardando = activo;
        registrar.setEnabled(!activo && seleccionId > 0);
        registrar.setText(activo ? "Guardando…" : "Registrar");
        View[] campos = {nombres, paterno, materno, ci, celular, costo, pago, nacimiento, cita, quitar, catalogo};
        for (View campo : campos) campo.setEnabled(!activo);
    }

    private void aviso(String mensaje) {
        new AlertDialog.Builder(this).setMessage(mensaje).setPositiveButton("Aceptar", null).show();
    }

    public void volver(View vista) {
        onBackPressed();
    }

    @Override public void onBackPressed() {
        if (!guardando) super.onBackPressed();
    }
}
