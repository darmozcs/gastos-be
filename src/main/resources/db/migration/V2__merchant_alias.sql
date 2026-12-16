-- Nombre propio para un comercio. merchant es el texto tal cual viene en el correo.
CREATE TABLE gas_merchant_alias (
    merchant   VARCHAR(200) PRIMARY KEY,
    alias      VARCHAR(100) NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
