<?php

require_once __DIR__ . '/conexion.php';

header('Content-Type: application/json; charset=utf-8');

if ($_SERVER['REQUEST_METHOD'] !== 'GET') {
    header('Allow: GET');
    http_response_code(405);
    echo json_encode(['error' => 'Método no permitido'], JSON_UNESCAPED_UNICODE);
    exit;
}

try {
    $conexion = conectar();
    $consulta = $conexion->query(
        'SELECT id, nombre, costo_base
         FROM catalogo_tratamientos
         ORDER BY nombre'
    );

    echo json_encode(
        ['tratamientos' => $consulta->fetchAll(PDO::FETCH_ASSOC)],
        JSON_UNESCAPED_UNICODE
    );
} catch (PDOException $e) {
    error_log($e->getMessage());
    http_response_code(500);
    echo json_encode(
        ['error' => 'No se pudo consultar el catálogo'],
        JSON_UNESCAPED_UNICODE
    );
}