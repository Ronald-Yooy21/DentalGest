package com.example.dentalgest;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class AgendaCitasActivity extends PantallaPaciente {
    private static final String[] PERIODOS = {"", "dia", "semana", "mes"};
    private EditText filtroPaciente;
    private Spinner selectorPeriodo;
    private Button elegirFecha;
    private LinearLayout resultados;
    private String fechaReferencia;
    private int consultaAgenda;

    @Override protected void onCreate(Bundle estadoGuardado) {
        super.onCreate(estadoGuardado);
        iniciar("Citas");
        boton(contenido, "Registrar cita", new View.OnClickListener() {
            @Override public void onClick(View v) { elegirPaciente((Button) v); }
        });

        LinearLayout filtros = tarjeta(contenido);
        texto(filtros, "Buscar en la agenda", 17, OSCURO, true);
        filtroPaciente = entradaBusqueda(filtros);
        selectorPeriodo = new Spinner(this);
        ArrayAdapter<String> periodos = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item,
            new String[] {"Todas las proximas", "Dia", "Semana", "Mes"});
        periodos.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        selectorPeriodo.setAdapter(periodos);
        filtros.addView(selectorPeriodo);
        elegirFecha = boton(filtros, "Elegir fecha", new View.OnClickListener() {
            @Override public void onClick(View v) { seleccionarFecha(); }
        });
        boton(filtros, "Buscar", new View.OnClickListener() {
            @Override public void onClick(View v) {
                ocultarTeclado(filtroPaciente);
                cargarAgenda();
            }
        });
        boton(filtros, "Limpiar filtros", new View.OnClickListener() {
            @Override public void onClick(View v) {
                filtroPaciente.setText("");
                selectorPeriodo.setSelection(0);
                fechaReferencia = null;
                actualizarEtiquetaFecha();
                cargarAgenda();
            }
        });

        resultados = columna();
        contenido.addView(resultados);
        if (estadoGuardado != null) {
            filtroPaciente.setText(estadoGuardado.getString("busqueda"));
            selectorPeriodo.setSelection(estadoGuardado.getInt("periodo"));
            fechaReferencia = estadoGuardado.getString("fecha");
        }
        actualizarEtiquetaFecha();
        cargarAgenda();
    }

    @Override protected void onSaveInstanceState(Bundle estadoGuardado) {
        super.onSaveInstanceState(estadoGuardado);
        estadoGuardado.putString("busqueda", filtroPaciente.getText().toString());
        estadoGuardado.putInt("periodo", selectorPeriodo.getSelectedItemPosition());
        estadoGuardado.putString("fecha", fechaReferencia);
    }

    private EditText entradaBusqueda(LinearLayout padre) {
        EditText campo = new EditText(this);
        campo.setSingleLine(true);
        campo.setHint("Nombre o CI");
        padre.addView(campo);
        return campo;
    }

    private void ocultarTeclado(EditText campo) {
        InputMethodManager teclado = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (teclado != null) teclado.hideSoftInputFromWindow(campo.getWindowToken(), 0);
    }

    private void seleccionarFecha() {
        final DatePicker fecha = new DatePicker(this);
        fecha.setCalendarViewShown(false);
        Calendar hoy = Calendar.getInstance(TimeZone.getTimeZone("America/La_Paz"));
        fecha.updateDate(hoy.get(Calendar.YEAR), hoy.get(Calendar.MONTH), hoy.get(Calendar.DAY_OF_MONTH));
        if (fechaReferencia != null) {
            fecha.updateDate(Integer.parseInt(fechaReferencia.substring(0, 4)),
                Integer.parseInt(fechaReferencia.substring(5, 7)) - 1,
                Integer.parseInt(fechaReferencia.substring(8, 10)));
        }
        new AlertDialog.Builder(this).setTitle("Fecha de referencia").setView(fecha)
            .setNegativeButton("Volver", null)
            .setNeutralButton("Quitar fecha", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int cual) {
                    fechaReferencia = null;
                    actualizarEtiquetaFecha();
                }
            })
            .setPositiveButton("Aceptar", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int cual) {
                    fecha.clearFocus();
                    fechaReferencia = String.format(Locale.US, "%04d-%02d-%02d",
                        fecha.getYear(), fecha.getMonth() + 1, fecha.getDayOfMonth());
                    if (selectorPeriodo.getSelectedItemPosition() == 0) selectorPeriodo.setSelection(1);
                    actualizarEtiquetaFecha();
                }
            }).show();
    }

    private void actualizarEtiquetaFecha() {
        elegirFecha.setText(fechaReferencia == null ? "Elegir fecha" : "Fecha: " + fechaReferencia);
    }

    private void cargarAgenda() {
        final int consulta = ++consultaAgenda;
        resultados.removeAllViews();
        estado.setText("Cargando agenda...");
        String q = filtroPaciente.getText().toString().trim();
        int posicion = Math.max(0, selectorPeriodo.getSelectedItemPosition());
        String periodo = PERIODOS[posicion];
        String ruta = "citas.php?vista=proximas";
        if (q.length() > 0) ruta += "&q=" + Uri.encode(q);
        if (periodo.length() > 0) {
            ruta += "&periodo=" + periodo;
            if (fechaReferencia != null) ruta += "&fecha=" + fechaReferencia;
        }
        Api.enviar(this, ruta, null, new Api.Respuesta() {
            @Override public void recibir(JSONObject json, String error) {
                if (!activa() || consulta != consultaAgenda) return;
                JSONArray citas = json == null ? null : json.optJSONArray("citas");
                if (citas == null) {
                    estado.setText(error == null ? "No se recibio la agenda." : error);
                    return;
                }
                estado.setText("");
                texto(resultados, "Proximas citas", 19, OSCURO, true);
                if (citas.length() == 0) texto(resultados, "No hay citas para estos filtros.", 15, TEXTO, false);
                for (int i = 0; i < citas.length(); i++) {
                    JSONObject cita = citas.optJSONObject(i);
                    if (cita != null) mostrarCita(cita);
                }
            }
        });
    }

    private void mostrarCita(JSONObject cita) {
        final long id = cita.optLong("id");
        final String paciente = cita.optString("paciente");
        final String fecha = fechaVisible(cita.optString("fecha_hora"));
        LinearLayout panel = tarjeta(resultados);
        texto(panel, paciente, 18, OSCURO, true);
        texto(panel, fecha, 16, VERDE, true);
        if (id <= 0) return;
        boton(panel, "Reprogramar", new View.OnClickListener() {
            @Override public void onClick(View v) { guardarFecha(id, 0, (Button) v); }
        });
        boton(panel, "Cancelar cita", new View.OnClickListener() {
            @Override public void onClick(final View v) {
                new AlertDialog.Builder(AgendaCitasActivity.this).setTitle("Cancelar cita")
                    .setMessage(paciente + "\n" + fecha)
                    .setNegativeButton("Volver", null)
                    .setPositiveButton("Cancelar cita", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int cual) {
                            mutar("PUT", "citas.php?id=" + id, dato("accion", "cancelar"),
                                (Button) v, actualizar("Cita cancelada."));
                        }
                    }).show();
            }
        });
    }

    private void elegirPaciente(final Button registrar) {
        LinearLayout panel = columna();
        panel.setPadding(dp(16), dp(8), dp(16), dp(8));
        final EditText buscador = entradaBusqueda(panel);
        final Button buscar = boton(panel, "Buscar paciente", null);
        final TextView mensaje = texto(panel, "", 14, TEXTO, false);
        final ListView opciones = new ListView(this);
        panel.addView(opciones, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));

        final AlertDialog dialogo = new AlertDialog.Builder(this).setTitle("Selecciona al paciente")
            .setView(panel).setNegativeButton("Volver", null).create();
        dialogo.show();
        final View.OnClickListener consultarPacientes = new View.OnClickListener() {
            @Override public void onClick(View v) {
                buscar.setEnabled(false);
                opciones.setAdapter(null);
                mensaje.setText("Buscando...");
                ocultarTeclado(buscador);
                String q = buscador.getText().toString().trim();
                Api.enviar(AgendaCitasActivity.this, "pacientes.php?q=" + Uri.encode(q), null, new Api.Respuesta() {
                    @Override public void recibir(JSONObject json, String error) {
                        if (!activa() || !dialogo.isShowing()) return;
                        buscar.setEnabled(true);
                        JSONArray pacientes = json == null ? null : json.optJSONArray("pacientes");
                        if (pacientes == null) {
                            mensaje.setText(error == null ? "No se recibio la lista de pacientes." : error);
                            return;
                        }
                        final ArrayList<Long> ids = new ArrayList<Long>();
                        ArrayList<String> etiquetas = new ArrayList<String>();
                        for (int i = 0; i < pacientes.length(); i++) {
                            JSONObject paciente = pacientes.optJSONObject(i);
                            if (paciente == null || paciente.optLong("id") <= 0) continue;
                            ids.add(paciente.optLong("id"));
                            etiquetas.add(paciente.optString("nombre_completo") + " | CI " + paciente.optString("ci"));
                        }
                        mensaje.setText(ids.isEmpty() ? "No se encontraron pacientes." : "");
                        opciones.setAdapter(new ArrayAdapter<String>(AgendaCitasActivity.this,
                            android.R.layout.simple_list_item_1, etiquetas));
                        opciones.setOnItemClickListener(new AdapterView.OnItemClickListener() {
                            @Override public void onItemClick(AdapterView<?> padre, View item, int posicion, long id) {
                                dialogo.dismiss();
                                guardarFecha(0, ids.get(posicion), registrar);
                            }
                        });
                    }
                });
            }
        };
        buscar.setOnClickListener(consultarPacientes);
        consultarPacientes.onClick(buscar);
    }

    private void guardarFecha(final long citaId, final long pacienteId, final Button boton) {
        elegirFechaHora(new FechaElegida() {
            @Override public void usar(String fecha) {
                try {
                    JSONObject cuerpo = dato("fecha_hora", fecha);
                    if (citaId == 0) {
                        cuerpo.put("paciente_id", pacienteId);
                        mutar("POST", "citas.php", cuerpo, boton, actualizar("Cita registrada."));
                    } else {
                        cuerpo.put("accion", "reprogramar");
                        mutar("PUT", "citas.php?id=" + citaId, cuerpo, boton, actualizar("Cita reprogramada."));
                    }
                } catch (JSONException e) {
                    avisoCuerpo();
                }
            }
        });
    }

    private Resultado actualizar(final String mensaje) {
        return new Resultado() {
            @Override public void recibir(JSONObject datos) {
                Toast.makeText(AgendaCitasActivity.this, mensaje, Toast.LENGTH_SHORT).show();
                cargarAgenda();
            }
        };
    }
}
