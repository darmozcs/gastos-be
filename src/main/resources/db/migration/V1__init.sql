-- Templates: cómo reconocer y parsear un aviso por mail.
-- body_regex se aplica al texto plano del mail (HTML convertido con Jsoup, espacios colapsados)
-- y debe tener los grupos con nombre: brand, last4, currency, amount, merchant, datetime.
CREATE TABLE gas_email_template (
    id                BIGSERIAL PRIMARY KEY,
    name              VARCHAR(100)  NOT NULL,
    from_filter       VARCHAR(200)  NOT NULL,
    subject_filter    VARCHAR(200),
    body_regex        TEXT          NOT NULL,
    date_format       VARCHAR(50)   NOT NULL,
    decimal_separator VARCHAR(1)    NOT NULL DEFAULT ',',
    timezone          VARCHAR(50)   NOT NULL DEFAULT 'America/Montevideo',
    enabled           BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE TABLE gas_card_transaction (
    id               BIGSERIAL PRIMARY KEY,
    gmail_message_id VARCHAR(64)    NOT NULL UNIQUE,
    template_id      BIGINT         NOT NULL REFERENCES gas_email_template (id),
    card_brand       VARCHAR(30)    NOT NULL,
    card_last4       VARCHAR(4)     NOT NULL,
    currency         VARCHAR(3)     NOT NULL,
    amount           NUMERIC(14, 2) NOT NULL,
    merchant         VARCHAR(200)   NOT NULL,
    transaction_at   TIMESTAMPTZ    NOT NULL,
    received_at      TIMESTAMPTZ    NOT NULL,
    created_at       TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE INDEX idx_gas_card_transaction_at ON gas_card_transaction (transaction_at DESC);

-- Una sola cuenta de Gmail conectada (app personal). refresh_token va encriptado (AES-GCM).
CREATE TABLE gas_gmail_credential (
    id                BIGSERIAL PRIMARY KEY,
    email             VARCHAR(200) NOT NULL,
    refresh_token_enc TEXT         NOT NULL,
    last_sync_at      TIMESTAMPTZ,
    connected_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

INSERT INTO gas_email_template (name, from_filter, subject_filter, body_regex, date_format, decimal_separator, timezone)
VALUES (
    'Santander UY - Aviso de transacción',
    'notificaciones@santander.com.uy',
    NULL,
    '(?s)tarjeta\s+(?<brand>[A-Za-z]+)\s+terminada en\s+(?<last4>\d{4}).*?Importe\s+(?<currency>[A-Z]{3})\s+(?<amount>[\d.]+,\d{2}).*?Establec\w*\s+(?<merchant>.+?)\s+Fecha y hora\s+(?<datetime>\d{2}/\d{2}/\d{4} \d{2}:\d{2}:\d{2})',
    'dd/MM/yyyy HH:mm:ss',
    ',',
    'America/Montevideo'
);
