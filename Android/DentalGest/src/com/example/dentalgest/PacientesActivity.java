package com.example.dentalgest;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;

public class PacientesActivity extends Activity {
    private EditText buscador;
    private TextView estado;
    private ListView lista;
    private View buscar;
    private JSONArray pacientes;
    private boolean destruida;

    @Override protected void onCreate(Bundle estadoGuardado) {
        super.onCreate(estadoGuardado);
        setContentView(R.layout.activity_pacientes);
        buscador = (EditText) findViewById(R.id.buscarPaciente);
        estado = (TextView) findViewById(R.id.estadoPacientes);
        lista = (ListView) findViewById(R.id.listaPacientes);
        buscar = findViewById(R.id.botonBuscarPaciente);
        buscador.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView vista, int accion, android.view.KeyEvent tecla) {
                if (accion != EditorInfo.IME_ACTION_SEARCH) return false;
                buscarPacientes(buscar);
                return true;
            }
        });
        lista.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> padre, View vista, int posicion, long ignorado) {
                JSONObject paciente = pacientes.optJSONObject(posicion);
                long id = paciente == null ? 0 : paciente.optLong("id");
                if (id > 0) {
                    Intent intento = new Intent(PacientesActivity.this, FichaPacienteActivity.class);
                    intento.putExtra("paciente_id", id);
                    startActivity(intento);
                }
            }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        cargarPacientes();
    }

    public void buscarPacientes(View vista) {
        if (!buscar.isEnabled()) return;
        InputMethodManager teclado = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        teclado.hideSoftInputFromWindow(buscador.getWindowToken(), 0);
        cargarPacientes();
    }

    private void cargarPacientes() {
        buscar.setEnabled(false);
        lista.setAdapter(null);
        estado.setText("Cargando pacientes...");
        String q = buscador.getText().toString().trim();
        Api.enviar(this, "pacientes.php?q=" + Uri.encode(q), null, new Api.Respuesta() {
            @Override public void recibir(JSONObject json, String error) {
                if (isFinishing() || destruida) return;
                buscar.setEnabled(true);
                pacientes = json == null ? null : json.optJSONArray("pacientes");
                if (pacientes == null) {
                    estado.setText(error == null ? "El servidor no devolvio la lista." : error);
                    return;
                }
                if (pacientes.length() == 0) {
                    estado.setText("No se encontraron pacientes.");
                    return;
                }
                estado.setText("Total Pacientes: " + pacientes.length() + " -> Selecciona un paciente para gestionar: citas, pagos y tratamientos");
                lista.setAdapter(new BaseAdapter() {
                    @Override public int getCount() { return pacientes.length(); }
                    @Override public Object getItem(int posicion) { return pacientes.optJSONObject(posicion); }
                    @Override public long getItemId(int posicion) { return posicion; }
                    @Override public View getView(int posicion, View reciclada, android.view.ViewGroup padre) {
                        View fila = reciclada == null ? getLayoutInflater().inflate(R.layout.fila_paciente, padre, false) : reciclada;
                        JSONObject paciente = (JSONObject) getItem(posicion);
                        ((TextView) fila.findViewById(R.id.filaNombrePaciente)).setText(paciente == null ? "" : paciente.optString("nombre_completo"));
                        ((TextView) fila.findViewById(R.id.filaCiPaciente)).setText(paciente == null ? "" : paciente.optString("ci"));
                        return fila;
                    }
                });
            }
        });
    }

    public void volver(View vista) { finish(); }

    @Override protected void onDestroy() {
        destruida = true;
        super.onDestroy();
    }
}
