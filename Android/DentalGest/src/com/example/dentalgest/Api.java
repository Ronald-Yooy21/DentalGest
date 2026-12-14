package com.example.dentalgest;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.AsyncTask;
import android.util.Log;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

final class Api {
    static final String IP_INICIAL = "192.168.1.2";
    static final String CATALOGO = "catalogo_tratamientos.php";
    static final String REGISTRO = "registrar_paciente.php";

    private static SharedPreferences preferencias(Context context) {
        return context.getSharedPreferences("servidor_dental_gest", Context.MODE_PRIVATE);
    }

    static String ip(Context context) {
        return preferencias(context).getString("ip", IP_INICIAL);
    }

    static void guardarIp(Context context, String ip) {
        preferencias(context).edit().putString("ip", ip).apply();
    }

    static boolean ipv4Valida(String ip) {
        String[] partes = ip.split("\\.", -1);
        if (partes.length != 4) return false;
        for (String parte : partes) {
            if (!parte.matches("0|[1-9][0-9]{0,2}") || Integer.parseInt(parte) > 255) {
                return false;
            }
        }
        return true;
    }

    interface Respuesta {
        void recibir(JSONObject json, String error);
    }

    static void enviar(final Context context, final String ruta, final JSONObject cuerpo,
                       final Respuesta respuesta) {
        enviar(context, cuerpo == null ? "GET" : "POST", ruta, cuerpo, respuesta);
    }

    static void enviar(final Context context, final String metodo, final String ruta,
                       final JSONObject cuerpo, final Respuesta respuesta) {
        final String url = "http://" + ip(context) + "/dental_gest/api/" + ruta;
        new AsyncTask<Void, Void, JSONObject>() {
            private String error;

            @Override protected JSONObject doInBackground(Void... ignorado) {
                HttpURLConnection conexion = null;
                String etapa = "abrir la conexion";
                try {
                    conexion = (HttpURLConnection) new URL(url).openConnection();
                    conexion.setInstanceFollowRedirects(false);
                    conexion.setConnectTimeout(8000);
                    conexion.setReadTimeout(10000);
                    conexion.setRequestProperty("Accept", "application/json");

                    if (cuerpo != null) {
                        conexion.setRequestMethod(metodo);
                        conexion.setDoOutput(true);
                        conexion.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                        byte[] datos = cuerpo.toString().getBytes("UTF-8");
                        etapa = "enviar los datos";
                        OutputStream salida = conexion.getOutputStream();
                        try {
                            salida.write(datos);
                        } finally {
                            salida.close();
                        }
                    }

                    etapa = "recibir el estado HTTP";
                    int codigo = conexion.getResponseCode();
                    boolean correcto = codigo >= 200 && codigo < 300;
                    InputStream entrada = correcto ? conexion.getInputStream() : conexion.getErrorStream();
                    etapa = "leer la respuesta HTTP " + codigo;
                    String texto = leer(entrada);
                    if (!correcto) {
                        error = "El servidor respondio con HTTP " + codigo + ".";
                        try {
                            error = new JSONObject(texto).optString("error", error);
                        } catch (org.json.JSONException ignorada) {
                            // Conserva el codigo HTTP si Apache devuelve HTML.
                        }
                        return null;
                    }
                    return new JSONObject(texto);
                } catch (org.json.JSONException e) {
                    error = "El servidor no devolvio un JSON valido.";
                } catch (IOException e) {
                    Log.e("DentalGestApi", metodo + " " + ruta + ": " + etapa, e);
                    error = "Error al " + etapa + " (" + e.getClass().getSimpleName() + ").";
                    String detalle = e.getMessage();
                    if (detalle != null && detalle.length() > 0) {
                        error += "\n" + detalle;
                    }
                    if (cuerpo != null) {
                        error += " Si el envio se interrumpio, los cambios pudieron haberse guardado.";
                    }
                } finally {
                    if (conexion != null) conexion.disconnect();
                }
                return null;
            }

            @Override protected void onPostExecute(JSONObject json) {
                respuesta.recibir(json, error);
            }
        }.execute();
    }

    private static String leer(InputStream entrada) throws IOException {
        if (entrada == null) return "";
        BufferedReader lector = new BufferedReader(new InputStreamReader(entrada, "UTF-8"));
        try {
            StringBuilder texto = new StringBuilder();
            String linea;
            while ((linea = lector.readLine()) != null) texto.append(linea);
            return texto.toString();
        } finally {
            lector.close();
        }
    }
}
