<?php

require_once __DIR__ . '/conexion.php';

header('Content-Type: application/json; charset=utf-8');

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    header('Allow: GET');
    http_response_code(405);
    echo json_encode(['error' => 'Método no permitido'], JSON_UNESCAPED_UNICODE);
    exit;
}

$busqueda = $_GET['q'] ?? '';
if (!is_string($busqueda)) {
    http_response_code(400);
    echo json_encode(['error' => 'El parámetro q debe ser texto'], JSON_UNESCAPED_UNICODE);
    exit;
}
$busqueda = trim($busqueda);

try {
    $conexion = conectar();
    $sql = "SELECT id, ci,
                   CONCAT_WS(' ', nombres, apellido_paterno,
                             NULLIF(TRIM(apellido_materno), '')) AS nombre_completo
            FROM pacientes";
    $parametros = [];

    if ($busqueda !== '') {
        $sql .= " WHERE LOCATE(:nombre, CONCAT_WS(' ', nombres, apellido_paterno,
                                                  NULLIF(TRIM(apellido_materno), ''))) > 0
                       OR LOCATE(:ci, ci) > 0";
        $parametros = ['nombre' => $busqueda, 'ci' => $busqueda];
    }

    $sql .= ' ORDER BY creado_en DESC, id DESC';
    $consulta = $conexion->prepare($sql);
    $consulta->execute($parametros);

    echo json_encode(
        ['pacientes' => $consulta->fetchAll(PDO::FETCH_ASSOC)],
        JSON_UNESCAPED_UNICODE
    );
} catch (PDOException $e) {
    error_log($e->getMessage());
    http_response_code(500);
    echo json_encode(['error' => 'No se pudo consultar a los pacientes'], JSON_UNESCAPED_UNICODE);
}
