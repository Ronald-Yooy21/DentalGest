package com.example.dentalgest;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import java.math.BigDecimal;
import org.json.JSONArray;
import org.json.JSONObject;

public class EstadisticasActivity extends PantallaPaciente {
    private LinearLayout indicadores;
    private Button actualizar;

    @Override protected void onCreate(Bundle previo) {
        super.onCreate(previo);
        iniciar("Estadisticas");
        actualizar = boton(contenido, "Actualizar", new View.OnClickListener() {
            @Override public void onClick(View vista) { cargar(); }
        });
        indicadores = columna();
        contenido.addView(indicadores);
        cargar();
    }

    private void cargar() {
        actualizar.setEnabled(false);
        estado.setText("Cargando estadisticas...");
        Api.enviar(this, "estadisticas.php", null, new Api.Respuesta() {
            @Override public void recibir(JSONObject datos, String error) {
                if (!activa()) return;
                actualizar.setEnabled(true);
                if (error != null || datos == null || !datos.has("pacientes_totales")) {
                    String mensaje = error == null ? "La API no devolvio las estadisticas." : error;
                    if (indicadores.getChildCount() > 0) {
                        mensaje += "\nSe muestran los datos de la ultima consulta correcta.";
                    }
                    estado.setText(mensaje);
                    return;
                }
                estado.setText("");
                mostrar(datos);
            }
        });
    }

    private void mostrar(JSONObject datos) {
        indicadores.removeAllViews();

        LinearLayout actividad = tarjeta(indicadores);
        texto(actividad, "Actividad del consultorio", 19, OSCURO, true);
        linea(actividad, "Pacientes registrados", entero(datos, "pacientes_totales"));
        linea(actividad, "Tratamientos en curso", entero(datos, "tratamientos_en_curso"));
        linea(actividad, "Tratamientos finalizados", entero(datos, "tratamientos_finalizados"));

        LinearLayout pagos = tarjeta(indicadores);
        texto(pagos, "Pagos recibidos", 19, OSCURO, true);
        linea(pagos, "Hoy", dinero(datos, "pagos_dia"));
        linea(pagos, "Esta semana", dinero(datos, "pagos_semana"));
        linea(pagos, "Este mes", dinero(datos, "pagos_mes"));
        linea(pagos, "Ingreso acumulado", dinero(datos, "ingreso_total"));

        LinearLayout saldo = tarjeta(indicadores);
        texto(saldo, "Saldo total pendiente", 17, OSCURO, true);
        texto(saldo, dinero(datos, "saldo_total_pendiente"), 23, VERDE, true);

        grafico(datos.optJSONArray("tratamientos_mas_solicitados"));
        ranking(datos.optJSONArray("pacientes_con_mas_tratamientos"));
    }

    private void linea(LinearLayout panel, String etiqueta, String valor) {
        texto(panel, etiqueta + ": " + valor, 15, TEXTO, false);
    }

    private String entero(JSONObject datos, String campo) {
        long cantidad = datos.optLong(campo, -1);
        return cantidad < 0 ? "Sin dato" : String.valueOf(cantidad);
    }

    private String dinero(JSONObject datos, String campo) {
        try {
            return "Bs " + new BigDecimal(datos.optString(campo)).setScale(2).toPlainString();
        } catch (NumberFormatException e) {
            return "Sin dato";
        } catch (ArithmeticException e) {
            return "Sin dato";
        }
    }

    private void grafico(JSONArray filas) {
        LinearLayout panel = tarjeta(indicadores);
        texto(panel, "Tratamientos mas solicitados", 19, OSCURO, true);
        long maximo = 0;
        if (filas != null) {
            for (int i = 0; i < filas.length(); i++) {
                JSONObject fila = filas.optJSONObject(i);
                if (fila != null) maximo = Math.max(maximo, fila.optLong("cantidad", 0));
            }
        }
        if (maximo == 0) {
            texto(panel, "No hay tratamientos para mostrar.", 15, TEXTO, false);
            return;
        }

        texto(panel, "Cantidad de registros por tipo", 14, TEXTO, false);
        for (int i = 0; i < filas.length(); i++) {
            JSONObject fila = filas.optJSONObject(i);
            if (fila == null) continue;
            long cantidad = fila.optLong("cantidad", -1);
            if (cantidad < 0) continue;
            texto(panel, fila.optString("nombre") + "  |  " + cantidad, 15, OSCURO, true);
            LinearLayout barra = new LinearLayout(this);
            barra.setOrientation(LinearLayout.HORIZONTAL);
            barra.setWeightSum(1f);
            barra.setBackgroundColor(0xffe5efe9);
            LinearLayout.LayoutParams medidas = new LinearLayout.LayoutParams(-1, dp(12));
            medidas.bottomMargin = dp(10);
            panel.addView(barra, medidas);
            if (cantidad > 0) {
                View relleno = new View(this);
                relleno.setBackgroundColor(VERDE);
                barra.addView(relleno, new LinearLayout.LayoutParams(0, -1,
                    (float) ((double) cantidad / maximo)));
            }
        }
    }

    private void ranking(JSONArray filas) {
        if (filas == null) return;
        LinearLayout panel = tarjeta(indicadores);
        texto(panel, "Pacientes con mas tratamientos", 19, OSCURO, true);
        if (filas.length() == 0) texto(panel, "No hay registros.", 15, TEXTO, false);
        for (int i = 0; i < filas.length(); i++) {
            JSONObject fila = filas.optJSONObject(i);
            if (fila != null) linea(panel, fila.optString("nombre_completo"), entero(fila, "cantidad"));
        }
    }
}
