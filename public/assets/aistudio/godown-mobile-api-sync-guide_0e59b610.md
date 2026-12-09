# Mobile App Integration Guide — Godown Management, Stock Transfer & Offline Sync

This document is the authoritative integration contract for the **separate Mobile App codebase** connecting to the Windows EXE **Local Wi-Fi (LAN) Host** (`http://<LAN-HOST-IP>:3000/api/v1/...`) or the **Central Cloud API** (`https://<CLOUD-API-HOST>/api/v1/...`).

All stock-ledger math, Maker-Checker approval rules, per-godown access control (`godown_users`), active-godown enforcement, serial/IMEI movement, and replay protection (`X-Idempotency-Key`) are enforced **server-side** on both the Windows EXE Host and Central API. The mobile client should treat the server as the single source of truth for godown stock balances.

---

## 1. Mandatory Request Headers (Every API Call)

| Header | Required | Purpose |
| :--- | :---: | :--- |
| `Authorization` | **Yes** | `Bearer <jwt_access_token>` issued by `/api/v1/auth/login` |
| `X-Firm-Id` | **Yes** | Active Firm ID. Requests without firm access are rejected (`403`). |
| `X-Idempotency-Key` | **Yes (Writes)** | Stable UUIDv4 generated once per user action (e.g. transfer submit, approve, dispatch, complete, adjustment, reconciliation). Must be reused across retries of the same action on poor Wi-Fi/4G. |
| `Content-Type` | **Yes (JSON)** | `application/json` |

### Idempotency Behavior (Zero Duplicate Stock Deductions)
- Send a unique `X-Idempotency-Key` (or `idempotencyKey` in JSON body) for every `POST` / `PUT` / `PATCH` request.
- If the network drops mid-request and the mobile app retries with the **same** `X-Idempotency-Key` and **same** payload, the server returns the original cached response instead of deducting stock twice.
- If the same `X-Idempotency-Key` is accidentally reused with a **different** payload, the server returns `409 Conflict` (`code: "IDEMPOTENCY_CONFLICT"`). Generate a fresh UUID for every new user action.

---

## 2. Godown & Stock Transfer REST API Endpoints (`/api/v1/godowns`)

All endpoints below are identical on both **Local Wi-Fi (Windows EXE Host)** and **Central Cloud API**:

### Master & Stock Read Endpoints
- `GET /api/v1/godowns?includeInactive=false`
  - Returns only godowns the authenticated user is permitted to view (enforces `godown_users` fail-closed access control).
- `GET /api/v1/godowns/stock?godownId=&itemId=&search=&category=&stockStatus=`
  - Valid `stockStatus` values: `ALL`, `IN_STOCK`, `LOW_STOCK`, `ZERO`, `NEGATIVE`, `DAMAGED`, `IN_TRANSIT`.
  - Automatically filtered to the user's permitted godowns.
- `GET /api/v1/godowns/locator?query=<sku_or_barcode_or_name>`
  - Returns per-godown stock distribution across permitted godowns.
- `POST /api/v1/godowns/allocate-preview`
  - Body: `{ "itemId": "...", "requiredQty": 5, "preferredGodownId": "..." }`
  - Returns suggested multi-godown allocation limited strictly to the user's permitted active godowns.
- `GET /api/v1/godowns/reports/:reportId`
  - Supported `reportId`: `godown_stock_summary`, `godown_stock_details`, `godown_transfer_register`, `godown_sales_report`, `godown_purchase_report`.
  - Query params: `godownId`, `category`, `stockStatus`, `startDate`, `endDate`, `searchQuery`.

### Godown Management Endpoints (Requires `godowns.manage` / `inv_godown_manage`)
- `POST /api/v1/godowns` — Create or update a godown (cross-firm ID overwrite is blocked; cannot unset the sole Default Godown).
- `PATCH /api/v1/godowns/:id/active` — Body: `{ "isActive": true | false }`.
- `DELETE /api/v1/godowns/:id` — Soft-deletes / blocks if stock or active transactions exist.

### Stock Transfer Workflow Endpoints
- `GET /api/v1/godowns/transfers?status=&godownId=`
  - Returns transfers where the user has permission on the source or destination godown.
- `POST /api/v1/godowns/transfers` *(Requires `godowns.transfer` / `inv_godown_transfer` + source godown permission)*
  - Creates or updates a `DRAFT` / `PENDING_APPROVAL` transfer.
  - Body:
    ```json
    {
      "id": "optional-existing-draft-id",
      "fromGodownId": "gd-main",
      "toGodownId": "gd-branch",
      "transferDate": "2026-12-09",
      "remarks": "Vehicle WB-01-1234",
      "submitForApproval": false,
      "items": [
        {
          "itemId": "item-101",
          "transferQty": 10,
          "unitCost": 450,
          "batchNumber": "B-2026"
        }
      ]
    }
    ```
  - Server validates: both godowns exist, belong to the active firm, are **active**, `fromGodownId !== toGodownId`, and cumulative requested quantity across all lines for each `itemId` does not exceed available stock in the source godown.
- `POST /api/v1/godowns/transfers/:id/:action`
  - Allowed `:action` values: `submit`, `approve`, `reject`, `dispatch`, `in-transit`, `receive`, `complete`, `cancel`.
  - **Maker-Checker RBAC Rule:**
    - `approve` and `reject` strictly require **`godowns.transfer.approve`** (`inv_godown_transfer_approve` / `Approve Godown Transfers`). Standard transfer creators (`inv_godown_transfer` only) receive `403 Forbidden`.
    - `submit`, `dispatch`, `in-transit`, `receive`, `complete`, `cancel` require `godowns.transfer` (or `godowns.transfer.approve` / `godowns.manage`) **plus** `godown_users` permission on the relevant godown(s).
  - Optional Body:
    ```json
    {
      "reason": "Optional audit reason for reject/cancel",
      "receivedItems": [
        {
          "itemId": "item-101",
          "receivedQty": 9,
          "damagedQty": 1,
          "serialNumbers": ["SN-001", "SN-002"]
        }
      ]
    }
    ```
  - When `serialNumbers` are moved via `receive` or `complete`, the server atomically updates `serial_imei.godown_id` and records a `GODOWN_TRANSFER` entry in `serial_imei_history`.

### Reservations, Adjustments & Physical Stock Reconciliation
- `GET /api/v1/godowns/reservations?godownId=&status=`
- `POST /api/v1/godowns/reservations` — Reserve stock in an active, permitted godown.
- `POST /api/v1/godowns/reservations/:id/release` — Release an active reservation.
- `POST /api/v1/godowns/adjustments` — Record `IN` / `OUT` / `DAMAGED` adjustment on an active, permitted godown.
- `POST /api/v1/godowns/reconciliations` — Post physical stock count variance against an active, permitted godown.

---

## 3. Offline Sync Protocol (`/api/v1/sync/push` & `/api/v1/sync/pull`)

When the mobile app operates offline and later reconnects to either **Local Wi-Fi (Windows EXE)** or **Central Cloud API**, follow these rules:

### Pull (CDC Delta Sync — `GET /api/v1/sync/pull?firmId=<id>&sinceSeq=<seq>`)
Handle these godown entity types in the mobile SQLite database (all strictly scoped by `firm_id`):

| `entityType` | Local Mobile Table(s) | Notes |
| :--- | :--- | :--- |
| `GODOWN` | `godowns` | Upsert master godown record (`is_active`, `is_default`, `is_deleted`, `code`, `name`). |
| `GODOWN_USER` | `godown_users` | Upsert per-user godown permission matrix (`can_view`, `can_sell`, `can_purchase`, `can_transfer`, `can_adjust`, `can_manage`). |
| `STOCK_TRANSFER` | `stock_transfers` + `stock_transfer_items` | Upsert header and replace child `stock_transfer_items` inside one transaction. |
| `STOCK_RESERVATION` | `stock_reservations` | Upsert reservation status & quantity. |
| `STOCK_ADJUSTMENT` | `stock_transactions` | Insert/update ledger entry preserving `godown_id` and `transaction_type`. |
| `STOCK_RECONCILIATION` | `stock_reconciliations` | Upsert physical count reconciliation header & audit data. |

### Push (Outbox Upload — `POST /api/v1/sync/push`)
1. Every queued mutation MUST include a permanent `clientMutationId` (UUIDv4) used for server-side idempotency.
2. **Never compute final `godown_stock` balances on mobile and overwrite the server.** Always push the business document (`INVOICE`, `PURCHASE_BILL`, `STOCK_TRANSFER`, `STOCK_ADJUSTMENT`) with its `godownId` / `allocations` / `action`. The Windows EXE / Central API recomputes the authoritative `godown_stock` ledger atomically inside a SQLite/Postgres transaction.
3. For `STOCK_TRANSFER` mutations in `/api/v1/sync/push`:
   - Maker-Checker and `godown_users` permissions are verified identically to the REST API.
   - If a user attempts to push `action: "approve"` or `"reject"` without `inv_godown_transfer_approve`, the server rejects that item with `status: "VALIDATION_ERROR"`, `errorCode: "PERMISSION_DENIED"`.
   - If the source godown ran out of stock on another device while the mobile app was offline, the server rejects the mutation with a clear validation error instead of silently creating negative/corrupt stock. Mobile UI should surface the conflict in the Sync Queue for user review.
4. **Invoices & Bills with Inactive Godowns:** Before saving an offline Sale Invoice or Purchase Bill on mobile, verify the selected godown has `is_active = 1` and `is_deleted = 0`. The server rejects forward transactions targeting inactive godowns.

---

## 4. Recommended Mobile Client Hardening Checklist

1. **Always include `X-Idempotency-Key`** on all write API calls and retry with the exact same key on network timeout.
2. **Refresh local stock after sync push** by running a `GET /api/v1/sync/pull` (or `GET /api/v1/godowns/stock`) immediately after any accepted push batch so mobile balances match the host 100%.
3. **Never cache godown lists across firms or users** — clear in-memory/local godown permissions whenever the user switches Firm or logs out.
4. **Enforce UI gating to match server Maker-Checker** — hide "Approve" / "Reject" buttons unless the user has `inv_godown_transfer_approve` (the server still enforces it as the security boundary).
5. **Local Wi-Fi Discovery & Fallback** — use the exact same API client base URL switcher (`LAN_HOST_URL` vs `CLOUD_API_URL`) since `/api/v1/godowns/*` and `/api/v1/sync/*` share identical routes, payloads, and error codes on both backends.
