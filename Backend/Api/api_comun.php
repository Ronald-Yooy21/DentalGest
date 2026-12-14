<?php

require_once __DIR__ . '/conexion.php';

class ApiError extends RuntimeException {}

function errorApi(int $estado, string $mensaje): void
{
    throw new ApiError($mensaje, $estado);
}

function responderApi(int $estado, array $datos): void
{
    header('Content-Type: application/json; charset=utf-8');
    http_response_code($estado);
    echo json_encode($datos, JSON_UNESCAPED_UNICODE | JSON_INVALID_UTF8_SUBSTITUTE);
}

function ejecutarApi(array $metodos, callable $operacion): void
{
    $metodo = $_SERVER['REQUEST_METHOD'] ?? '';
    if (!in_array($metodo, $metodos, true)) {
        header('Allow: ' . implode(', ', $metodos));
        responderApi(405, ['error' => 'Método no permitido.']);
        return;
    }

    try {
        $datos = [];
        if ($metodo !== 'GET') {
            $entrada = json_decode(file_get_contents('php://input'));
            if (!($entrada instanceof stdClass)) {
                errorApi(400, 'El cuerpo debe ser un objeto JSON válido.');
            }
            $datos = get_object_vars($entrada);
        }

        $db = conectar();
        $db->exec("SET time_zone = '-04:00'");
        $resultado = $operacion($db, $metodo, $datos);
        responderApi($metodo === 'POST' ? 201 : 200, $resultado);
    } catch (ApiError $e) {
        responderApi($e->getCode(), ['error' => $e->getMessage()]);
    } catch (PDOException $e) {
        $codigo = (int) ($e->errorInfo[1] ?? 0);
        if ($codigo === 1062) {
            responderApi(409, ['error' => 'Ya existe un registro con ese valor único.']);
            return;
        }
        if ($codigo === 1452) {
            responderApi(409, ['error' => 'El registro relacionado ya no está disponible.']);
            return;
        }
        error_log($e->getMessage());
        responderApi(500, ['error' => 'No se pudo completar la operación.']);
    }
}

function ejecutarConsulta(PDO $db, string $sql, array $valores = []): PDOStatement
{
    $consulta = $db->prepare($sql);
    $consulta->execute($valores);
    return $consulta;
}

function filas(PDO $db, string $sql, array $valores = []): array
{
    return ejecutarConsulta($db, $sql, $valores)->fetchAll(PDO::FETCH_ASSOC);
}

function fila(PDO $db, string $sql, array $valores, string $error): array
{
    $resultado = ejecutarConsulta($db, $sql, $valores)->fetch(PDO::FETCH_ASSOC);
    if ($resultado === false) {
        errorApi(404, $error);
    }
    return $resultado;
}

function transaccion(PDO $db, callable $operacion): array
{
    $db->beginTransaction();
    try {
        $resultado = $operacion();
        $db->commit();
        return $resultado;
    } catch (Throwable $e) {
        if ($db->inTransaction()) {
            $db->rollBack();
        }
        throw $e;
    }
}

function idValido($valor, string $campo): string
{
    if ((!is_string($valor) && !is_int($valor))
        || !preg_match('/\A[1-9][0-9]{0,9}\z/', (string) $valor)
        || (float) $valor > 4294967295) {
        errorApi(422, "El campo $campo requiere un ID válido.");
    }
    return (string) $valor;
}

function textoApi(array $datos, string $campo, int $maximo, bool $obligatorio = true): ?string
{
    $valor = $datos[$campo] ?? null;
    if (!$obligatorio && ($valor === null || (is_string($valor) && trim($valor) === ''))) {
        return null;
    }
    if (!is_string($valor) || !preg_match('/\A.{1,' . $maximo . '}\z/us', trim($valor))) {
        errorApi(422, "El campo $campo requiere texto de 1 a $maximo caracteres.");
    }
    return trim($valor);
}

function ahora(): DateTimeImmutable
{
    return new DateTimeImmutable('now', new DateTimeZone('America/La_Paz'));
}

function fechaApi(string $valor, string $formato): DateTimeImmutable
{
    $fecha = DateTimeImmutable::createFromFormat('!' . $formato, $valor, ahora()->getTimezone());
    if ($fecha === false || $fecha->format($formato) !== $valor || (int) $fecha->format('Y') < 1000) {
        errorApi(422, "Fecha inválida. Usa el formato $formato.");
    }
    return $fecha;
}

function citaFutura(string $valor): string
{
    $fecha = fechaApi($valor, 'Y-m-d H:i');
    if ($fecha <= ahora()) {
        errorApi(422, 'La cita debe tener fecha y hora futuras.');
    }
    return $fecha->format('Y-m-d H:i:s');
}

function centavos($valor, string $campo): float
{
    if ((!is_string($valor) && !is_int($valor) && !is_float($valor))
        || !preg_match('/\A[0-9]{1,8}(?:\.[0-9]{1,2})?\z/', (string) $valor)) {
        errorApi(422, "El campo $campo requiere un monto válido con hasta dos decimales.");
    }
    return round((float) $valor * 100);
}

function bolivianos(float $montoCentavos): string
{
    return number_format($montoCentavos / 100, 2, '.', '');
}

function verificarPaciente(PDO $db, string $id): void
{
    fila($db, 'SELECT id FROM pacientes WHERE id = ?', [$id], 'Paciente no encontrado.');
}

function verificarCatalogo(PDO $db, string $id): void
{
    fila($db, 'SELECT id FROM catalogo_tratamientos WHERE id = ?', [$id], 'Tratamiento del catálogo no encontrado.');
}

function bloquearTratamiento(PDO $db, string $id): array
{
    return fila($db, 'SELECT id, costo, estado FROM tratamientos WHERE id = ? FOR UPDATE',
        [$id], 'Tratamiento no encontrado.');
}

function totalPagado(PDO $db, string $id, ?string $excluirPago = null): float
{
    $sql = 'SELECT COALESCE(SUM(monto), 0) FROM pagos WHERE tratamiento_id = ?';
    $valores = [$id];
    if ($excluirPago !== null) {
        $sql .= ' AND id <> ?';
        $valores[] = $excluirPago;
    }
    return round((float) ejecutarConsulta($db, $sql, $valores)->fetchColumn() * 100);
}

function insertarPago(PDO $db, string $tratamientoId, float $monto): int
{
    ejecutarConsulta($db, 'INSERT INTO pagos (tratamiento_id, monto) VALUES (?, ?)',
        [$tratamientoId, bolivianos($monto)]);
    return (int) $db->lastInsertId();
}

function insertarCita(PDO $db, string $pacienteId, string $fecha): int
{
    ejecutarConsulta($db, 'INSERT INTO citas (paciente_id, fecha_hora) VALUES (?, ?)', [$pacienteId, $fecha]);
    return (int) $db->lastInsertId();
}
