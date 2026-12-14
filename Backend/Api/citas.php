<?php

require_once __DIR__ . '/api_comun.php';

ejecutarApi(['GET', 'POST', 'PUT'], function (PDO $db, string $metodo, array $datos): array {
    if ($metodo === 'POST') {
        $pacienteId = idValido($datos['paciente_id'] ?? null, 'paciente_id');
        $fecha = citaFutura(textoApi($datos, 'fecha_hora', 16));
        verificarPaciente($db, $pacienteId);
        return ['cita_id' => insertarCita($db, $pacienteId, $fecha), 'estado' => 'programada'];
    }

    if ($metodo === 'PUT') {
        $id = idValido($_GET['id'] ?? null, 'id');
        $accion = $datos['accion'] ?? null;
        if ($accion !== 'reprogramar' && $accion !== 'cancelar') {
            errorApi(422, 'La acción debe ser reprogramar o cancelar.');
        }

        return transaccion($db, function () use ($db, $id, $accion, $datos): array {
            $cita = fila($db, 'SELECT estado, fecha_hora FROM citas WHERE id = ? FOR UPDATE',
                [$id], 'Cita no encontrada.');
            if ($cita['estado'] !== 'programada' || $cita['fecha_hora'] <= ahora()->format('Y-m-d H:i:s')) {
                errorApi(409, 'Solo se pueden modificar citas futuras programadas.');
            }
            if ($accion === 'cancelar') {
                ejecutarConsulta($db, "UPDATE citas SET estado = 'cancelada' WHERE id = ?", [$id]);
                return ['cita_id' => (int) $id, 'estado' => 'cancelada'];
            }

            $fecha = citaFutura(textoApi($datos, 'fecha_hora', 16));
            ejecutarConsulta($db, 'UPDATE citas SET fecha_hora = ? WHERE id = ?', [$fecha, $id]);
            return ['cita_id' => (int) $id, 'estado' => 'programada', 'fecha_hora' => $fecha];
        });
    }

    $pacienteId = array_key_exists('paciente_id', $_GET) ? idValido($_GET['paciente_id'], 'paciente_id') : null;
    $vista = $_GET['vista'] ?? ($pacienteId === null ? 'proximas' : 'historial');
    if ($vista !== 'proximas' && !($vista === 'historial' && $pacienteId !== null)) {
        errorApi(422, 'Usa vista=proximas o indica un paciente para consultar su historial.');
    }

    $sql = "SELECT c.id, c.paciente_id, c.fecha_hora, c.estado,
        CONCAT_WS(' ', p.nombres, p.apellido_paterno, NULLIF(TRIM(p.apellido_materno), '')) AS paciente
        FROM citas c JOIN pacientes p ON p.id = c.paciente_id";
    $sql .= $vista === 'proximas'
        ? " WHERE c.estado = 'programada' AND c.fecha_hora >= NOW()"
        : " WHERE (c.estado = 'cancelada' OR c.fecha_hora < NOW())";
    $valores = [];
    if ($pacienteId !== null) {
        verificarPaciente($db, $pacienteId);
        $sql .= ' AND c.paciente_id = ?';
        $valores[] = $pacienteId;
    }

    $q = textoApi($_GET, 'q', 260, false);
    if ($q !== null) {
        $sql .= " AND (LOCATE(?, CONCAT_WS(' ', p.nombres, p.apellido_paterno,
                     NULLIF(TRIM(p.apellido_materno), ''))) > 0 OR LOCATE(?, p.ci) > 0)";
        $valores[] = $q;
        $valores[] = $q;
    }

    $periodo = $_GET['periodo'] ?? null;
    $fecha = textoApi($_GET, 'fecha', 10, false);
    if ($periodo !== null || $fecha !== null) {
        $periodo = $periodo ?? 'dia';
        $referencia = $fecha === null ? ahora()->setTime(0, 0) : fechaApi($fecha, 'Y-m-d');
        if ($periodo === 'dia') {
            $inicio = $referencia;
            $fin = $inicio->modify('+1 day');
        } elseif ($periodo === 'semana') {
            $inicio = $referencia->modify('monday this week');
            $fin = $inicio->modify('+7 days');
        } elseif ($periodo === 'mes') {
            $inicio = $referencia->modify('first day of this month');
            $fin = $inicio->modify('first day of next month');
        } else {
            errorApi(422, 'El período debe ser dia, semana o mes.');
        }

        $sql .= ' AND c.fecha_hora >= ? AND c.fecha_hora < ?';
        $valores[] = $inicio->format('Y-m-d H:i:s');
        $valores[] = $fin->format('Y-m-d H:i:s');
    }

    $sql .= $vista === 'proximas'
        ? ' ORDER BY c.fecha_hora ASC, c.id ASC'
        : ' ORDER BY c.fecha_hora DESC, c.id DESC';
    return ['citas' => filas($db, $sql, $valores)];
});
