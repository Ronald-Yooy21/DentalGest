<?php

require_once __DIR__ . '/api_comun.php';

ejecutarApi(['GET', 'PUT'], function (PDO $db, string $metodo, array $datos): array {
    $id = idValido($_GET['id'] ?? null, 'id');

    if ($metodo === 'PUT') {
        verificarPaciente($db, $id);
        $nombres = textoApi($datos, 'nombres', 100);
        $paterno = textoApi($datos, 'apellido_paterno', 80);
        $materno = textoApi($datos, 'apellido_materno', 80, false);
        $ci = textoApi($datos, 'ci', 20);
        $celular = textoApi($datos, 'celular', 20, false);
        $nacimiento = fechaApi(textoApi($datos, 'fecha_nacimiento', 10), 'Y-m-d');
        if (!preg_match('/\A[0-9]+\z/', $ci)) {
            errorApi(422, 'El CI debe contener solo números.');
        }
        if ($nacimiento > ahora()) {
            errorApi(422, 'La fecha de nacimiento no puede ser futura.');
        }
        ejecutarConsulta($db, 'UPDATE pacientes
            SET nombres = ?, apellido_paterno = ?, apellido_materno = ?, ci = ?, celular = ?, fecha_nacimiento = ?
            WHERE id = ?', [$nombres, $paterno, $materno, $ci, $celular, $nacimiento->format('Y-m-d'), $id]);
    }

    $paciente = fila($db, "SELECT p.*,
        CONCAT_WS(' ', p.nombres, p.apellido_paterno, NULLIF(TRIM(p.apellido_materno), '')) AS nombre_completo,
        TIMESTAMPDIFF(YEAR, p.fecha_nacimiento, CURRENT_DATE) AS edad,
        (SELECT MIN(c.fecha_hora) FROM citas c WHERE c.paciente_id = p.id
            AND c.estado = 'programada' AND c.fecha_hora >= NOW()) AS proxima_cita,
        (SELECT COALESCE(SUM(t.costo - COALESCE(
            (SELECT SUM(g.monto) FROM pagos g WHERE g.tratamiento_id = t.id), 0)), 0)
            FROM tratamientos t WHERE t.paciente_id = p.id) AS saldo_total_pendiente
        FROM pacientes p WHERE p.id = ?", [$id], 'Paciente no encontrado.');

    return ['paciente' => $paciente];
});
