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