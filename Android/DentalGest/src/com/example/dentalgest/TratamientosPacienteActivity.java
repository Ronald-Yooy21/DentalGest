package com.example.dentalgest;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import java.math.BigDecimal;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class TratamientosPacienteActivity extends PantallaPaciente {
    private boolean cargandoCatalogo;

    @Override protected void onCreate(Bundle previo) {
        super.onCreate(previo);
        iniciar("Tratamientos y pagos");
    }

    @Override protected void onResume() {
        super.onResume();
        cargar();
    }

    private void cargar() {
        contenido.removeAllViews();
        if (pacienteId <= 0) { estado.setText("Paciente no valido."); return; }
        estado.setText("Cargando tratamientos...");
        consultar("tratamientos.php?paciente_id=" + pacienteId, "tratamientos", new Resultado() {
            @Override public void recibir(JSONObject datos) {
                JSONArray lista = datos.optJSONArray("tratamientos");
                estado.setText(lista.length() == 0 ? "Todavia no hay tratamientos." : "");
                boton(contenido, "Agregar un nuevo tratamiento", new View.OnClickListener() {
                    @Override public void onClick(View v) { catalogo(null); }
                });
                for (int i = 0; i < lista.length(); i++) {
                    JSONObject tratamiento = lista.optJSONObject(i);
                    if (tratamiento != null) mostrarTratamiento(tratamiento);
                }
            }
        }, new Runnable() { @Override public void run() { cargar(); } });
    }

    private void mostrarTratamiento(final JSONObject tratamiento) {
        final long id = tratamiento.optLong("id");
        boolean finalizado = "finalizado".equals(tratamiento.optString("estado"));
        BigDecimal saldo = monto(tratamiento.optString("saldo_pendiente"));
        boolean deuda = finalizado && saldo != null && saldo.signum() > 0;
        LinearLayout panel = tarjeta(contenido);
        texto(panel, tratamiento.optString("tratamiento"), 19, OSCURO, true);
        texto(panel, finalizado ? "Finalizado" : "En curso", 14, VERDE, true);
        texto(panel, "Costo: Bs " + tratamiento.optString("costo"), 15, 0xffa53a35, false);
        texto(panel, "Pagado: Bs " + tratamiento.optString("total_pagado"), 15, VERDE, false);
        texto(panel, (deuda ? "Deuda pendiente: Bs " : "Saldo: Bs ") + tratamiento.optString("saldo_pendiente"),
              16, deuda ? 0xffa53a35 : 0xff135d9b, true);
        boton(panel, "Ver y Agregar Pagos", new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent intento = new Intent(TratamientosPacienteActivity.this, PagosTratamientoActivity.class);
                intento.putExtra("tratamiento_id", id);
                intento.putExtra("paciente_nombre", getIntent().getStringExtra("paciente_nombre"));
                startActivity(intento);
            }
        });
        
        if (!finalizado) boton(panel, "Finalizar Tratamiento", new View.OnClickListener() {
            @Override public void onClick(final View v) {
                new AlertDialog.Builder(TratamientosPacienteActivity.this).setTitle("Finalizar tratamiento")
                    .setMessage("Puedes seguir registrando pagos si queda saldo pendiente.")
                    .setNegativeButton("Volver", null)
                    .setPositiveButton("Finalizar", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int cual) {
                            mutar("PUT", "tratamientos.php?id=" + id, dato("accion", "finalizar"),
                                (Button) v, new Resultado() {
                                    @Override public void recibir(JSONObject datos) { cargar(); }
                                });
                        }
                    }).show();
            }
        });
    }

    private void catalogo(final JSONObject actual) {
        if (cargandoCatalogo) return;
        cargandoCatalogo = true;
        Api.enviar(this, Api.CATALOGO, null, new Api.Respuesta() {
            @Override public void recibir(JSONObject json, String error) {
                if (!activa()) return;
                cargandoCatalogo = false;
                JSONArray lista = json == null ? null : json.optJSONArray("tratamientos");
                if (lista == null || lista.length() == 0) {
                    aviso(error == null ? "No hay tratamientos disponibles en el catalogo." : error);
                    return;
                }
                formulario(actual, lista);
            }
        });
    }

    private void formulario(final JSONObject actual, JSONArray catalogo) {
        final ArrayList<JSONObject> opciones = new ArrayList<JSONObject>();
        ArrayList<String> nombres = new ArrayList<String>();
        int inicial = 0;
        for (int i = 0; i < catalogo.length(); i++) {
            JSONObject tipo = catalogo.optJSONObject(i);
            if (tipo == null || tipo.optLong("id") <= 0) continue;
            if (actual != null && tipo.optLong("id") == actual.optLong("catalogo_tratamiento_id")) {
                inicial = opciones.size();
            }
            opciones.add(tipo);
            nombres.add(tipo.optString("nombre"));
        }
        if (opciones.isEmpty()) { aviso("Catalogo no valido."); return; }

        ScrollView scroll = new ScrollView(this);
        LinearLayout panel = columna();
        panel.setPadding(dp(16), dp(8), dp(16), dp(12));
        scroll.addView(panel);
        texto(panel, "Tipo de tratamiento", 14, TEXTO, true);
        final Spinner tipos = new Spinner(this);
        ArrayAdapter<String> adaptador = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, nombres);
        adaptador.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        tipos.setAdapter(adaptador);
        tipos.setSelection(inicial);
        panel.addView(tipos);
        final EditText costo = campoMonto(panel, "Costo acordado (Bs)",
            actual == null ? opciones.get(inicial).optString("costo_base") : actual.optString("costo"));
        final EditText pago = actual == null ? campoMonto(panel, "Pago inicial (Bs)", "0.00") : null;
        final int[] seleccion = { inicial };
        tipos.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                if (pos != seleccion[0]) costo.setText(opciones.get(pos).optString("costo_base"));
                seleccion[0] = pos;
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        final String[] cita = { null };
        if (actual == null) {
            final TextView etiquetaCita = texto(panel, "Cita opcional: sin registrar", 14, TEXTO, false);
            boton(panel, "Seleccionar cita", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    elegirFechaHora(new FechaElegida() {
                        @Override public void usar(String fecha) {
                            cita[0] = fecha;
                            etiquetaCita.setText("Cita: " + fecha);
                        }
                    });
                }
            });
            boton(panel, "Quitar cita", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    cita[0] = null;
                    etiquetaCita.setText("Cita opcional: sin registrar");
                }
            });
        }
        final AlertDialog dialogo = new AlertDialog.Builder(this)
            .setTitle(actual == null ? "Nuevo tratamiento" : "Editar tratamiento")
            .setView(scroll).setNegativeButton("Cancelar", null).setPositiveButton("Guardar", null).create();
        dialogo.show();
        final Button guardar = dialogo.getButton(AlertDialog.BUTTON_POSITIVE);
        guardar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                BigDecimal total = monto(costo.getText().toString());
                BigDecimal inicial = pago == null ? null : monto(pago.getText().toString());
                if (total == null || total.signum() <= 0) { costo.setError("Usa un monto mayor que cero."); return; }
                if (pago != null && (inicial == null || inicial.compareTo(total) > 0)) {
                    pago.setError("El pago debe estar entre cero y el costo."); return;
                }
                try {
                    JSONObject cuerpo = new JSONObject();
                    cuerpo.put("catalogo_tratamiento_id", opciones.get(tipos.getSelectedItemPosition()).optLong("id"));
                    cuerpo.put("costo", total.toPlainString());
                    if (actual == null) {
                        cuerpo.put("paciente_id", pacienteId);
                        cuerpo.put("pago_inicial", inicial.toPlainString());
                        if (cita[0] != null) cuerpo.put("fecha_hora_cita", cita[0]);
                    } else {
                        cuerpo.put("accion", "editar");
                    }
                    mutar(actual == null ? "POST" : "PUT", actual == null ? "tratamientos.php"
                        : "tratamientos.php?id=" + actual.optLong("id"), cuerpo, guardar, new Resultado() {
                            @Override public void recibir(JSONObject datos) {
                                dialogo.dismiss();
                                cargar();
                            }
                        });
                } catch (JSONException e) { avisoCuerpo(); }
            }
        });
    }
}
