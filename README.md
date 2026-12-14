# Dental Gest - Una apliación para consultorios dentales

# APP desarrollado por: Univ. Ronald Vargas Quispe, Carrera de INFORMÁTICA - UMSA

## Contacto: Telegram: (@yooy_21)

Guia para instalar y ejecutar Dental Gest en Windows. El proyecto Android se comunica por HTTP con las API PHP en XAMPP, y las API guardan los datos en MySQL/MariaDB.

## 1. Requisitos y archivos

- **XAMPP para Windows**, con Apache, PHP, MySQL/MariaDB y phpMyAdmin.
- **Eclipse con ADT** y una plataforma Android instalada en el SDK. Para ejecutar la app, usa un emulador compatible o un celular Android.
- **Archivos del sistema**: el SQL con los `CREATE` (por ejemplo, `dental_gest.sql`), todos los archivos PHP de la API y la carpeta completa del proyecto **DentalGest** de Eclipse. La carpeta Android debe contener `AndroidManifest.xml`, `src/`, `res/` y `project.properties`.

## 2. Crear la base de datos

1. Abre el panel de XAMPP e inicia **Apache** y **MySQL**.
2. En el navegador de la computadora, abre [phpMyAdmin](http://localhost/phpmyadmin/).
3. Si tu SQL incluye `CREATE DATABASE` y `USE dental_gest`, como el script original, abre **Importar** desde la pantalla principal y selecciona el archivo SQL. Si tu archivo solo contiene los `CREATE TABLE`, crea primero la base `dental_gest` con cotejamiento `utf8mb4_unicode_ci`, seleccionala y luego importa el archivo.
4. Abre la base `dental_gest` y comprueba que aparezcan estas tablas:

   | Tabla                   | Contenido                                                       |
   | ----------------------- | --------------------------------------------------------------- |
   | `pacientes`             | Datos personales e identificacion por CI                        |
   | `catalogo_tratamientos` | Nombres de tratamientos y costos base                           |
   | `tratamientos`          | Tratamientos asignados a cada paciente, costo acordado y estado |
   | `pagos`                 | Pagos efectuados por tratamiento                                |
   | `citas`                 | Agenda de cada paciente                                         |

Para comprobar la instalacion, ejecuta:

```sql
SHOW TABLES FROM dental_gest;
SELECT id, nombre, costo_base
FROM dental_gest.catalogo_tratamientos
ORDER BY nombre;
```

**Carga inicial del catalogo.** Si tienes un script de datos, importalo. Si solo tienes los `CREATE`, pega el siguiente bloque en la pestana **SQL**. Deja al menos un tratamiento en el catalogo para poder registrar al primer paciente. Los valores son costos base de la demo en bolivianos. Si alguno de los nombres ya existe, se conserva su costo actual.

```sql
USE dental_gest;

INSERT INTO catalogo_tratamientos (nombre, costo_base)
VALUES
    ('Limpieza dental', 200.00),
    ('Restauración dental', 300.00),
    ('Consulta dental', 80.00),
    ('Extraccion dental simple', 150.00),
    ('Endodoncia unirradicular', 400.00),
    ('Sellado de fisuras', 100.00),
    ('Aplicacion de fluor', 150.00),
    ('Radiografia periapical', 50.00),
    ('Blanqueamiento dental', 800.00),
    ('Ortodoncia con brackets metalicos', 3600.00)
ON DUPLICATE KEY UPDATE id = id;
```

## 3. Instalar las API PHP

1. Crea la carpeta `C:\xampp\htdocs\dental_gest\api\`. Si XAMPP esta instalado en otra ruta, usa su carpeta `htdocs`.
2. Copia alla los archivos PHP. Los archivos deben quedar directamente dentro de `api`:

```text
htdocs/
  dental_gest/
    api/
      conexion.php
      api_comun.php
      catalogo_tratamientos.php
      pacientes.php
      registrar_paciente.php
      ficha_paciente.php
      tratamientos.php
      pagos.php
      citas.php
      estadisticas.php
```

3. Revisa que `conexion.php` se conecte a `dental_gest` y declare la funcion `conectar()`. Si te falta ese archivo, puedes crearlo asi:

```php
<?php

function conectar(): PDO
{
    return new PDO(
        'mysql:host=127.0.0.1;port=3306;dbname=dental_gest;charset=utf8mb4',
        'root',
        '',
        [PDO::ATTR_ERRMODE => PDO::ERRMODE_EXCEPTION]
    );
}
```

Ajusta el usuario, la contrasena y el puerto a los de tu instalacion. El ejemplo supone un MySQL de XAMPP en el puerto `3306`, con el usuario local `root` sin contrasena.

4. Antes de abrir Eclipse, verifica que estas direcciones devuelvan JSON:
   - [Catalogo de tratamientos](http://localhost/dental_gest/api/catalogo_tratamientos.php). Debe mostrar las opciones que cargaste.
   - [Pacientes](http://localhost/dental_gest/api/pacientes.php). Una lista vacia es normal en una base recien creada.
   - [Estadisticas](http://localhost/dental_gest/api/estadisticas.php). Debe mostrar los totales de la base.

## 4. Importar y ejecutar DentalGest en Eclipse

1. En Eclipse, selecciona **File > Import > General > Existing Projects into Workspace**.
2. En **Select root directory**, selecciona la carpeta **DentalGest**, donde esta el `AndroidManifest.xml`, y pulsa **Finish**.
3. En **Project > Properties > Android**, selecciona el **Project Build Target** del proyecto. Si la plataforma configurada no esta instalada, instalala desde el SDK Manager o selecciona una plataforma compatible que tu Eclipse con ADT pueda usar.
4. Conserva la configuracion del manifest que funciono en la demo. Si ya esta declarada, verifica sus valores sin duplicarla:

```xml
<uses-sdk android:minSdkVersion="16" android:targetSdkVersion="26" />
<uses-permission android:name="android.permission.INTERNET" />
```

El **Project Build Target** determina con que plataforma se compila el proyecto. `minSdkVersion` indica la version minima en que puede instalarse y `targetSdkVersion` declara la version de comportamiento a la que apunta la app.

5. Ejecuta **Project > Clean**. Para probar, usa **Run As > Android Application** y selecciona el emulador. Para probar en un celular, puedes ejecutarla por USB con depuracion activada o instalar el APK que Eclipse genera en `bin/` tras compilar.

## 5. Configurar la IP en la app

En el menu principal, abre **Cambiar IP**, debajo de **Salir**. Escribe **solo la IP**, sin `http://`, sin puerto y sin la ruta de la API. Guarda y pulsa **Probar conexion**.

| Lugar de la prueba                       | Direccion                                                             |
| ---------------------------------------- | --------------------------------------------------------------------- |
| Navegador de la computadora con XAMPP    | `http://localhost/dental_gest/api/`                                   |
| Emulador oficial en la misma computadora | Ingresa `10.0.2.2` en la app.                                         |
| Celular fisico                           | Ingresa la IPv4 actual de la computadora, por ejemplo, `192.168.1.2`. |

Para el celular, conecta ambos equipos a la misma red local. Ejecuta `ipconfig` en Windows y busca la **Direccion IPv4** del adaptador Wi-Fi o Ethernet que estes usando. Desde el navegador del celular, abre `http://IP_DE_LA_COMPUTADORA/dental_gest/api/catalogo_tratamientos.php` con la IP real y comprueba que devuelve JSON. Si cambias de red, revisa la IPv4 y actualizala en la app. En el celular, `localhost` corresponde al propio celular.

La configuracion anterior supone que Apache usa el puerto **80**. Si configuraste otro puerto, incluyelo en las URL del navegador y ajusta la URL base que construye `Api.java`. El puerto de MySQL se configura aparte en `conexion.php`.

## 6. Prueba completa

1. En la app, pulsa **Probar conexion**.
2. Abre **Registrar paciente**. Usa datos ficticios, un CI nuevo, un tratamiento del catalogo y un costo acordado. Usa `0.00` como pago inicial si quieres registrar el pago despues. La cita inicial es opcional.
3. Busca al paciente por CI en **Pacientes**. Abre su ficha y comprueba el tratamiento y el saldo.
4. Desde **Pagos**, abre el tratamiento y registra un pago parcial. Comprueba que el saldo se actualice.
5. En **Citas**, agenda una fecha y hora futuras. Revisa la agenda y luego abre **Estadisticas** para comprobar los totales.

## Problemas frecuentes

| Sintoma                                            | Que revisar                                                                                                                                                                              |
| -------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| El navegador de la computadora no abre la API      | Apache debe estar activo. Revisa el puerto, la ruta dentro de `htdocs` y el nombre del archivo PHP. Un HTTP 404 indica que la ruta solicitada no se encontro.                            |
| La API devuelve un error de base de datos          | Comprueba que MySQL este activo, que `dental_gest` tenga sus cinco tablas y que `conexion.php` use las credenciales correctas. Para errores PHP, revisa el registro de Apache.           |
| El catalogo aparece vacio                          | Carga los datos iniciales en `catalogo_tratamientos` y vuelve a abrir el formulario.                                                                                                     |
| Funciona en la computadora, pero no en el celular  | Revisa la IPv4, la red compartida y si el firewall de Windows permite Apache en la red privada. Si el navegador del celular tampoco llega a la API, resuelve primero la conexion de red. |
| Funciona en la computadora, pero no en el emulador | Usa `10.0.2.2` en el emulador oficial que corre en la misma computadora y verifica que Apache siga activo.                                                                               |
| Error general de `R.java` en Eclipse               | Revisa el primer error de recursos en **Problems**. Comprueba el manifest y los nombres de los archivos de `res/`, refresca con **F5** y ejecuta **Project > Clean**.                    |

Para volver a usar la demo otro dia, basta con iniciar **Apache y MySQL**, comprobar la IP y abrir la app. Las tablas y los datos quedan guardados en XAMPP.

Referencias de configuracion: [XAMPP para Windows](https://www.apachefriends.org/faq_windows.html) y [red del emulador Android](https://developer.android.com/studio/run/emulator-networking-address).
