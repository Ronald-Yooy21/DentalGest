<?php

require_once __DIR__ . '/api_comun.php';

ejecutarApi(['GET'], function (PDO $db): array {
    $hoy = ahora()->setTime(0, 0);
    $lunes = $hoy->modify('monday this week');
    $mes = $hoy->modify('first day of this month');

    return fila($db, "SELECT
        (SELECT COUNT(*) FROM pacientes) AS pacientes_totales,
        (SELECT COUNT(*) FROM tratamientos WHERE estado = 'en_curso') AS tratamientos_en_curso,
        (SELECT COUNT(*) FROM tratamientos WHERE estado = 'finalizado') AS tratamientos_finalizados,
        (SELECT COALESCE(SUM(costo), 0.00) FROM tratamientos) - totales.ingreso_total AS saldo_total_pendiente,
        totales.pagos_dia, totales.pagos_semana, totales.pagos_mes, totales.ingreso_total
        FROM (
            SELECT
                COALESCE(SUM(CASE WHEN pagado_en >= ? AND pagado_en < ? THEN monto ELSE 0 END), 0.00) AS pagos_dia,
                COALESCE(SUM(CASE WHEN pagado_en >= ? AND pagado_en < ? THEN monto ELSE 0 END), 0.00) AS pagos_semana,
                COALESCE(SUM(CASE WHEN pagado_en >= ? AND pagado_en < ? THEN monto ELSE 0 END), 0.00) AS pagos_mes,
                COALESCE(SUM(monto), 0.00) AS ingreso_total
            FROM pagos
        ) totales", [
            $hoy->format('Y-m-d'), $hoy->modify('+1 day')->format('Y-m-d'),
            $lunes->format('Y-m-d'), $lunes->modify('+7 days')->format('Y-m-d'),
            $mes->format('Y-m-d'), $mes->modify('+1 month')->format('Y-m-d')
        ], 'No se encontraron estadísticas.') + [
        'tratamientos_mas_solicitados' => filas($db, 'SELECT c.id, c.nombre, COUNT(*) AS cantidad
            FROM tratamientos t JOIN catalogo_tratamientos c ON c.id = t.catalogo_tratamiento_id
            GROUP BY c.id, c.nombre ORDER BY cantidad DESC, c.nombre ASC LIMIT 5'),
        'pacientes_con_mas_tratamientos' => filas($db, "SELECT p.id,
            CONCAT_WS(' ', p.nombres, p.apellido_paterno, NULLIF(TRIM(p.apellido_materno), '')) AS nombre_completo,
            COUNT(*) AS cantidad
            FROM tratamientos t JOIN pacientes p ON p.id = t.paciente_id
            GROUP BY p.id, p.nombres, p.apellido_paterno, p.apellido_materno
            ORDER BY cantidad DESC, nombre_completo ASC, p.id ASC LIMIT 5")
    ];
});
