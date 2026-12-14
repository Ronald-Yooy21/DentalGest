CREATE DATABASE IF NOT EXISTS dental_gest
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE dental_gest;

CREATE TABLE pacientes (
    id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    nombres VARCHAR(100) NOT NULL,
    apellido_paterno VARCHAR(80) NOT NULL,
    apellido_materno VARCHAR(80) NULL,
    ci VARCHAR(20) NOT NULL,
    celular VARCHAR(20) NULL,
    fecha_nacimiento DATE NOT NULL,
    creado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_pacientes_ci UNIQUE (ci),
    CONSTRAINT chk_pacientes_ci CHECK (CHAR_LENGTH(ci) > 0 AND ci NOT REGEXP '[^0-9]'),
    CONSTRAINT chk_pacientes_nombres CHECK (CHAR_LENGTH(TRIM(nombres)) > 0),
    CONSTRAINT chk_pacientes_apellido CHECK (CHAR_LENGTH(TRIM(apellido_paterno)) > 0)
) ENGINE=InnoDB;

CREATE TABLE catalogo_tratamientos (
    id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(120) NOT NULL,
    costo_base DECIMAL(10,2) NOT NULL,
    CONSTRAINT uq_catalogo_nombre UNIQUE (nombre),
    CONSTRAINT chk_catalogo_nombre CHECK (CHAR_LENGTH(TRIM(nombre)) > 0),
    CONSTRAINT chk_catalogo_costo CHECK (costo_base > 0)
) ENGINE=InnoDB;

CREATE TABLE tratamientos (
    id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    paciente_id INT UNSIGNED NOT NULL,
    catalogo_tratamiento_id INT UNSIGNED NOT NULL,
    costo DECIMAL(10,2) NOT NULL,
    estado ENUM('en_curso', 'finalizado') NOT NULL DEFAULT 'en_curso',
    iniciado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finalizado_en DATETIME NULL,
    INDEX idx_tratamientos_paciente_fecha (paciente_id, iniciado_en),
    CONSTRAINT fk_tratamientos_paciente FOREIGN KEY (paciente_id)
        REFERENCES pacientes (id) ON DELETE RESTRICT,
    CONSTRAINT fk_tratamientos_catalogo FOREIGN KEY (catalogo_tratamiento_id)
        REFERENCES catalogo_tratamientos (id) ON DELETE RESTRICT,
    CONSTRAINT chk_tratamientos_costo CHECK (costo > 0)
) ENGINE=InnoDB;

CREATE TABLE pagos (
    id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    tratamiento_id INT UNSIGNED NOT NULL,
    monto DECIMAL(10,2) NOT NULL,
    pagado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_pagos_tratamiento_fecha (tratamiento_id, pagado_en),
    INDEX idx_pagos_fecha (pagado_en),
    CONSTRAINT fk_pagos_tratamiento FOREIGN KEY (tratamiento_id)
        REFERENCES tratamientos (id) ON DELETE RESTRICT,
    CONSTRAINT chk_pagos_monto CHECK (monto > 0)
) ENGINE=InnoDB;

CREATE TABLE citas (
    id INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    paciente_id INT UNSIGNED NOT NULL,
    fecha_hora DATETIME NOT NULL,
    estado ENUM('programada', 'cancelada') NOT NULL DEFAULT 'programada',
    creado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_citas_paciente_fecha (paciente_id, fecha_hora),
    INDEX idx_citas_agenda (estado, fecha_hora),
    CONSTRAINT fk_citas_paciente FOREIGN KEY (paciente_id)
        REFERENCES pacientes (id) ON DELETE RESTRICT
) ENGINE=InnoDB;
