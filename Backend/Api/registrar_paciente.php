<?php

require_once __DIR__ . '/conexion.php';

header('Content-Type: application/json; charset=utf-8');

function responder(int $estado, array $datos): void
{
    http_response_code($estado);
    echo json_encode($datos, JSON_UNESCAPED_UNICODE);
    exit;
}

function texto(array $datos, string $campo, int $maximo, bool $obligatorio = true): ?string
{
    $valor = $datos[$campo] ?? null;

    if ($valor === null && !$obligatorio) {
        return null;
    }

    if (!is_string($valor)) {
        throw new InvalidArgumentException("El campo $campo debe ser texto.");
    }

    $valor = trim($valor);
    if ($valor === '' && !$obligatorio) {
        return null;
    }

    if (!preg_match('/\A.{1,' . $maximo . '}\z/us', $valor)) {
        throw new InvalidArgumentException("El campo $campo debe tener entre 1 y $maximo caracteres.");
    }

    return $valor;
}

function aCentavos(array $datos, string $campo): float
{
    $valor = $datos[$campo] ?? null;
    if ((!is_string($valor) && !is_int($valor) && !is_float($valor))
        || !preg_match('/\A[0-9]{1,8}(?:\.[0-9]{1,2})?\z/', (string) $valor)) {
        throw new InvalidArgumentException("El campo $campo requiere un monto con hasta dos decimales.");
    }

    return round((float) $valor * 100);
}

function enBolivianos(float $centavos): string
{
    return number_format($centavos / 100, 2, '.', '');
}

function fechaValida(string $valor, string $formato, DateTimeZone $zona): DateTimeImmutable
{
    $fecha = DateTimeImmutable::createFromFormat('!' . $formato, $valor, $zona);

    if ($fecha === false || $fecha->format($formato) !== $valor
        || (int) $fecha->format('Y') < 1000) {
        throw new InvalidArgumentException("Fecha inválida. Usa el formato $formato.");
    }

    return $fecha;
}

if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    header('Allow: POST');
    responder(405, ['error' => 'Usa el método POST.']);
}

$entrada = json_decode(file_get_contents('php://input'));
if (!($entrada instanceof stdClass)) {
    responder(400, ['error' => 'El cuerpo debe ser un objeto JSON válido.']);
}
$datos = get_object_vars($entrada);

try {
    $nombres = texto($datos, 'nombres', 100);
    $paterno = texto($datos, 'apellido_paterno', 80);
    $materno = texto($datos, 'apellido_materno', 80, false);
    $ci = texto($datos, 'ci', 20);
    $celular = texto($datos, 'celular', 20, false);

    if (!preg_match('/\A[0-9]+\z/', $ci)) {
        throw new InvalidArgumentException('El CI debe contener solo números.');
    }

    $zona = new DateTimeZone('America/La_Paz');
    $ahora = new DateTimeImmutable('now', $zona);
    $nacimiento = fechaValida(
        texto($datos, 'fecha_nacimiento', 10), 'Y-m-d', $zona
    );

    if ($nacimiento > $ahora) {
        throw new InvalidArgumentException('La fecha de nacimiento no puede ser futura.');
    }

    $catalogoId = $datos['catalogo_tratamiento_id'] ?? null;
    if (!is_int($catalogoId) || $catalogoId <= 0 || $catalogoId > 4294967295) {
        throw new InvalidArgumentException('Selecciona un tratamiento del catálogo.');
    }

    $costo = aCentavos($datos, 'costo');
    $pagoInicial = aCentavos($datos, 'pago_inicial');

    if ($costo <= 0 || $pagoInicial > $costo) {
        throw new InvalidArgumentException(
            'El costo debe ser mayor que cero y el pago inicial no puede superarlo.'
        );
    }

    $citaTexto = texto($datos, 'fecha_hora_cita', 16, false);
    $cita = $citaTexto === null ? null : fechaValida($citaTexto, 'Y-m-d H:i', $zona);

    if ($cita !== null && $cita <= $ahora) {
        throw new InvalidArgumentException('La próxima cita debe tener fecha y hora futuras.');
    }
} catch (InvalidArgumentException $e) {
    responder(422, ['error' => $e->getMessage()]);
}

$conexion = null;

try {
    $conexion = conectar();
    $conexion->beginTransaction();

    $consulta = $conexion->prepare('SELECT id FROM catalogo_tratamientos WHERE id = ?');
    $consulta->execute([$catalogoId]);
    if ($consulta->fetchColumn() === false) {
        $conexion->rollBack();
        responder(422, ['error' => 'El tratamiento seleccionado no existe en el catálogo.']);
    }

    $consulta = $conexion->prepare(
        'INSERT INTO pacientes
            (nombres, apellido_paterno, apellido_materno, ci, celular, fecha_nacimiento)
         VALUES (?, ?, ?, ?, ?, ?)'
    );
    $consulta->execute([
        $nombres, $paterno, $materno, $ci, $celular, $nacimiento->format('Y-m-d')
    ]);
    $pacienteId = (int) $conexion->lastInsertId();

    $consulta = $conexion->prepare(
        'INSERT INTO tratamientos (paciente_id, catalogo_tratamiento_id, costo)
         VALUES (?, ?, ?)'
    );
    $consulta->execute([$pacienteId, $catalogoId, enBolivianos($costo)]);
    $tratamientoId = (int) $conexion->lastInsertId();

    $pagoId = null;
    if ($pagoInicial > 0) {
        $consulta = $conexion->prepare('INSERT INTO pagos (tratamiento_id, monto) VALUES (?, ?)');
        $consulta->execute([$tratamientoId, enBolivianos($pagoInicial)]);
        $pagoId = (int) $conexion->lastInsertId();
    }

    $citaId = null;
    if ($cita !== null) {
        $consulta = $conexion->prepare('INSERT INTO citas (paciente_id, fecha_hora) VALUES (?, ?)');
        $consulta->execute([$pacienteId, $cita->format('Y-m-d H:i:s')]);
        $citaId = (int) $conexion->lastInsertId();
    }

    $conexion->commit();

    responder(201, [
        'mensaje' => 'Paciente registrado correctamente.',
        'paciente_id' => $pacienteId,
        'tratamiento_id' => $tratamientoId,
        'pago_id' => $pagoId,
        'cita_id' => $citaId,
        'saldo_pendiente' => enBolivianos($costo - $pagoInicial)
    ]);
} catch (PDOException $e) {
    if ($conexion !== null && $conexion->inTransaction()) {
        $conexion->rollBack();
    }

    $codigo = (int) ($e->errorInfo[1] ?? 0);
    if ($codigo === 1062) {
        responder(409, ['error' => 'Ya existe un paciente con ese CI.']);
    }
    if ($codigo === 1452) {
        responder(422, ['error' => 'El tratamiento seleccionado ya no está disponible.']);
    }

    error_log($e->getMessage());
    responder(500, ['error' => 'No se pudo completar el registro.']);
}