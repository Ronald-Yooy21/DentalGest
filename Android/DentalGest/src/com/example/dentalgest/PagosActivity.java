package com.example.dentalgest;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import java.math.BigDecimal;
import org.json.JSONArray;
import org.json.JSONObject;

public class PagosActivity extends Activity {
    private EditText buscador;
    private CheckBox verTodos;
    private TextView estado;
    private ListView lista;
    private boolean destruida;
    private boolean visible;
    private int consultaActual;

    @Override protected void onCreate(Bundle previo) {
        super.onCreate(previo);
        setContentView(R.layout.activity_pagos);
        buscador = (EditText) findViewById(R.id.buscarSaldoPaciente);
        verTodos = (CheckBox) findViewById(R.id.verTodosPagos);
        estado = (TextView) findViewById(R.id.estadoPagos);
        lista = (ListView) findViewById(R.id.listaSaldos);
        buscador.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView vista, int accion, KeyEvent tecla) {
                if (accion != EditorInfo.IME_ACTION_SEARCH) return false;
                buscarPagos(vista);
                return true;
            }
        });
        verTodos.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton vista, boolean marcado) {
                if (visible) cargar();
            }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        visible = true;
        cargar();
    }

    @Override protected void onPause() {
        visible = false;
        super.onPause();
    }

    public void buscarPagos(View vista) {
        InputMethodManager teclado = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (teclado != null) teclado.hideSoftInputFromWindow(buscador.getWindowToken(), 0);
        cargar();
    }

    private void cargar() {
        final int intento = ++consultaActual;
        final boolean todos = verTodos.isChecked();
        final String q = buscador.getText().toString().trim();
        lista.setAdapter(null);
        if (q.codePointCount(0, q.length()) > 260) {
            estado.setText("Usa hasta 260 caracteres para buscar.");
            return;
        }
        estado.setText("Cargando saldos...");
        String ruta = "pagos.php?todos=" + (todos ? "1" : "0");
        if (q.length() != 0) ruta += "&q=" + Uri.encode(q);
        Api.enviar(this, ruta, null, new Api.Respuesta() {
            @Override public void recibir(JSONObject json, String error) {
                if (destruida || isFinishing() || !visible || intento != consultaActual) return;
                JSONArray pacientes = json == null ? null : json.optJSONArray("pacientes");
                if (pacientes == null) {
                    estado.setText(error == null ? "La API no devolvio los saldos." : error);
                    return;
                }
                if (pacientes.length() == 0) {
                    estado.setText(q.length() != 0 ? "No se encontraron coincidencias."
                        : todos ? "No hay pacientes registrados." : "No hay pacientes con saldo pendiente.");
                    return;
                }
                estado.setText("Resultados: " + pacientes.length());
                lista.setAdapter(new SaldosAdapter(pacientes));
            }
        });
    }

    private String saldoVisible(JSONObject paciente) {
        try {
            return new BigDecimal(paciente.optString("saldo")).setScale(2).toPlainString();
        } catch (NumberFormatException e) {
            return "Sin dato";
        } catch (ArithmeticException e) {
            return "Sin dato";
        }
    }

    private void abrirTratamientos(long id, String nombre) {
        Intent destino = new Intent(this, TratamientosPacienteActivity.class);
        destino.putExtra("paciente_id", id);
        destino.putExtra("paciente_nombre", nombre);
        startActivity(destino);
    }

    public void volver(View vista) { finish(); }

    @Override protected void onDestroy() {
        destruida = true;
        super.onDestroy();
    }

    private class SaldosAdapter extends BaseAdapter {
        private final JSONArray pacientes;

        SaldosAdapter(JSONArray pacientes) { this.pacientes = pacientes; }

        @Override public int getCount() { return pacientes.length(); }

        @Override public JSONObject getItem(int posicion) { return pacientes.optJSONObject(posicion); }

        @Override public long getItemId(int posicion) { return posicion; }

        @Override public View getView(int posicion, View reciclada, ViewGroup padre) {
            View fila = reciclada != null ? reciclada
                : getLayoutInflater().inflate(R.layout.fila_saldo_paciente, padre, false);
            JSONObject paciente = getItem(posicion);
            final long id = paciente == null ? 0 : paciente.optLong("id");
            final String nombre = paciente == null ? "Sin dato" : paciente.optString("nombre_completo");
            String saldo = paciente == null ? "Sin dato" : saldoVisible(paciente);
            ((TextView) fila.findViewById(R.id.nombreSaldoPaciente)).setText(nombre);
            ((TextView) fila.findViewById(R.id.ciSaldoPaciente)).setText(paciente == null ? "" : paciente.optString("ci"));
            ((TextView) fila.findViewById(R.id.montoSaldoPaciente)).setText(saldo);
            Button ver = (Button) fila.findViewById(R.id.verSaldoPaciente);
            ver.setContentDescription("Ver tratamientos y pagos de " + nombre);
            ver.setEnabled(id > 0);
            ver.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View vista) { abrirTratamientos(id, nombre); }
            });
            return fila;
        }
    }
}
