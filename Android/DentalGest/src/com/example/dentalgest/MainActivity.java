package com.example.dentalgest;

import org.json.JSONObject;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private TextView estado;

    @Override protected void onCreate(Bundle estadoGuardado) {
        super.onCreate(estadoGuardado);
        setContentView(R.layout.activity_main);
        estado = (TextView) findViewById(R.id.estadoServidor);
        mostrarIp();
    }

    private void mostrarIp() {
        estado.setText("IP actual: " + Api.ip(this));
    }

    public void abrirRegistro(View vista) {
        startActivity(new Intent(this, RegistrarPacienteActivity.class));
    }

    public void moduloPendiente(View vista) {
        Toast.makeText(this, "Disponible en el siguiente bloque de desarrollo.",
                Toast.LENGTH_SHORT).show();
    }

    public void salir(View vista) {
        new AlertDialog.Builder(this).setTitle("�Salir de Dental Gest?")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Salir", new android.content.DialogInterface.OnClickListener() {
                @Override public void onClick(android.content.DialogInterface dialogo, int opcion) {
                    finish();
                }
            }).show();
    }
    
    public void cambiarIp(View vista) {
        final EditText entrada = new EditText(this);
        entrada.setSingleLine();
        entrada.setInputType(InputType.TYPE_CLASS_PHONE);
        entrada.setText(Api.ip(this));
        entrada.selectAll();
        final AlertDialog dialogo = new AlertDialog.Builder(this).setTitle("IP del servidor")
            .setMessage("En el emulador usa 10.0.2.2. En el Samsung usa la IPv4 de tu laptop.")
            .setView(entrada).setNegativeButton("Cancelar", null)
            .setPositiveButton("Guardar", null).create();
        dialogo.show();
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View boton) {
                String ip = entrada.getText().toString().trim();
                if (!Api.ipv4Valida(ip)) {
                    entrada.setError("Escribe una IPv4 valida, sin http:// ni puerto.");
                    return;
                }
                Api.guardarIp(MainActivity.this, ip);
                mostrarIp();
                dialogo.dismiss();
            }
        });
    }
    public void abrirPacientes(View vista) {
        startActivity(new Intent(this, PacientesActivity.class));
    }
    public void abrirPagos(View vista) {
        startActivity(new Intent(this, PagosActivity.class));
    }
    public void abrirCitas(View vista) {
        startActivity(new Intent(this, AgendaCitasActivity.class));
    }
    public void abrirEstadisticas(View vista) {
        startActivity(new Intent(this, EstadisticasActivity.class));
    }
    public void probarConexion(final View boton) {
        final String ipProbada = Api.ip(this);
        boton.setEnabled(false);
        estado.setText("IP actual: " + ipProbada + "\nProbando conexion");
        Api.enviar(this, Api.CATALOGO, null, new Api.Respuesta() {
            @Override public void recibir(JSONObject json, String error) {
                if (isFinishing() || isDestroyed()) return;
                boton.setEnabled(true);
                if (!ipProbada.equals(Api.ip(MainActivity.this))) return;
                if (error == null && json.optJSONArray("tratamientos") != null) {
                    estado.setText("IP actual: " + ipProbada + "\nConexion correcta");
                } else {
                    estado.setText("IP actual: " + ipProbada + "\n"
                        + (error == null ? "La respuesta no contiene el catalogo." : error));
                }
            }
        });
    }
}
