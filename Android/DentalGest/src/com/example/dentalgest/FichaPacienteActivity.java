package com.example.dentalgest;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONException;
import org.json.JSONObject;

public class FichaPacienteActivity extends Activity {
    private static final String[] CLAVES = {
        "nombres", "apellido_paterno", "apellido_materno", "ci", "celular", "fecha_nacimiento"
    };
    private final EditText[] campos = new EditText[CLAVES.length];
    private long id;
    private JSONObject paciente;
    private TextView detalle, estado;
    private View editar, formulario, reintentar, guardar;
    private boolean guardando, destruida;

    @Override protected void onCreate(Bundle previo) {
        super.onCreate(previo);
        setContentView(R.layout.activity_ficha_paciente);
        id = getIntent().getLongExtra("paciente_id", 0);
        detalle = (TextView) findViewById(R.id.detallePaciente);
        estado = (TextView) findViewById(R.id.estadoFicha);
        editar = findViewById(R.id.editarPaciente);
        formulario = findViewById(R.id.formularioPaciente);
        reintentar = findViewById(R.id.reintentarFicha);
        guardar = findViewById(R.id.guardarPaciente);
        int[] ids = { R.id.edNombres, R.id.edPaterno, R.id.edMaterno, R.id.edCi, R.id.edCelular, R.id.edNacimiento };
        for (int i = 0; i < ids.length; i++) campos[i] = (EditText) findViewById(ids[i]);
        if (id <= 0) {
            estado.setText("Paciente no valido.");
            return;
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (id > 0 && !guardando && formulario.getVisibility() != View.VISIBLE) cargar();
    }

    private void abrir(Class<?> destino) {
        if (paciente == null || guardando || formulario.getVisibility() == View.VISIBLE) return;
        Intent intento = new Intent(this, destino);
        intento.putExtra("paciente_id", id);
        intento.putExtra("paciente_nombre", dato("nombre_completo"));
        startActivity(intento);
    }

    public void abrirTratamientos(View vista) { abrir(TratamientosPacienteActivity.class); }
    public void abrirCitas(View vista) { abrir(CitasPacienteActivity.class); }

    private String ruta() { return "ficha_paciente.php?id=" + id; }

    private void cargar() {
        estado.setText("Cargando ficha...");
        reintentar.setVisibility(View.GONE);
        Api.enviar(this, ruta(), null, new Api.Respuesta() {
            @Override public void recibir(JSONObject json, String error) {
                if (isFinishing() || destruida) return;
                if (!mostrar(json)) {
                    estado.setText(error == null ? "La ficha no llego correctamente." : error);
                    reintentar.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private boolean mostrar(JSONObject json) {
        JSONObject resultado = json == null ? null : json.optJSONObject("paciente");
        if (resultado == null) return false;
        paciente = resultado;
        ((TextView) findViewById(R.id.nombreFicha)).setText(dato("nombre_completo"));
        ((TextView) findViewById(R.id.ciFicha)).setText("CI " + dato("ci"));
        ((TextView) findViewById(R.id.saldoFicha)).setText("Saldo pendiente: Bs " + dato("saldo_total_pendiente"));
        ((TextView) findViewById(R.id.citaFicha)).setText("Proxima cita: " + PantallaPaciente.fechaVisible(dato("proxima_cita")));
        detalle.setText("Celular: " + dato("celular") + "\nNacimiento: " + dato("fecha_nacimiento")
            + "\nEdad: " + dato("edad") + " años");
        findViewById(R.id.resumenFicha).setVisibility(View.VISIBLE);
        estado.setText("");
        editar.setVisibility(View.VISIBLE);
        formulario.setVisibility(View.GONE);
        return true;
    }

    private String dato(String clave) {
        return paciente.isNull(clave) || paciente.optString(clave).length() == 0
            ? "Sin registrar" : paciente.optString(clave);
    }

    public void editarPaciente(View vista) {
        for (int i = 0; i < CLAVES.length; i++) {
            campos[i].setText(paciente.isNull(CLAVES[i]) ? "" : paciente.optString(CLAVES[i]));
        }
        editar.setVisibility(View.GONE);
        findViewById(R.id.resumenFicha).setVisibility(View.GONE);
        formulario.setVisibility(View.VISIBLE);
        campos[0].requestFocus();
    }

    public void cancelarEdicion(View vista) {
        if (guardando) return;
        formulario.setVisibility(View.GONE);
        findViewById(R.id.resumenFicha).setVisibility(View.VISIBLE);
        editar.setVisibility(View.VISIBLE);
    }

    public void guardarPaciente(View vista) {
        if (guardando) return;
        String[] valores = new String[campos.length];
        for (int i = 0; i < campos.length; i++) valores[i] = campos[i].getText().toString().trim();
        if (valores[0].length() == 0 || valores[1].length() == 0) {
            campos[valores[0].length() == 0 ? 0 : 1].setError("Campo obligatorio");
            return;
        }
        if (!valores[3].matches("[0-9]{1,20}")) {
            campos[3].setError("Escribe solo numeros");
            return;
        }

        SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        formato.setTimeZone(TimeZone.getTimeZone("America/La_Paz"));
        formato.setLenient(false);
        Date fecha = formato.parse(valores[5], new ParsePosition(0));
        if (fecha == null || !valores[5].matches("[1-9][0-9]{3}-[0-9]{2}-[0-9]{2}")
                || !formato.format(fecha).equals(valores[5]) || fecha.after(new Date())) {
            campos[5].setError("Usa una fecha valida en formato AAAA-MM-DD");
            return;
        }

        JSONObject cuerpo = new JSONObject();
        try {
            for (int i = 0; i < CLAVES.length; i++) cuerpo.put(CLAVES[i], valores[i]);
        } catch (JSONException e) {
            aviso("No se pudieron preparar los cambios.");
            return;
        }

        estadoEnvio(true);
        Api.enviar(this, "PUT", ruta(), cuerpo, new Api.Respuesta() {
            @Override public void recibir(JSONObject json, String error) {
                if (isFinishing() || destruida) return;
                estadoEnvio(false);
                if (mostrar(json)) {
                    estado.setText("Cambios guardados.");
                } else {
                    aviso(error == null ? "El servidor no confirmo los cambios. Vuelve a consultar la ficha." : error);
                }
            }
        });
    }

    private void estadoEnvio(boolean activo) {
        guardando = activo;
        guardar.setEnabled(!activo);
        for (EditText campo : campos) campo.setEnabled(!activo);
        estado.setText(activo ? "Guardando..." : "");
    }

    private void aviso(String mensaje) {
        new AlertDialog.Builder(this).setMessage(mensaje).setPositiveButton("Aceptar", null).show();
    }

    public void reintentarFicha(View vista) { cargar(); }
    public void volver(View vista) { onBackPressed(); }

    @Override public void onBackPressed() {
        if (!guardando) super.onBackPressed();
    }

    @Override protected void onDestroy() {
        destruida = true;
        super.onDestroy();
    }
}
