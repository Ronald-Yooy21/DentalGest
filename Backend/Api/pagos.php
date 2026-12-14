<?php

require_once __DIR__ . '/api_comun.php';

ejecutarApi(['GET', 'POST', 'PUT'], function (PDO $db, string $metodo, array $datos): array {
    if ($metodo === 'GET' && array_key_exists('tratamiento_id', $_GET)) {
        $id = idValido($_GET['tratamiento_id'], 'tratamiento_id');
        $tratamiento = fila($db, "SELECT t.id, t.costo, t.estado, c.nombre AS tratamiento,
            COALESCE(SUM(p.monto), 0) AS total_pagado,
            t.costo - COALESCE(SUM(p.monto), 0) AS saldo_pendiente
            FROM tratamientos t
            JOIN catalogo_tratamientos c ON c.id = t.catalogo_tratamiento_id
            LEFT JOIN pagos p ON p.tratamiento_id = t.id
            WHERE t.id = ?
            GROUP BY t.id, t.costo, t.estado, c.nombre", [$id], 'Tratamiento no encontrado.');

        return ['tratamiento' => $tratamiento, 'pagos' => filas($db,
            'SELECT id, tratamiento_id, monto, pagado_en FROM pagos
             WHERE tratamiento_id = ? ORDER BY pagado_en DESC, id DESC', [$id])];
    }

    if ($metodo === 'GET') {
        $buscar = textoApi($_GET, 'q', 260, false);
        $todos = $_GET['todos'] ?? '0';
        if ($todos !== '0' && $todos !== '1') {
            errorApi(422, 'El parámetro todos debe ser 0 o 1.');
        }

        $sql = "SELECT p.id, p.ci,
            CONCAT_WS(' ', p.nombres, p.apellido_paterno, NULLIF(TRIM(p.apellido_materno), '')) AS nombre_completo,
            COALESCE(s.saldo, 0.00) AS saldo
            FROM pacientes p
            LEFT JOIN (
                SELECT t.paciente_id, SUM(t.costo - COALESCE(pg.total_pagado, 0)) AS saldo
                FROM tratamientos t
                LEFT JOIN (SELECT tratamiento_id, SUM(monto) AS total_pagado
                           FROM pagos GROUP BY tratamiento_id) pg ON pg.tratamiento_id = t.id
                GROUP BY t.paciente_id
            ) s ON s.paciente_id = p.id WHERE 1 = 1";
        $valores = [];

        if ($todos === '0') {
            $sql .= ' AND s.saldo > 0';
        }
        if ($buscar !== null) {
            $sql .= " AND (LOCATE(?, CONCAT_WS(' ', p.nombres, p.apellido_paterno,
                         NULLIF(TRIM(p.apellido_materno), ''))) > 0 OR LOCATE(?, p.ci) > 0)";
            $valores = [$buscar, $buscar];
        }
        $sql .= ' ORDER BY p.creado_en DESC, p.id DESC';
        return ['pacientes' => filas($db, $sql, $valores)];
    }

    $monto = centavos($datos['monto'] ?? null, 'monto');
    if ($monto <= 0) {
        errorApi(422, 'El pago debe ser mayor que cero.');
    }

    $pagoId = null;
    if ($metodo === 'PUT') {
        $pagoId = idValido($_GET['id'] ?? null, 'id');
        $pago = fila($db, 'SELECT tratamiento_id FROM pagos WHERE id = ?', [$pagoId], 'Pago no encontrado.');
        $tratamientoId = (string) $pago['tratamiento_id'];
    } else {
        $tratamientoId = idValido($datos['tratamiento_id'] ?? null, 'tratamiento_id');
    }

    return transaccion($db, function () use ($db, $pagoId, $tratamientoId, $monto): array {
        $tratamiento = bloquearTratamiento($db, $tratamientoId);
        $pagado = totalPagado($db, $tratamientoId, $pagoId);
        $costo = centavos($tratamiento['costo'], 'costo');
        if ($monto > $costo - $pagado) {
            errorApi(422, 'El monto supera el saldo disponible para este pago.');
        }

        if ($pagoId === null) {
            $pagoId = insertarPago($db, $tratamientoId, $monto);
        } else {
            ejecutarConsulta($db, 'UPDATE pagos SET monto = ? WHERE id = ?', [bolivianos($monto), $pagoId]);
        }

        return [
            'pago_id' => (int) $pagoId,
            'tratamiento_id' => (int) $tratamientoId,
            'total_pagado' => bolivianos($pagado + $monto),
            'saldo_pendiente' => bolivianos($costo - $pagado - $monto)
        ];
    });
});
