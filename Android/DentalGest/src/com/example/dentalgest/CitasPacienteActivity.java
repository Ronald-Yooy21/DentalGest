package com.example.dentalgest;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class CitasPacienteActivity extends PantallaPaciente {
    @Override protected void onCreate(Bundle previo) {
        super.onCreate(previo);
        iniciar("Citas del paciente");
        cargar();
    }

    private void cargar() {
        contenido.removeAllViews();
        if (pacienteId <= 0) { estado.setText("Paciente no valido."); return; }
        estado.setText("Cargando citas...");
        final String ruta = "citas.php?paciente_id=" + pacienteId;
        consultar(ruta + "&vista=proximas", "citas", new Resultado() {
            @Override public void recibir(JSONObject proximas) {
                final JSONArray listaProximas = proximas.optJSONArray("citas");
                consultar(ruta, "citas", new Resultado() {
                    @Override public void recibir(JSONObject historial) {
                        mostrar(listaProximas, historial.optJSONArray("citas"));
                    }
                }, reintento());
            }
        }, reintento());
    }

    private Runnable reintento() {
        return new Runnable() { @Override public void run() { cargar(); } };
    }

    private void mostrar(JSONArray proximas, JSONArray historial) {
        estado.setText("");
        boton(contenido, "Programar Nueva Cita", new View.OnClickListener() {
            @Override public void onClick(View v) { editarFecha(0, (Button) v); }
        });
        texto(contenido, "Proximas citas", 19, OSCURO, true);
        if (proximas.length() == 0) texto(contenido, "No hay citas programadas.", 15, TEXTO, false);
        for (int i = 0; i < proximas.length(); i++) {
            JSONObject cita = proximas.optJSONObject(i);
            if (cita != null) mostrarCita(cita, true);
        }
        texto(contenido, "Historial", 19, OSCURO, true);
        if (historial.length() == 0) texto(contenido, "No hay citas en el historial.", 15, TEXTO, false);
        for (int i = 0; i < historial.length(); i++) {
            JSONObject cita = historial.optJSONObject(i);
            if (cita != null) mostrarCita(cita, false);
        }
    }

    private void mostrarCita(JSONObject cita, boolean futura) {
        final long id = cita.optLong("id");
        LinearLayout panel = tarjeta(contenido);
        texto(panel, fechaVisible(cita.optString("fecha_hora")), 17, OSCURO, true);
        String etiqueta = futura ? "Programada"
            : ("cancelada".equals(cita.optString("estado")) ? "Cancelada" : "Fecha pasada");
        texto(panel, etiqueta, 14, TEXTO, false);
        if (!futura || id <= 0) return;

        boton(panel, "Reprogramar", new View.OnClickListener() {
            @Override public void onClick(View v) { editarFecha(id, (Button) v); }
        });
        boton(panel, "Cancelar cita", new View.OnClickListener() {
            @Override public void onClick(final View v) {
                new AlertDialog.Builder(CitasPacienteActivity.this).setTitle("Cancelar cita")
                    .setMessage("La cita quedara marcada como cancelada en el historial.")
                    .setNegativeButton("Volver", null)
                    .setPositiveButton("Cancelar cita", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int cual) {
                            mutar("PUT", "citas.php?id=" + id, dato("accion", "cancelar"), (Button) v, actualizar());
                        }
                    }).show();
            }
        });
    }

    private Resultado actualizar() {
        return new Resultado() { @Override public void recibir(JSONObject datos) { cargar(); } };
    }

    private void editarFecha(final long id, final Button boton) {
        elegirFechaHora(new FechaElegida() {
            @Override public void usar(String fecha) {
                try {
                    JSONObject datos = dato("fecha_hora", fecha);
                    if (id == 0) {
                        datos.put("paciente_id", pacienteId);
                        mutar("POST", "citas.php", datos, boton, actualizar());
                    } else {
                        datos.put("accion", "reprogramar");
                        mutar("PUT", "citas.php?id=" + id, datos, boton, actualizar());
                    }
                } catch (JSONException e) { avisoCuerpo(); }
            }
        });
    }
}
