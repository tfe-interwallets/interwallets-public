CREATE TABLE cuenta
(
    numero      varchar(32) NOT NULL,
    titular_ref varchar(64) NOT NULL,
    moneda      varchar(3)  NOT NULL,
    CONSTRAINT pk_cuenta PRIMARY KEY (numero)
);

CREATE TABLE saldo_cuenta
(
    numero           varchar(32) NOT NULL,
    saldo_centavos   bigint      NOT NULL,
    actualizado_en   date        NOT NULL,
    CONSTRAINT pk_saldo_cuenta PRIMARY KEY (numero),
    CONSTRAINT fk_saldo_cuenta_cuenta FOREIGN KEY (numero) REFERENCES cuenta (numero) ON DELETE CASCADE
);

CREATE TABLE movimiento_cuenta
(
    movimiento       varchar(64) NOT NULL,
    numero           varchar(32) NOT NULL,
    importe_centavos bigint      NOT NULL,
    moneda           varchar(3)  NOT NULL,
    tipo             varchar(8)  NOT NULL,
    fecha            date        NOT NULL,
    detalle          varchar(128),
    CONSTRAINT pk_movimiento_cuenta PRIMARY KEY (movimiento),
    CONSTRAINT fk_movimiento_cuenta_cuenta FOREIGN KEY (numero) REFERENCES cuenta (numero) ON DELETE CASCADE,
    CONSTRAINT ck_movimiento_cuenta_tipo CHECK (tipo IN ('DEBITO', 'CREDITO'))
);

CREATE INDEX idx_movimiento_cuenta_numero_fecha ON movimiento_cuenta (numero, fecha DESC);
