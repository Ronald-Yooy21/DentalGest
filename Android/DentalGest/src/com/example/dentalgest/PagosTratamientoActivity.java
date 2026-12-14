package com.example.dentalgest;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.math.BigDecimal;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class PagosTratamientoActivity extends PantallaPaciente {
    private long tratamientoId;

    @Override protected void onCreate(Bundle previo) {
        super.onCreate(previo);
        iniciar("Pagos del tratamiento");
        tratamientoId = getIntent().getLongExtra("tratamiento_id", 0);
        cargar();
    }

    private void cargar() {
        contenido.removeAllViews();
        if (tratamientoId <= 0) { estado.setText("Tratamiento no valido."); return; }
        estado.setText("Cargando pagos...");
        consultar("pagos.php?tratamiento_id=" + tratamientoId, "pagos", new Resultado() {
            @Override public void recibir(JSONObject datos) {
                final JSONObject tratamiento = datos.optJSONObject("tratamiento");
                if (tratamiento == null) { estado.setText("No se recibieron los totales."); return; }
                estado.setText("");
                LinearLayout resumen = tarjeta(contenido);
                texto(resumen, tratamiento.optString("tratamiento"), 19, OSCURO, true);
                texto(resumen, "Costo: Bs " + tratamiento.optString("costo"), 15, TEXTO, false);
                texto(resumen, "Total pagado: Bs " + tratamiento.optString("total_pagado"), 15, VERDE, true);
                texto(resumen, "Saldo pendiente: Bs " + tratamiento.optString("saldo_pendiente"), 16, OSCURO, true);
                BigDecimal saldo = monto(tratamiento.optString("saldo_pendiente"));
                Button registrar = boton(resumen, "Agregar Pago", new View.OnClickListener() {
                    @Override public void onClick(View v) { formulario(null, tratamiento); }
                });
                registrar.setEnabled(saldo != null && saldo.signum() > 0);
                JSONArray pagos = datos.optJSONArray("pagos");
                texto(contenido, "Historial de pagos", 18, OSCURO, true);
                if (pagos.length() == 0) texto(contenido, "No hay pagos registrados.", 15, TEXTO, false);
                for (int i = 0; i < pagos.length(); i++) {
                    final JSONObject pago = pagos.optJSONObject(i);
                    if (pago == null) continue;
                    LinearLayout fila = tarjeta(contenido);
                    texto(fila, "Bs " + pago.optString("monto"), 18, VERDE, true);
                    texto(fila, fechaVisible(pago.optString("pagado_en")), 14, TEXTO, false);
                    
                }
            }
        }, new Runnable() { @Override public void run() { cargar(); } });
    }

    private void formulario(final JSONObject pago, JSONObject tratamiento) {
        final BigDecimal saldo = monto(tratamiento.optString("saldo_pendiente"));
        final BigDecimal anterior = pago == null ? BigDecimal.ZERO : monto(pago.optString("monto"));
        if (saldo == null || anterior == null) { aviso("No se pudo calcular el monto disponible."); return; }
        final BigDecimal maximo = saldo.add(anterior);

        LinearLayout panel = columna();
        panel.setPadding(dp(16), dp(8), dp(16), dp(12));
        final EditText campo = campoMonto(panel, "Monto en Bs", pago == null ? "" : anterior.toPlainString());
        texto(panel, "Maximo: Bs " + maximo.toPlainString(), 14, TEXTO, false);
        final AlertDialog dialogo = new AlertDialog.Builder(this).setTitle(pago == null ? "Registrar pago" : "Corregir pago")
            .setView(panel).setNegativeButton("Cancelar", null).setPositiveButton("Guardar", null).create();
        dialogo.show();
        final Button guardar = dialogo.getButton(AlertDialog.BUTTON_POSITIVE);
        guardar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                BigDecimal nuevo = monto(campo.getText().toString());
                if (nuevo == null || nuevo.signum() <= 0 || nuevo.compareTo(maximo) > 0) {
                    campo.setError("Usa un monto mayor que cero y de hasta Bs " + maximo.toPlainString());
                    return;
                }
                try {
                    JSONObject cuerpo = dato("monto", nuevo.toPlainString());
                    if (pago == null) cuerpo.put("tratamiento_id", tratamientoId);
                    mutar(pago == null ? "POST" : "PUT", pago == null ? "pagos.php"
                        : "pagos.php?id=" + pago.optLong("id"), cuerpo, guardar, new Resultado() {
                            @Override public void recibir(JSONObject resultado) { dialogo.dismiss(); cargar(); }
                        });
                } catch (JSONException e) { avisoCuerpo(); }
            }
        });
    }
}
