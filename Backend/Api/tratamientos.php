<?php

require_once __DIR__ . '/api_comun.php';

ejecutarApi(['GET', 'POST', 'PUT'], function (PDO $db, string $metodo, array $datos): array {
    if ($metodo === 'GET') {
        $pacienteId = idValido($_GET['paciente_id'] ?? null, 'paciente_id');
        verificarPaciente($db, $pacienteId);
        return ['tratamientos' => filas($db, "SELECT t.*, c.nombre AS tratamiento,
            COALESCE(pg.total_pagado, 0) AS total_pagado,
            t.costo - COALESCE(pg.total_pagado, 0) AS saldo_pendiente
            FROM tratamientos t
            JOIN catalogo_tratamientos c ON c.id = t.catalogo_tratamiento_id
            LEFT JOIN (SELECT tratamiento_id, SUM(monto) AS total_pagado
                       FROM pagos GROUP BY tratamiento_id) pg ON pg.tratamiento_id = t.id
            WHERE t.paciente_id = ? ORDER BY t.iniciado_en DESC, t.id DESC", [$pacienteId])];
    }

    if ($metodo === 'POST') {
        $pacienteId = idValido($datos['paciente_id'] ?? null, 'paciente_id');
        $catalogoId = idValido($datos['catalogo_tratamiento_id'] ?? null, 'catalogo_tratamiento_id');
        $costo = centavos($datos['costo'] ?? null, 'costo');
        $pago = centavos($datos['pago_inicial'] ?? null, 'pago_inicial');
        if ($costo <= 0 || $pago > $costo) {
            errorApi(422, 'El costo debe ser positivo y el pago inicial no puede superarlo.');
        }
        $textoCita = textoApi($datos, 'fecha_hora_cita', 16, false);
        $cita = $textoCita === null ? null : citaFutura($textoCita);

        return transaccion($db, function () use ($db, $pacienteId, $catalogoId, $costo, $pago, $cita): array {
            verificarPaciente($db, $pacienteId);
            verificarCatalogo($db, $catalogoId);
            ejecutarConsulta($db, 'INSERT INTO tratamientos (paciente_id, catalogo_tratamiento_id, costo)
                VALUES (?, ?, ?)', [$pacienteId, $catalogoId, bolivianos($costo)]);
            $id = $db->lastInsertId();
            return [
                'tratamiento_id' => (int) $id,
                'pago_id' => $pago > 0 ? insertarPago($db, $id, $pago) : null,
                'cita_id' => $cita === null ? null : insertarCita($db, $pacienteId, $cita),
                'saldo_pendiente' => bolivianos($costo - $pago)
            ];
        });
    }

    $id = idValido($_GET['id'] ?? null, 'id');
    $accion = $datos['accion'] ?? null;
    if ($accion !== 'editar' && $accion !== 'finalizar') {
        errorApi(422, 'La acción debe ser editar o finalizar.');
    }

    return transaccion($db, function () use ($db, $id, $accion, $datos): array {
        $tratamiento = bloquearTratamiento($db, $id);
        $pagado = totalPagado($db, $id);
        $costo = centavos($tratamiento['costo'], 'costo');
        $estado = $tratamiento['estado'];

        if ($accion === 'finalizar') {
            if ($estado === 'en_curso') {
                ejecutarConsulta($db, "UPDATE tratamientos SET estado = 'finalizado',
                    finalizado_en = NOW() WHERE id = ?", [$id]);
            }
            $estado = 'finalizado';
        } else {
            $catalogoId = idValido($datos['catalogo_tratamiento_id'] ?? null, 'catalogo_tratamiento_id');
            $costo = centavos($datos['costo'] ?? null, 'costo');
            if ($costo <= 0 || $costo < $pagado) {
                errorApi(422, 'El costo debe ser positivo y no puede quedar por debajo de lo pagado.');
            }
            verificarCatalogo($db, $catalogoId);
            ejecutarConsulta($db, 'UPDATE tratamientos SET catalogo_tratamiento_id = ?, costo = ?
                WHERE id = ?', [$catalogoId, bolivianos($costo), $id]);
        }

        return ['tratamiento_id' => (int) $id, 'estado' => $estado,
                'saldo_pendiente' => bolivianos($costo - $pagado)];
    });
});
