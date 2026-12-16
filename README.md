# gastos-be

API que importa los avisos de consumo de tarjeta que llegan por mail (Gmail) y los guarda como movimientos.

- **Lectura de Gmail**: OAuth 2.0 con permiso `gmail.readonly`. El refresh token se guarda encriptado (AES-256-GCM).
- **Templates** (`gas_email_template`): remitente + asunto opcional + regex con grupos con nombre
  `brand`, `last4`, `currency`, `amount`, `merchant`, `datetime`. Viene cargado el de Santander UY.
- **Sync**: cada 5 min (`GASTOS_SYNC_INTERVAL`) busca mails nuevos; el id del mensaje de Gmail evita duplicados.

## Endpoints (prefijo `/gastos-api`)

| Método | Ruta | Qué hace |
|---|---|---|
| GET | `/api/gmail/status` | Cuenta conectada y último sync |
| GET | `/api/gmail/connect` | Redirige a Google para autorizar |
| GET | `/api/gmail/callback` | Vuelta de Google (redirect URI) |
| DELETE | `/api/gmail` | Desconecta la cuenta |
| POST | `/api/sync` | Sync incremental ahora |
| POST | `/api/sync/backfill?since=YYYY-MM-DD` | Importa el histórico desde esa fecha |
| GET | `/api/transactions?from&to&card&merchant&merchants&currency&page&size` | Movimientos (paginado). `merchant` busca por texto; `merchants` (repetible) filtra por comercios exactos |
| GET | `/api/transactions/summary?...` | Total por moneda con los mismos filtros |
| GET | `/api/transactions/cards` | Tarjetas conocidas |
| GET | `/api/merchants` | Comercios con su nombre propio, cantidad de movimientos y último uso |
| PUT | `/api/merchants/alias` | Pone el nombre propio de un comercio `{ "merchant": "...", "alias": "..." }` (alias vacío lo quita) |
| GET/POST/PUT | `/api/templates[/{id}]` | Templates de parseo |
| POST | `/api/templates/{id}/test` | Prueba un template con el cuerpo de un mail `{ "body": "..." }` |

## Variables de entorno

| Variable | Ejemplo |
|---|---|
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | Postgres |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Credencial OAuth "Web application" |
| `GOOGLE_REDIRECT_URI` | `https://<host>/gastos-api/api/gmail/callback` |
| `GASTOS_UI_URL` | `https://<host>/gastos/` |
| `GASTOS_TOKEN_KEY` | `openssl rand -base64 32` |
| `GASTOS_SYNC_INTERVAL` | `PT5M` |
| `GASTOS_SYNC_INITIAL_DAYS` | `30` |

La API no tiene login propio: en el servidor va detrás del middleware `basicauth` de Traefik.

## Setup de Google (una vez)

1. Google Cloud Console → proyecto nuevo → habilitar **Gmail API**.
2. Pantalla de consentimiento OAuth: tipo *External*, agregar el scope `gmail.readonly` y **publicarla ("In production")**.
   En modo *Testing* el refresh token vence a los 7 días.
3. Credenciales → *OAuth client ID* → *Web application*, redirect URI = `GOOGLE_REDIRECT_URI`.
4. En la UI: "Conectar Gmail". Google muestra un aviso de app no verificada: *Avanzado → Ir a la app*.
